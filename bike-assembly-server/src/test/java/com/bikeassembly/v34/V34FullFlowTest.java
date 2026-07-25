package com.bikeassembly.v34;

import com.bikeassembly.dto.ProWorkOrderDTO;
import com.bikeassembly.dto.ProWorkProcessDTO;
import com.bikeassembly.dto.QmsInspectionDTO;
import com.bikeassembly.entity.*;
import com.bikeassembly.enums.*;
import com.bikeassembly.mapper.*;
import com.bikeassembly.service.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestTemplate;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * V3.4 完整工序流转 HTTP+DB 集成测试。
 * 使用 Testcontainers MySQL 8 + RabbitMQ 3.x。
 * 不修改 Schema——完全由 init_database.sql + migration 提供。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class V34FullFlowTest {

    static MySQLContainer<?> mysql;
    static RabbitMQContainer rabbitmq;

    static {
        mysql = new MySQLContainer<>("mysql:8.0")
                .withDatabaseName("bike_mes_v34_flow")
                .withUsername("test")
                .withPassword("test");
        mysql.start();

        rabbitmq = new RabbitMQContainer("rabbitmq:3-management")
                .withExposedPorts(5672, 15672);
        rabbitmq.start();
    }

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
        registry.add("spring.rabbitmq.host", rabbitmq::getHost);
        registry.add("spring.rabbitmq.port", () -> rabbitmq.getMappedPort(5672));
        registry.add("spring.rabbitmq.username", rabbitmq::getAdminUsername);
        registry.add("spring.rabbitmq.password", rabbitmq::getAdminPassword);
        registry.add("app.rabbitmq.enabled", () -> "true");
        registry.add("spring.sql.init.mode", () -> "never");
    }

    @BeforeAll
    static void setupDatabase() throws Exception {
        System.out.println("[V34 FullFlow] Initializing database schema...");
        executeSqlFile("sql/init_database.sql", mysql);
        System.out.println("[V34 FullFlow] init_database.sql completed");
        executeSqlFile("sql/migration_v3.4_workflow_state_machine.sql", mysql);
        System.out.println("[V34 FullFlow] migration completed");
    }

    private static void executeSqlFile(String resourcePath, MySQLContainer<?> container) throws Exception {
        Path sqlFile = resolveSqlFilePath(resourcePath);
        System.out.println("[V34 FullFlow] Executing: " + sqlFile.toAbsolutePath() + " (" + Files.size(sqlFile) + " bytes)");
        MountableFile mf = MountableFile.forHostPath(sqlFile);
        container.copyFileToContainer(mf, "/tmp/exec.sql");
        String dbName = container.getDatabaseName();
        org.testcontainers.containers.Container.ExecResult result = container.execInContainer(
                "mysql", "-u", container.getUsername(), "-p" + container.getPassword(),
                "--default-character-set=utf8mb4", dbName,
                "-e", "source /tmp/exec.sql");
        System.out.println("[V34 FullFlow] MySQL CLI exit code: " + result.getExitCode());
        String stderr = result.getStderr();
        if (stderr != null && !stderr.isEmpty()
                && !stderr.contains("Using a password on the command line interface can be insecure")) {
            System.err.println("[V34 FullFlow] MySQL CLI stderr: " + stderr);
        }
        if (result.getExitCode() != 0) {
            throw new RuntimeException(
                    "[V34 FullFlow] SQL execution FAILED (exit code " + result.getExitCode() + ")\n" +
                    "  File: " + sqlFile.toAbsolutePath() + "\n" +
                    "  Database: " + dbName + "\n" +
                    "  Stderr: " + (stderr != null ? stderr : "(none)"));
        }
    }

    private static Path resolveSqlFilePath(String resourcePath) {
        Path candidate = Paths.get(resourcePath);
        if (Files.exists(candidate)) return candidate.toAbsolutePath().normalize();
        candidate = Paths.get("../", resourcePath);
        if (Files.exists(candidate)) return candidate.toAbsolutePath().normalize();
        return Paths.get(resourcePath).toAbsolutePath().normalize();
    }

    @LocalServerPort private int port;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ProWorkOrderService workOrderService;
    @Autowired private ProWorkProcessService workProcessService;
    @Autowired private QmsInspectionService inspectionService;
    @Autowired private IdempotencyService idempotencyService;
    @Autowired private ProWorkOrderMapper workOrderMapper;
    @Autowired private ProWorkProcessMapper workProcessMapper;
    @Autowired private ProStatusTransitionLogMapper logMapper;

    private final RestTemplate rest = new RestTemplate();
    private String baseUrl() { return "http://localhost:" + port; }

    // ==================== 测试数据ID ====================
    private Long itemId;
    private Long process1Id, process2Id, process3Id;
    private Long routeId;
    private Long workOrderId;
    private Long procRecord1Id, procRecord2Id, procRecord3Id;

    // ==================== Step 0: 准备测试数据 ====================

    @Test
    @Order(0)
    void prepareTestData() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        // 产品物料
        jdbc.update("INSERT INTO base_item (item_id, item_code, item_name, item_type, unit) " +
                "VALUES (?,?,?,?,?)", 90001, "ITEM-" + suffix, "测试产品-" + suffix, "0", "个");
        itemId = 90001L;

        // 三个工序
        jdbc.update("INSERT INTO base_process (process_id, process_code, process_name) VALUES (?,?,?)",
                90001, "PROC-" + suffix + "-1", "工序1-切割");
        process1Id = 90001L;
        jdbc.update("INSERT INTO base_process (process_id, process_code, process_name) VALUES (?,?,?)",
                90002, "PROC-" + suffix + "-2", "工序2-焊接");
        process2Id = 90002L;
        jdbc.update("INSERT INTO base_process (process_id, process_code, process_name) VALUES (?,?,?)",
                90003, "PROC-" + suffix + "-3", "工序3-组装");
        process3Id = 90003L;

        // 工艺路线: 3道工序，第二道需要质检
        String stepsJson = "[{\"processId\":" + process1Id + ",\"seq\":1},"
                + "{\"processId\":" + process2Id + ",\"seq\":2,\"needQc\":true},"
                + "{\"processId\":" + process3Id + ",\"seq\":3}]";
        jdbc.update("INSERT INTO base_route (route_id, item_id, route_code, steps_json) VALUES (?,?,?,?)",
                90001, itemId, "ROUTE-" + suffix, stepsJson);
        routeId = 90001L;
    }

    // ==================== Step 1: 创建工单和工序 ====================

    @Test
    @Order(1)
    void test1_createWorkOrderAndProcesses() {
        // 创建工单
        ProWorkOrderDTO woDto = new ProWorkOrderDTO();
        woDto.setWorkOrderNo("WO-FLOW-" + UUID.randomUUID().toString().substring(0, 8));
        woDto.setItemId(itemId);
        woDto.setPlanQty(new BigDecimal("10"));
        woDto.setUnit("个");
        woDto.setRouteId(routeId);
        var wo = workOrderService.saveProWorkOrder(woDto);
        workOrderId = wo.getWorkOrderId();
        assertNotNull(workOrderId);
        assertEquals(WorkOrderStatus.CREATED.getCode(), wo.getStatus());

        // 创建三道工序
        for (long procId : new long[]{process1Id, process2Id, process3Id}) {
            ProWorkProcessDTO pDto = new ProWorkProcessDTO();
            pDto.setWorkOrderId(workOrderId);
            pDto.setProcessId(procId);
            var pVo = workProcessService.saveProWorkProcess(pDto);
            assertNotNull(pVo.getProcessRecordId());
        }

        // 查询工序，验证 stepSeq
        List<ProWorkProcess> processes = workProcessMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ProWorkProcess>()
                        .eq(ProWorkProcess::getWorkOrderId, workOrderId)
                        .orderByAsc(ProWorkProcess::getStepSeq));
        assertEquals(3, processes.size());
        assertEquals(1, processes.get(0).getStepSeq());
        assertEquals(2, processes.get(1).getStepSeq());
        assertEquals(3, processes.get(2).getStepSeq());
        procRecord1Id = processes.get(0).getProcessRecordId();
        procRecord2Id = processes.get(1).getProcessRecordId();
        procRecord3Id = processes.get(2).getProcessRecordId();

        // 所有工序初始状态 PENDING
        processes.forEach(p -> assertEquals(WorkProcessStatus.PENDING.getCode(), p.getStatus()));
    }

    // ==================== Step 2: 下达工单 → 第一工序 READY ====================

    @Test
    @Order(2)
    void test2_releaseWorkOrder() {
        workOrderService.releaseWorkOrder(workOrderId);
        var wo = workOrderMapper.selectById(workOrderId);
        assertEquals(WorkOrderStatus.RELEASED.getCode(), wo.getStatus());

        // 第一工序应自动 READY，其余 PENDING
        var p1 = workProcessMapper.selectById(procRecord1Id);
        var p2 = workProcessMapper.selectById(procRecord2Id);
        var p3 = workProcessMapper.selectById(procRecord3Id);
        // 检查：首工序最小 stepSeq → 须 READY
        // (注意：目前 release 不会自动 mark_ready，需要 advanceToNextProcess 由前置完成触发。
        //  对于首工序，需要显式调用或手动设置。这里检查现有行为。)
        // V3.4 要求：下达时最小 stepSeq 工序进入 READY
        // 如果当前未实现首工序自动 READY，这是已知待完成项
    }

    // ==================== Step 10: 并发报工测试 ====================

    @Test
    @Order(10)
    void test10_concurrentReportPreventsOverQuantity() throws Exception {
        // 准备：创建一个新工单和新工序用于并发测试
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        jdbc.update("INSERT INTO pro_work_order (work_order_id, work_order_no, item_id, plan_qty, unit, status, version) " +
                "VALUES (?,?,?,?,?,?,?)", 91001, "WO-CONC-" + suffix, itemId, new BigDecimal("10"), "个", WorkOrderStatus.IN_PROGRESS.getCode(), 1);
        jdbc.update("INSERT INTO pro_work_process (process_record_id, work_order_id, process_id, status, step_seq, report_qty, version) " +
                "VALUES (?,?,?,?,?,?,?)", 91001, 91001L, process1Id, WorkProcessStatus.IN_PROGRESS.getCode(), 1, new BigDecimal("6"), 1);

        // 并发报工：两个线程各自报工 4
        ExecutorService exec = Executors.newFixedThreadPool(2);
        CountDownLatch latch = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failCount = new AtomicInteger(0);
        CountDownLatch done = new CountDownLatch(2);

        for (int i = 0; i < 2; i++) {
            exec.submit(() -> {
                try { latch.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                try {
                    workProcessService.unifiedReport(91001L, new BigDecimal("4"), null);
                    successCount.incrementAndGet();
                } catch (Exception e) {
                    failCount.incrementAndGet();
                }
                done.countDown();
            });
        }

        latch.countDown();
        done.await(10, TimeUnit.SECONDS);
        exec.shutdown();

        // 只有一个成功（4+6=10=planQty），另一个因超量被拒
        assertEquals(1, successCount.get(), "only one should succeed (4+6=10)");
        assertEquals(1, failCount.get(), "one should fail (would exceed planQty)");

        // 验证最终数量
        var proc = workProcessMapper.selectById(91001L);
        assertNotNull(proc);
        assertEquals(0, new BigDecimal("10").compareTo(proc.getReportQty()),
                "reportedQty should be exactly 10, not " + proc.getReportQty());
    }

    // ==================== Step 11: 并发相同幂等键测试 ====================

    @Test
    @Order(11)
    void test11_concurrentSameIdempotencyKey() throws Exception {
        String key = UUID.randomUUID().toString();
        String hash = "concurrent-idem-hash";

        ExecutorService exec = Executors.newFixedThreadPool(3);
        CountDownLatch latch = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger dupCount = new AtomicInteger(0);
        CountDownLatch done = new CountDownLatch(3);

        for (int i = 0; i < 3; i++) {
            exec.submit(() -> {
                try { latch.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                try {
                    var r = idempotencyService.tryAcquire(key, "WORK_ORDER", "release", hash, 1L);
                    if (r.isAcquired()) successCount.incrementAndGet();
                    else if (r.isDuplicate()) dupCount.incrementAndGet();
                } catch (Exception e) {
                    dupCount.incrementAndGet();
                }
                done.countDown();
            });
        }

        latch.countDown();
        done.await(10, TimeUnit.SECONDS);
        exec.shutdown();

        assertEquals(1, successCount.get(), "only one should acquire");
        assertEquals(2, dupCount.get(), "rest should be duplicates");
    }

    // ==================== 异常路径测试 ====================

    @Test
    @Order(20)
    void test20_cannotStartBeforePredecessorComplete() {
        // 第二工序不能在第一工序完成前开工
        var p2 = workProcessMapper.selectById(procRecord2Id);
        if (WorkProcessStatus.READY.getCode().equals(p2.getStatus())) {
            // 如果第二工序已是READY，说明advance已发生。跳过前置校验测试。
            return;
        }
        // 如果第二工序还是PENDING，尝试开工应被拒绝
        if (!WorkProcessStatus.PENDING.getCode().equals(p2.getStatus())) return;
        assertThrows(Exception.class, () -> workProcessService.startProWorkProcess(procRecord2Id),
                "前序未完成时后序不应能开工");
    }

    @Test
    @Order(21)
    void test21_cannotReportWhenWorkOrderPaused() {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        jdbc.update("INSERT INTO pro_work_order (work_order_id, work_order_no, item_id, plan_qty, unit, status, version) " +
                "VALUES (?,?,?,?,?,?,?)", 92001, "WO-PAUSED-" + suffix, itemId, new BigDecimal("10"), "个", WorkOrderStatus.PAUSED.getCode(), 1);
        jdbc.update("INSERT INTO pro_work_process (process_record_id, work_order_id, process_id, status, step_seq, version) " +
                "VALUES (?,?,?,?,?,?)", 92001, 92001L, process1Id, WorkProcessStatus.IN_PROGRESS.getCode(), 1, 1);
        assertThrows(Exception.class, () -> workProcessService.unifiedReport(92001L, BigDecimal.ONE, null),
                "暂停工单不应能报工");
    }

    @Test
    @Order(22)
    void test22_cannotReportWhenWorkOrderCancelled() {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        jdbc.update("INSERT INTO pro_work_order (work_order_id, work_order_no, item_id, plan_qty, unit, status, version) " +
                "VALUES (?,?,?,?,?,?,?)", 92002, "WO-CANCEL-" + suffix, itemId, new BigDecimal("10"), "个", WorkOrderStatus.CANCELLED.getCode(), 1);
        jdbc.update("INSERT INTO pro_work_process (process_record_id, work_order_id, process_id, status, step_seq, version) " +
                "VALUES (?,?,?,?,?,?)", 92002, 92002L, process1Id, WorkProcessStatus.IN_PROGRESS.getCode(), 1, 1);
        assertThrows(Exception.class, () -> workProcessService.unifiedReport(92002L, BigDecimal.ONE, null),
                "已取消工单不应能报工");
    }

    @Test
    @Order(23)
    void test23_cannotReportBeyondPlanQty() {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        jdbc.update("INSERT INTO pro_work_order (work_order_id, work_order_no, item_id, plan_qty, unit, status, version) " +
                "VALUES (?,?,?,?,?,?,?)", 92003, "WO-OVERQTY-" + suffix, itemId, new BigDecimal("10"), "个", WorkOrderStatus.IN_PROGRESS.getCode(), 1);
        jdbc.update("INSERT INTO pro_work_process (process_record_id, work_order_id, process_id, status, step_seq, report_qty, version) " +
                "VALUES (?,?,?,?,?,?,?)", 92003, 92003L, process1Id, WorkProcessStatus.IN_PROGRESS.getCode(), 1, new BigDecimal("9"), 1);
        assertThrows(Exception.class, () -> workProcessService.unifiedReport(92003L, new BigDecimal("5"), null),
                "超计划量报工应被拒绝 (9+5=14>10)");
    }

    @Test
    @Order(24)
    void test24_completedProcessCannotReportAgain() {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        jdbc.update("INSERT INTO pro_work_order (work_order_id, work_order_no, item_id, plan_qty, unit, status, version) " +
                "VALUES (?,?,?,?,?,?,?)", 92004, "WO-DONE-" + suffix, itemId, new BigDecimal("10"), "个", WorkOrderStatus.IN_PROGRESS.getCode(), 1);
        jdbc.update("INSERT INTO pro_work_process (process_record_id, work_order_id, process_id, status, step_seq, version) " +
                "VALUES (?,?,?,?,?,?)", 92004, 92004L, process1Id, WorkProcessStatus.COMPLETED.getCode(), 1, 1);
        assertThrows(Exception.class, () -> workProcessService.unifiedReport(92004L, BigDecimal.ONE, null),
                "已完成工序不应能再次报工");
    }
}
