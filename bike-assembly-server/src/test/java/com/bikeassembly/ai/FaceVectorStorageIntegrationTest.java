package com.bikeassembly.ai;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import com.bikeassembly.mapper.FaceVectorSyncTaskMapper;
import com.bikeassembly.mapper.FaceEventMapper;
import com.bikeassembly.mapper.SysUserMapper;
import com.bikeassembly.mapper.UserFaceTemplateMapper;
import com.bikeassembly.service.*;
import org.junit.jupiter.api.*;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.context.annotation.*;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import java.nio.file.*;
import java.sql.Connection;
import java.time.Duration;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Real, isolated MySQL + PGVector; uses synthetic vectors, never people's photographs. */
class FaceVectorStorageIntegrationTest {
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0").withDatabaseName("face_test").withUsername("test").withPassword("test");
    static final GenericContainer<?> PG = new GenericContainer<>("pgvector/pgvector:pg16")
            .withEnv("POSTGRES_DB", "face_test").withEnv("POSTGRES_USER", "test").withEnv("POSTGRES_PASSWORD", "test")
            .withExposedPorts(5432).waitingFor(Wait.forLogMessage(".*database system is ready to accept connections.*\\n", 2));
    static AnnotationConfigApplicationContext context;
    static JdbcTemplate mysql, pg;
    static FaceTemplateStore store;
    static UserFaceTemplateMapper templates;
    static FaceVectorSyncTaskMapper tasks;
    static FaceVectorRepository vectors;
    static FaceTemplateCrypto crypto;
    static FaceVectorSyncService worker;
    static PlatformTransactionManager manager;
    static FaceEventService events;

    @Configuration @EnableTransactionManagement
    static class TxConfig { }

    static Path sql(String name) {
        Path local = Paths.get("sql", name);
        return Files.exists(local) ? local : Paths.get("..", "sql", name);
    }
    static void migrate(DriverManagerDataSource ds, String name) throws Exception {
        try (Connection connection = ds.getConnection()) {
            ScriptUtils.executeSqlScript(connection, new FileSystemResource(sql(name)));
        }
    }
    @BeforeAll static void setup() throws Exception {
        MYSQL.start(); PG.start();
        DriverManagerDataSource main = new DriverManagerDataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
        DriverManagerDataSource vectorDs = new DriverManagerDataSource("jdbc:postgresql://" + PG.getHost() + ":" + PG.getMappedPort(5432) + "/face_test", "test", "test");
        mysql = new JdbcTemplate(main); pg = new JdbcTemplate(vectorDs);
        mysql.execute("CREATE TABLE sys_user (user_id BIGINT NOT NULL PRIMARY KEY, username VARCHAR(30), status VARCHAR(1)) ENGINE=InnoDB");
        migrate(main, "patch_face_auth_v2.sql"); migrate(main, "patch_face_auth_v2.sql");
        migrate(main, "patch_face_privacy_events.sql"); migrate(main, "patch_face_privacy_events.sql");
        migrate(vectorDs, "patch_face_vectors_pg.sql"); migrate(vectorDs, "patch_face_vectors_pg.sql");
        MybatisConfiguration config = new MybatisConfiguration(); config.setMapUnderscoreToCamelCase(true);
        config.addMapper(UserFaceTemplateMapper.class); config.addMapper(FaceVectorSyncTaskMapper.class);
        config.addMapper(FaceEventMapper.class);
        MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(main); factory.setConfiguration(config);
        SqlSessionTemplate session = new SqlSessionTemplate(factory.getObject());
        templates = session.getMapper(UserFaceTemplateMapper.class); tasks = session.getMapper(FaceVectorSyncTaskMapper.class);
        manager = new DataSourceTransactionManager(main);
        crypto = new FaceTemplateCrypto("face-test-key-with-more-than-32-bytes");
        DefaultListableBeanFactory jdbcFactory = new DefaultListableBeanFactory(); jdbcFactory.registerSingleton("jdbc", pg);
        vectors = new FaceVectorRepository(jdbcFactory.getBeanProvider(JdbcTemplate.class), true);
        context = new AnnotationConfigApplicationContext(); context.register(TxConfig.class);
        context.registerBean("transactionManager", PlatformTransactionManager.class, () -> manager);
        context.registerBean(UserFaceTemplateMapper.class, () -> templates);
        context.registerBean(FaceVectorSyncTaskMapper.class, () -> tasks);
        context.registerBean(FaceTemplateCrypto.class, () -> crypto);
        context.registerBean(FaceEventMapper.class, () -> session.getMapper(FaceEventMapper.class));
        context.registerBean(SysUserMapper.class, () -> mock(SysUserMapper.class));
        context.registerBean(FaceEventService.class);
        context.registerBean(FaceTemplateStore.class); context.refresh();
        store = context.getBean(FaceTemplateStore.class);
        events = context.getBean(FaceEventService.class);
        worker = new FaceVectorSyncService(templates, tasks, vectors, crypto, manager, events);
    }
    @AfterAll static void cleanup() {
        if (context != null) context.close(); PG.stop(); MYSQL.stop();
    }
    @BeforeEach void reset() {
        pg.execute("TRUNCATE face_auth.face_vector"); mysql.update("DELETE FROM face_vector_sync_task");
        mysql.update("DELETE FROM user_face_event");
        mysql.update("DELETE FROM user_face_template"); mysql.update("DELETE FROM sys_user");
        mysql.update("INSERT INTO sys_user VALUES (1,'one','0'),(2,'two','0')");
    }
    static double[] unit(int axis) { double[] v = new double[128]; v[axis] = 1; return v; }

    @Test void encryptedEnrollmentSyncExactCosineUpdateAndRevocation() {
        store.save(1L,unit(0),"ADMIN_UPLOAD");
        assertEquals("PENDING",store.detail(1L).getIndexStatus()); assertFalse(store.detail(1L).isUsable());
        var original = templates.selectById(1L);
        assertArrayEquals(unit(0),crypto.decrypt(original.getEmbeddingCiphertext()));
        worker.synchronizeUser(1L); assertTrue(store.detail(1L).isUsable());
        assertEquals(original.getUpdatedAt(),templates.selectById(1L).getUpdatedAt());
        store.save(2L,unit(1),"SELF_UPLOAD"); worker.synchronizeUser(2L);
        assertEquals(1L,vectors.search(unit(0),null).get(0).userId());
        assertEquals(1.0,vectors.search(unit(0),1L).get(0).score(),1e-6);
        store.save(1L,unit(1),"SELF_CAMERA");
        assertFalse(store.detail(1L).isUsable());
        assertNotEquals(templates.selectById(1L).getTemplateVersion(),vectors.search(unit(0),1L).get(0).version());
        worker.synchronizeUser(1L);
        assertEquals(templates.selectById(1L).getTemplateVersion(),vectors.search(unit(1),1L).get(0).version());
        store.revoke(1L); assertFalse(store.detail(1L).isRegistered()); assertFalse(store.detail(1L).isUsable());
        assertEquals("PENDING",store.detail(1L).getCleanupStatus());
        assertEquals(0,templates.selectById(1L).getEmbeddingCiphertext().length);
        worker.synchronizeUser(1L); assertTrue(vectors.search(unit(0),1L).isEmpty());
        assertEquals("REVOKED",store.detail(1L).getIndexStatus()); assertNull(tasks.lockByUserId(1L));
        assertEquals("COMPLETED",store.detail(1L).getCleanupStatus());
        assertEquals("CLEANUP",events.recent(1L).get(0).getAction());
        assertTrue(events.recent(1L).stream().anyMatch(event -> "UPDATE".equals(event.getAction())));
    }
    @Test void pgWriteAndDeleteFailuresRetryAndRecover() {
        store.save(1L,unit(0),"SELF_UPLOAD");
        pg.execute("ALTER TABLE face_auth.face_vector RENAME TO unavailable");
        try {
            worker.synchronizeUser(1L); assertEquals("ERROR",store.detail(1L).getIndexStatus());
            assertEquals(1,tasks.lockByUserId(1L).getAttempts()); assertFalse(vectors.isReady());
            assertTrue(events.recent(1L).stream().anyMatch(event -> "SYNC".equals(event.getAction()) && "FAILURE".equals(event.getResult())));
        } finally { pg.execute("ALTER TABLE face_auth.unavailable RENAME TO face_vector"); }
        worker.synchronizeUser(1L); assertTrue(store.detail(1L).isUsable());
        store.revoke(1L); pg.execute("ALTER TABLE face_auth.face_vector RENAME TO unavailable");
        try {
            worker.synchronizeUser(1L); assertEquals("ERROR",store.detail(1L).getIndexStatus());
            assertFalse(store.detail(1L).isRegistered()); assertFalse(store.detail(1L).isUsable());
            assertEquals("ERROR",store.detail(1L).getCleanupStatus());
            assertTrue(events.recent(1L).stream().anyMatch(event -> "CLEANUP".equals(event.getAction()) && "FAILURE".equals(event.getResult())));
        } finally { pg.execute("ALTER TABLE face_auth.unavailable RENAME TO face_vector"); }
        worker.synchronizeUser(1L); assertTrue(vectors.search(unit(0),1L).isEmpty());
    }
    @Test void mysqlRollbackCannotLeaveAnOrphanedSyncJob() {
        assertThrows(IllegalStateException.class, () -> new TransactionTemplate(manager).execute(status -> {
            store.save(1L,unit(0),"SELF_UPLOAD"); throw new IllegalStateException("rollback");
        }));
        assertNull(templates.selectById(1L)); assertNull(tasks.lockByUserId(1L));
        assertTrue(events.recent(1L).isEmpty());
    }
    @Test void latestEnrollmentWinsWhenWorkerAndUpdateOverlap() throws Exception {
        store.save(1L,unit(0),"SELF_UPLOAD");
        CountDownLatch entered = new CountDownLatch(1), proceed = new CountDownLatch(1);
        FaceVectorRepository blocked = spy(vectors);
        doAnswer(call -> { entered.countDown(); assertTrue(proceed.await(10,TimeUnit.SECONDS)); return call.callRealMethod(); })
                .when(blocked).upsert(anyLong(),anyString(),any());
        FaceVectorSyncService slow = new FaceVectorSyncService(templates,tasks,blocked,crypto,manager,events);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<?> sync = pool.submit(() -> slow.synchronizeUser(1L));
            assertTrue(entered.await(10,TimeUnit.SECONDS));
            Future<?> update = pool.submit(() -> store.save(1L,unit(1),"SELF_CAMERA"));
            proceed.countDown(); sync.get(15,TimeUnit.SECONDS); update.get(15,TimeUnit.SECONDS);
            assertEquals("PENDING",store.detail(1L).getIndexStatus());
            assertEquals(templates.selectById(1L).getTemplateVersion(),tasks.lockByUserId(1L).getTemplateVersion());
            worker.synchronizeUser(1L);
            assertEquals(templates.selectById(1L).getTemplateVersion(),vectors.search(unit(1),1L).get(0).version());
            assertEquals(1.0,vectors.search(unit(1),1L).get(0).score(),1e-6);
        } finally { proceed.countDown(); pool.shutdownNow(); }
    }
    @Test void revocationWinsWhenAnOlderWorkerIsStillWriting() throws Exception {
        store.save(1L,unit(0),"SELF_UPLOAD");
        CountDownLatch entered = new CountDownLatch(1), proceed = new CountDownLatch(1);
        FaceVectorRepository blocked = spy(vectors);
        doAnswer(call -> { entered.countDown(); assertTrue(proceed.await(10,TimeUnit.SECONDS)); return call.callRealMethod(); })
                .when(blocked).upsert(anyLong(),anyString(),any());
        FaceVectorSyncService slow = new FaceVectorSyncService(templates,tasks,blocked,crypto,manager,events);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<?> sync = pool.submit(() -> slow.synchronizeUser(1L));
            assertTrue(entered.await(10,TimeUnit.SECONDS));
            Future<?> revoke = pool.submit(() -> store.revoke(1L));
            proceed.countDown(); sync.get(15,TimeUnit.SECONDS); revoke.get(15,TimeUnit.SECONDS);
            assertFalse(store.detail(1L).isUsable());
            assertEquals("PENDING",store.detail(1L).getCleanupStatus());
            assertEquals("DELETE",tasks.lockByUserId(1L).getOperation());
            assertNotEquals(templates.selectById(1L).getTemplateVersion(),vectors.search(unit(0),1L).get(0).version());
            worker.synchronizeUser(1L);
            slow.synchronizeUser(1L); // A delayed second worker must not restore the old version.
            assertTrue(vectors.search(unit(0),1L).isEmpty());
            assertEquals("COMPLETED",store.detail(1L).getCleanupStatus());
            assertFalse(store.detail(1L).isUsable());
        } finally { proceed.countDown(); pool.shutdownNow(); }
    }
    @Test void deletingAccountKeepsCleanupJobAfterMysqlCascade() {
        store.save(1L,unit(0),"ADMIN_UPLOAD"); worker.synchronizeUser(1L);
        new TransactionTemplate(manager).executeWithoutResult(status -> { store.revoke(1L); mysql.update("DELETE FROM sys_user WHERE user_id=1"); });
        assertNull(templates.selectById(1L)); assertNotNull(tasks.lockByUserId(1L));
        worker.synchronizeUser(1L); assertTrue(vectors.search(unit(0),1L).isEmpty());
    }
    @Test void revokeWithoutTemplateStillRemovesAnOrphanedVector() {
        pg.update("INSERT INTO face_auth.face_vector(user_id,template_version,embedding) VALUES (2,'orphan',CAST(? AS vector))", "[1," + "0,".repeat(126) + "0]");
        store.revoke(2L);
        assertNull(templates.selectById(2L)); assertEquals("DELETE",tasks.lockByUserId(2L).getOperation());
        worker.synchronizeUser(2L);
        assertTrue(vectors.search(unit(0),2L).isEmpty()); assertNull(tasks.lockByUserId(2L));
    }
    @Test void rerunningMigrationRefreshesAStalePendingOutboxVersion() throws Exception {
        store.save(1L,unit(0),"SELF_UPLOAD");
        String current = templates.selectById(1L).getTemplateVersion();
        mysql.update("UPDATE face_vector_sync_task SET template_version='stale-version', operation='DELETE' WHERE user_id=1");
        DriverManagerDataSource ds = new DriverManagerDataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
        migrate(ds, "patch_face_auth_v2.sql");
        assertEquals(current,tasks.lockByUserId(1L).getTemplateVersion());
        assertEquals("UPSERT",tasks.lockByUserId(1L).getOperation());
        worker.synchronizeUser(1L); assertTrue(store.detail(1L).isUsable());
    }
}
