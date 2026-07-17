package com.bikeassembly.v34;

import org.junit.jupiter.api.*;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * V3.4 数据库 Migration 验证（Testcontainers MySQL 8）。
 * 验证空库初始化和 V3.3→V3.4 升级的幂等性。
 */
@Testcontainers
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class V34MigrationTest {

    @Container
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0")
            .withDatabaseName("bike_mes_v34_test")
            .withUsername("test")
            .withPassword("test");

    private static Connection conn;

    @BeforeAll
    static void setUp() throws Exception {
        conn = DriverManager.getConnection(
                mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword());
    }

    @AfterAll
    static void tearDown() throws Exception {
        if (conn != null) conn.close();
    }

    // ==================== 测试1: 空数据库初始化 ====================

    @Test
    @Order(1)
    void test1_initDatabase() throws Exception {
        // 诊断: 记录初始化前的数据库上下文
        logCurrentDatabase("before init");
        logTableCountsPerSchema();

        // 执行 init_database.sql
        executeSqlFile("sql/init_database.sql");

        // 诊断: 记录初始化后的数据库上下文
        logCurrentDatabase("after init");
        logTableCountsPerSchema();

        // 立即校验核心表是否存在（不等后续测试才发现）
        verifyCoreTableExists("pro_work_order");
        verifyCoreTableExists("base_item");

        // 验证所有核心表存在
        assertTableExists("pro_work_order");
        assertTableExists("pro_work_process");
        assertTableExists("qms_inspection");
        assertTableExists("base_route");
        assertTableExists("base_process");
        System.out.println("[V34 Migration] init_database.sql executed successfully");
    }

    // ==================== 测试2: 第一次执行 V3.4 Migration ====================

    @Test
    @Order(2)
    void test2_firstMigration() throws Exception {
        logCurrentDatabase("before first migration");
        executeSqlFile("sql/migration_v3.4_workflow_state_machine.sql");
        logCurrentDatabase("after first migration");
        System.out.println("[V34 Migration] First migration execution completed");
    }

    // ==================== 测试3: 第二次执行 V3.4 Migration (幂等) ====================

    @Test
    @Order(3)
    void test3_secondMigration() throws Exception {
        // 第二次执行应成功（幂等）
        executeSqlFile("sql/migration_v3.4_workflow_state_machine.sql");
        System.out.println("[V34 Migration] Second migration execution completed (idempotent)");
    }

    // ==================== 测试4: Schema 结构验证 ====================

    @Test
    @Order(4)
    void test4_schemaVerification() throws Exception {
        // pro_work_order 字段
        assertColumnExists("pro_work_order", "request_id", "varchar");
        assertColumnExists("pro_work_order", "version", "int");
        assertColumnExists("pro_work_order", "actual_start_time", "datetime");
        assertColumnExists("pro_work_order", "actual_end_time", "datetime");

        // pro_work_process 字段
        assertColumnExists("pro_work_process", "request_id", "varchar");
        assertColumnExists("pro_work_process", "version", "int");
        assertColumnExists("pro_work_process", "step_seq", "int");
        assertColumnExists("pro_work_process", "rework_count", "int");
        assertColumnExists("pro_work_process", "qc_result_note", "varchar");

        // qms_inspection.version
        assertColumnExists("qms_inspection", "version", "int");

        // 唯一索引
        assertIndexExists("pro_work_process", "uk_wp_wo_step");

        // 表
        assertTableExists("pro_status_transition_log");
        assertTableExists("pro_idempotency_record");
        assertTableExists("pro_message_consume_log");

        // 幂等表唯一索引
        assertIndexExists("pro_idempotency_record", "uk_idm_biz_key");
        assertIndexExists("pro_message_consume_log", "uk_mcl_event_id");

        System.out.println("[V34 Migration] Schema verification passed");
    }

    // ==================== 测试5: 历史数据保留 ====================

    @Test
    @Order(5)
    void test5_dataPreservation() throws Exception {
        // 插入测试工单和工序
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("INSERT INTO base_item (item_id, item_code, item_name, item_type, unit) " +
                    "VALUES (99901, 'TEST-ITEM-001', '测试产品', '0', '个')");
            stmt.execute("INSERT INTO base_process (process_id, process_code, process_name) " +
                    "VALUES (99901, 'TEST-PROC-001', '测试工序')");
            stmt.execute("INSERT INTO pro_work_order (work_order_id, work_order_no, item_id, plan_qty, unit, status) " +
                    "VALUES (99901, 'TEST-WO-001', 99901, 100, '个', '0')");
            stmt.execute("INSERT INTO pro_work_process (process_record_id, work_order_id, process_id, status, step_seq) " +
                    "VALUES (99901, 99901, 99901, '0', 1)");
        }

        // 再次执行 Migration（幂等）
        executeSqlFile("sql/migration_v3.4_workflow_state_machine.sql");

        // 验证历史数据未丢失
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(
                     "SELECT work_order_no, status, plan_qty FROM pro_work_order WHERE work_order_id = 99901")) {
            assertTrue(rs.next(), "历史工单不应丢失");
            assertEquals("TEST-WO-001", rs.getString("work_order_no"));
            assertEquals("0", rs.getString("status"));
        }

        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(
                     "SELECT step_seq, status FROM pro_work_process WHERE process_record_id = 99901")) {
            assertTrue(rs.next(), "历史工序不应丢失");
            assertEquals(1, rs.getInt("step_seq"));
            assertEquals("0", rs.getString("status"));
        }

        System.out.println("[V34 Migration] Data preservation verified");
    }

    // ==================== SQL 文件执行器 ====================

    /**
     * 执行 SQL 文件。
     * 使用 MySQL CLI 在容器内执行，正确支持 DELIMITER、存储过程等语法。
     * 数据库由 JDBC URL / mysql CLI 参数指定，SQL 文件本身不切换数据库。
     */
    private void executeSqlFile(String resourcePath) throws Exception {
        // 解析 SQL 文件路径：支持从 Maven 根目录或模块目录启动
        Path sqlFile = resolveSqlFilePath(resourcePath);

        // 诊断日志：SQL 文件信息
        System.out.println("[V34 Migration] SQL file path: " + sqlFile.toAbsolutePath());
        System.out.println("[V34 Migration] SQL file exists: " + Files.exists(sqlFile));
        System.out.println("[V34 Migration] SQL file size: " + Files.size(sqlFile) + " bytes");

        // 复制 SQL 文件到 MySQL 容器
        MountableFile mf = MountableFile.forHostPath(sqlFile);
        mysql.copyFileToContainer(mf, "/tmp/exec.sql");

        // 使用 MySQL CLI 的 source 命令执行（正确处理 DELIMITER、存储过程等）
        // 不使用 shell 重定向，兼容所有 MySQL 容器镜像
        org.testcontainers.containers.Container.ExecResult result = mysql.execInContainer(
                "mysql", "-u", "test", "-ptest",
                "--default-character-set=utf8mb4", "bike_mes_v34_test",
                "-e", "source /tmp/exec.sql");

        // 输出结果
        System.out.println("[V34 Migration] MySQL CLI exit code: " + result.getExitCode());
        String stdout = result.getStdout();
        if (stdout != null && !stdout.isEmpty()) {
            System.out.println("[V34 Migration] MySQL CLI stdout: " + stdout);
        }
        String stderr = result.getStderr();
        if (stderr != null && !stderr.isEmpty()) {
            // MySQL CLI 在命令行传密码时会输出警告，这是正常的
            if (!stderr.contains("Using a password on the command line interface can be insecure")) {
                System.err.println("[V34 Migration] MySQL CLI stderr: " + stderr);
            }
        }

        // 任何非零退出码都视为失败，不吞异常
        if (result.getExitCode() != 0) {
            throw new RuntimeException(
                    "[V34 Migration] SQL execution FAILED (exit code " + result.getExitCode() + ")\n" +
                    "  File: " + sqlFile.toAbsolutePath() + "\n" +
                    "  Database: bike_mes_v34_test\n" +
                    "  Stderr: " + (stderr != null ? stderr : "(none)") + "\n" +
                    "  Stdout: " + (stdout != null ? stdout : "(none)"));
        }

        System.out.println("[V34 Migration] SQL file executed successfully: " + resourcePath);
    }

    /**
     * 解析 SQL 文件路径。
     * Maven 运行测试时工作目录可能是项目根目录或模块目录，两者都尝试。
     * 优先从项目根目录查找（sql/xxx），其次从模块目录向上（../sql/xxx）。
     */
    private Path resolveSqlFilePath(String resourcePath) {
        // 尝试1: 从项目根目录（Maven 默认工作目录）
        Path candidate = Paths.get(resourcePath);
        if (Files.exists(candidate)) {
            return candidate.toAbsolutePath().normalize();
        }
        // 尝试2: 从 bike-assembly-server/ 模块目录向上到项目根目录
        candidate = Paths.get("../", resourcePath);
        if (Files.exists(candidate)) {
            return candidate.toAbsolutePath().normalize();
        }
        // 文件未找到，返回项目根目录相对路径用于错误报告
        return Paths.get(resourcePath).toAbsolutePath().normalize();
    }

    // ==================== 诊断方法 ====================

    private String getCurrentDatabase() throws Exception {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT DATABASE()")) {
            rs.next();
            return rs.getString(1);
        }
    }

    private void logCurrentDatabase(String label) throws Exception {
        System.out.println("[V34 Migration] Database " + label + ": " + getCurrentDatabase());
    }

    private void logTableCountsPerSchema() throws Exception {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(
                     "SELECT table_schema, COUNT(*) AS table_count " +
                     "FROM information_schema.tables " +
                     "WHERE table_schema NOT IN ('information_schema', 'mysql', 'performance_schema', 'sys') " +
                     "GROUP BY table_schema ORDER BY table_schema")) {
            while (rs.next()) {
                System.out.println("[V34 Migration] schema=" + rs.getString(1) +
                        ", tables=" + rs.getInt(2));
            }
        }
    }

    /**
     * 立即校验核心表是否在正确的数据库中创建。
     * 与 assertTableExists 不同，此方法在失败时输出明确的错误消息。
     */
    private void verifyCoreTableExists(String tableName) throws Exception {
        String currentDb = getCurrentDatabase();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(
                     "SELECT COUNT(*) FROM information_schema.TABLES " +
                     "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = '" + tableName + "'")) {
            rs.next();
            if (rs.getInt(1) == 0) {
                throw new RuntimeException(
                        "init_database.sql completed but required table " + tableName +
                        " was not created in database " + currentDb);
            }
            System.out.println("[V34 Migration] Core table verified: " + tableName + " exists in " + currentDb);
        }
    }

    // ==================== 断言方法 ====================

    private void assertTableExists(String table) throws Exception {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(
                     "SELECT COUNT(*) FROM information_schema.TABLES " +
                     "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = '" + table + "'")) {
            rs.next();
            assertTrue(rs.getInt(1) > 0, "Table should exist: " + table);
        }
    }

    private void assertColumnExists(String table, String column, String type) throws Exception {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(
                     "SELECT DATA_TYPE FROM information_schema.COLUMNS " +
                     "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = '" + table +
                     "' AND COLUMN_NAME = '" + column + "'")) {
            assertTrue(rs.next(), "Column should exist: " + table + "." + column);
            if (type != null) {
                String actualType = rs.getString("DATA_TYPE").toLowerCase();
                assertTrue(actualType.contains(type.toLowerCase()),
                        table + "." + column + " type: expected " + type + " got " + actualType);
            }
        }
    }

    private void assertIndexExists(String table, String indexName) throws Exception {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(
                     "SELECT COUNT(*) FROM information_schema.STATISTICS " +
                     "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = '" + table +
                     "' AND INDEX_NAME = '" + indexName + "'")) {
            rs.next();
            assertTrue(rs.getInt(1) > 0, "Index should exist: " + table + "." + indexName);
        }
    }
}
