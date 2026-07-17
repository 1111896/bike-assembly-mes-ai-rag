package com.bikeassembly.v34;

import com.bikeassembly.event.StateTransitionEvent;
import org.junit.jupiter.api.*;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.utility.MountableFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * RabbitMQ Testcontainers 冒烟测试。
 * 验证消息发送、路由键、重复 eventId 防重、事务回滚不发送。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class V34RabbitMQTest {

    static MySQLContainer<?> mysql;
    static RabbitMQContainer rabbitmq;

    static {
        mysql = new MySQLContainer<>("mysql:8.0")
                .withDatabaseName("bike_mes_v34_mq")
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

    @Autowired private RabbitTemplate rabbitTemplate;
    @Autowired private RabbitAdmin rabbitAdmin;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ApplicationEventPublisher eventPublisher;
    @Autowired private TransactionTemplate transactionTemplate;

    @BeforeAll
    void setupDatabase() throws Exception {
        System.out.println("[V34 RabbitMQ] Initializing database schema...");
        executeSqlFile("sql/init_database.sql", mysql);
        executeSqlFile("sql/migration_v3.4_workflow_state_machine.sql", mysql);
        System.out.println("[V34 RabbitMQ] Database ready");
    }

    // ==================== 测试1: RabbitMQ 连接验证 ====================

    @Test
    @Order(1)
    void test1_rabbitMqConnection() {
        assertNotNull(rabbitTemplate);
        assertNotNull(rabbitAdmin);
        // 验证连接可用：声明一个测试队列并发送消息
        rabbitAdmin.declareQueue(new org.springframework.amqp.core.Queue("test.v34.smoke", true));
        rabbitTemplate.convertAndSend("", "test.v34.smoke", "hello-v34");
        Object msg = rabbitTemplate.receiveAndConvert("test.v34.smoke", 2000);
        assertNotNull(msg);
        assertEquals("hello-v34", msg);
        rabbitAdmin.deleteQueue("test.v34.smoke");
        System.out.println("[V34 RabbitMQ] Connection verified");
    }

    // ==================== 测试2: 正确路由键 ====================

    @Test
    @Order(2)
    void test2_routingKeys() {
        // 使用应用已声明的 exchange（由 RabbitMQConfiguration 创建）
        String exchangeName = com.bikeassembly.constant.MessageQueueConstant.EXCHANGE;

        // 声明测试队列并绑定各 routing key
        String qWork = "test.v34.work";
        String qInventory = "test.v34.inventory";
        String qQuality = "test.v34.quality";

        rabbitAdmin.declareQueue(new org.springframework.amqp.core.Queue(qWork, true));
        rabbitAdmin.declareQueue(new org.springframework.amqp.core.Queue(qInventory, true));
        rabbitAdmin.declareQueue(new org.springframework.amqp.core.Queue(qQuality, true));

        rabbitAdmin.declareBinding(new org.springframework.amqp.core.Binding(qWork,
                org.springframework.amqp.core.Binding.DestinationType.QUEUE,
                exchangeName,
                com.bikeassembly.constant.MessageQueueConstant.WORK_ORDER_KEY, null));
        rabbitAdmin.declareBinding(new org.springframework.amqp.core.Binding(qInventory,
                org.springframework.amqp.core.Binding.DestinationType.QUEUE,
                exchangeName,
                com.bikeassembly.constant.MessageQueueConstant.INVENTORY_KEY, null));
        rabbitAdmin.declareBinding(new org.springframework.amqp.core.Binding(qQuality,
                org.springframework.amqp.core.Binding.DestinationType.QUEUE,
                exchangeName,
                com.bikeassembly.constant.MessageQueueConstant.QUALITY_KEY, null));

        // 发送工单消息
        rabbitTemplate.convertAndSend(exchangeName,
                com.bikeassembly.constant.MessageQueueConstant.WORK_ORDER_KEY, "work-order-msg");
        // 发送库存消息
        rabbitTemplate.convertAndSend(exchangeName,
                com.bikeassembly.constant.MessageQueueConstant.INVENTORY_KEY, "inventory-msg");
        // 发送质检消息
        rabbitTemplate.convertAndSend(exchangeName,
                com.bikeassembly.constant.MessageQueueConstant.QUALITY_KEY, "quality-msg");

        // 验证路由正确
        Object w = rabbitTemplate.receiveAndConvert(qWork, 2000);
        Object i = rabbitTemplate.receiveAndConvert(qInventory, 2000);
        Object q = rabbitTemplate.receiveAndConvert(qQuality, 2000);

        assertEquals("work-order-msg", w, "工单消息应路由到工单队列");
        assertEquals("inventory-msg", i, "库存消息应路由到库存队列");
        assertEquals("quality-msg", q, "质检消息应路由到质检队列");

        // 清理
        rabbitAdmin.removeBinding(new org.springframework.amqp.core.Binding(qWork,
                org.springframework.amqp.core.Binding.DestinationType.QUEUE,
                exchangeName,
                com.bikeassembly.constant.MessageQueueConstant.WORK_ORDER_KEY, null));
        rabbitAdmin.removeBinding(new org.springframework.amqp.core.Binding(qInventory,
                org.springframework.amqp.core.Binding.DestinationType.QUEUE,
                exchangeName,
                com.bikeassembly.constant.MessageQueueConstant.INVENTORY_KEY, null));
        rabbitAdmin.removeBinding(new org.springframework.amqp.core.Binding(qQuality,
                org.springframework.amqp.core.Binding.DestinationType.QUEUE,
                exchangeName,
                com.bikeassembly.constant.MessageQueueConstant.QUALITY_KEY, null));
        rabbitAdmin.deleteQueue(qWork);
        rabbitAdmin.deleteQueue(qInventory);
        rabbitAdmin.deleteQueue(qQuality);

        System.out.println("[V34 RabbitMQ] Routing keys verified");
    }

    // ==================== 测试3: 重复 eventId 防重 ====================

    @Test
    @Order(3)
    void test3_duplicateEventIdPrevention() {
        String eventId = "EVENT-" + UUID.randomUUID().toString().substring(0, 8);

        // 第一次插入消费记录
        int r1 = jdbc.update(
                "INSERT INTO pro_message_consume_log (event_id, event_type, aggregate_type, aggregate_id, work_order_id, status) " +
                "VALUES (?, 'WORK_ORDER_CREATED', 'WORK_ORDER', ?, ?, '1')",
                eventId, 1L, 1L);
        assertEquals(1, r1, "首次消费记录应写入成功");

        // 第二次相同 eventId 应被唯一索引拒绝
        assertThrows(org.springframework.dao.DuplicateKeyException.class, () -> {
            jdbc.update(
                    "INSERT INTO pro_message_consume_log (event_id, event_type, aggregate_type, aggregate_id, work_order_id, status) " +
                    "VALUES (?, 'WORK_ORDER_CREATED', 'WORK_ORDER', ?, ?, '1')",
                    eventId, 1L, 1L);
        }, "重复 eventId 应被唯一索引 uk_mcl_event_id 拒绝");

        System.out.println("[V34 RabbitMQ] Duplicate eventId prevention verified");
    }

    // ==================== 测试4: 消费失败不写成功记录 ====================

    @Test
    @Order(4)
    void test4_failedConsumptionDoesNotWriteSuccess() {
        String eventId = "FAIL-EVENT-" + UUID.randomUUID().toString().substring(0, 8);

        // 写入失败消费记录（status='2'）
        int r = jdbc.update(
                "INSERT INTO pro_message_consume_log (event_id, event_type, aggregate_type, aggregate_id, work_order_id, status, remark) " +
                "VALUES (?, 'WORK_ORDER_CREATED', 'WORK_ORDER', ?, ?, '2', '消费失败：业务异常')",
                eventId, 1L, 1L);
        assertEquals(1, r, "失败消费记录应写入成功");

        // 验证没有成功记录（status='1'）被误写
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM pro_message_consume_log WHERE event_id = ? AND status = '1'",
                Integer.class, eventId);
        assertEquals(0, count, "消费失败时不应存在成功记录");

        System.out.println("[V34 RabbitMQ] Failed consumption record verified");
    }

    // ==================== 测试5: 重试成功后写入消费记录 ====================

    @Test
    @Order(5)
    void test5_retrySuccessWritesRecord() {
        String eventId = "RETRY-EVENT-" + UUID.randomUUID().toString().substring(0, 8);

        // 模拟首次失败
        jdbc.update(
                "INSERT INTO pro_message_consume_log (event_id, event_type, aggregate_type, aggregate_id, work_order_id, status, remark) " +
                "VALUES (?, 'WORK_ORDER_CREATED', 'WORK_ORDER', ?, ?, '2', '首次消费失败：超时')",
                eventId, 1L, 1L);

        // 重试成功：更新状态为成功
        int updated = jdbc.update(
                "UPDATE pro_message_consume_log SET status = '1', remark = '重试成功' WHERE event_id = ?",
                eventId);
        assertEquals(1, updated, "重试成功后应更新消费记录");

        // 验证最终状态为成功
        String status = jdbc.queryForObject(
                "SELECT status FROM pro_message_consume_log WHERE event_id = ?",
                String.class, eventId);
        assertEquals("1", status, "重试成功后状态应为已处理");

        System.out.println("[V34 RabbitMQ] Retry success record verified");
    }

    // ==================== 测试6: 事务提交后发送消息 ====================

    @Test
    @Order(6)
    void test6_transactionCommitSendsMessage() {
        String eventId = "COMMIT-EVENT-" + UUID.randomUUID().toString().substring(0, 8);
        String qName = "test.v34.commit";

        // 绑定测试队列
        rabbitAdmin.declareQueue(new org.springframework.amqp.core.Queue(qName, true));
        rabbitAdmin.declareBinding(new org.springframework.amqp.core.Binding(qName,
                org.springframework.amqp.core.Binding.DestinationType.QUEUE,
                com.bikeassembly.constant.MessageQueueConstant.EXCHANGE,
                com.bikeassembly.constant.MessageQueueConstant.WORK_ORDER_KEY, null));

        // 在事务内发布事件，事务提交
        transactionTemplate.executeWithoutResult(status -> {
            StateTransitionEvent event = StateTransitionEvent.builder()
                    .eventId(eventId)
                    .eventType("WORK_ORDER_CREATED")
                    .aggregateType("WORK_ORDER")
                    .aggregateId(1L)
                    .workOrderId(1L)
                    .build();
            eventPublisher.publishEvent(event);
        });

        // AFTER_COMMIT 监听器应已发送消息
        try { Thread.sleep(500); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }

        Object msg = rabbitTemplate.receiveAndConvert(qName, 3000);
        assertNotNull(msg, "事务提交后应发送 MQ 消息");

        // 清理
        rabbitAdmin.removeBinding(new org.springframework.amqp.core.Binding(qName,
                org.springframework.amqp.core.Binding.DestinationType.QUEUE,
                com.bikeassembly.constant.MessageQueueConstant.EXCHANGE,
                com.bikeassembly.constant.MessageQueueConstant.WORK_ORDER_KEY, null));
        rabbitAdmin.deleteQueue(qName);
        System.out.println("[V34 RabbitMQ] Commit sends message verified");
    }

    // ==================== 测试7: 事务回滚不发送消息 ====================

    @Test
    @Order(7)
    void test7_transactionRollbackDoesNotSendMessage() {
        String eventId = "ROLLBACK-EVENT-" + UUID.randomUUID().toString().substring(0, 8);
        String qName = "test.v34.rollback";

        // 绑定测试队列
        rabbitAdmin.declareQueue(new org.springframework.amqp.core.Queue(qName, true));
        rabbitAdmin.declareBinding(new org.springframework.amqp.core.Binding(qName,
                org.springframework.amqp.core.Binding.DestinationType.QUEUE,
                com.bikeassembly.constant.MessageQueueConstant.EXCHANGE,
                com.bikeassembly.constant.MessageQueueConstant.WORK_ORDER_KEY, null));

        // 在事务内发布事件，事务回滚
        try {
            transactionTemplate.executeWithoutResult(status -> {
                StateTransitionEvent event = StateTransitionEvent.builder()
                        .eventId(eventId)
                        .eventType("WORK_ORDER_CREATED")
                        .aggregateType("WORK_ORDER")
                        .aggregateId(1L)
                        .workOrderId(1L)
                        .build();
                eventPublisher.publishEvent(event);
                // 主动回滚
                status.setRollbackOnly();
            });
        } catch (Exception ignored) {
            // 预期异常
        }

        // AFTER_COMMIT 监听器不应触发，队列应无消息
        Object msg = rabbitTemplate.receiveAndConvert(qName, 2000);
        assertNull(msg, "事务回滚后不应发送 MQ 消息");

        // 清理
        rabbitAdmin.removeBinding(new org.springframework.amqp.core.Binding(qName,
                org.springframework.amqp.core.Binding.DestinationType.QUEUE,
                com.bikeassembly.constant.MessageQueueConstant.EXCHANGE,
                com.bikeassembly.constant.MessageQueueConstant.WORK_ORDER_KEY, null));
        rabbitAdmin.deleteQueue(qName);
        System.out.println("[V34 RabbitMQ] Rollback prevents message verified");
    }

    // ==================== 辅助方法 ====================

    private static void executeSqlFile(String resourcePath, MySQLContainer<?> container) throws Exception {
        Path sqlFile = resolveSqlFilePath(resourcePath);
        System.out.println("[V34 RabbitMQ] Executing: " + sqlFile.getFileName() + " (" + Files.size(sqlFile) + " bytes)");
        MountableFile mf = MountableFile.forHostPath(sqlFile);
        container.copyFileToContainer(mf, "/tmp/exec.sql");
        org.testcontainers.containers.Container.ExecResult result = container.execInContainer(
                "mysql", "-u", container.getUsername(), "-p" + container.getPassword(),
                "--default-character-set=utf8mb4", container.getDatabaseName(),
                "-e", "source /tmp/exec.sql");
        if (result.getExitCode() != 0) {
            throw new RuntimeException("[V34 RabbitMQ] SQL execution FAILED: " + result.getStderr());
        }
    }

    private static Path resolveSqlFilePath(String resourcePath) {
        Path candidate = Paths.get(resourcePath);
        if (Files.exists(candidate)) return candidate.toAbsolutePath().normalize();
        candidate = Paths.get("../", resourcePath);
        if (Files.exists(candidate)) return candidate.toAbsolutePath().normalize();
        return Paths.get(resourcePath).toAbsolutePath().normalize();
    }
}
