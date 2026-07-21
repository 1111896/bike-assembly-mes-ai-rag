-- ============================================================
-- Migration: V3.4 工序流转状态机完整闭环
-- 添加 step_seq 唯一索引、request_id 审计字段、
-- 独立幂等记录表、qms_inspection 乐观锁 version、
-- 消息消费记录表、状态流转日志表。
-- 可重复执行（幂等）。
-- ============================================================

-- ==================== 安全 ALTER 存储过程 ====================
DROP PROCEDURE IF EXISTS `v34_add_column_if_missing`;

DELIMITER //

CREATE PROCEDURE `v34_add_column_if_missing`(
    IN tbl_name VARCHAR(128),
    IN col_name VARCHAR(128),
    IN col_def  VARCHAR(512)
)
BEGIN
    DECLARE cnt INT DEFAULT 0;
    SELECT COUNT(*) INTO cnt
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = tbl_name
      AND COLUMN_NAME = col_name;

    IF cnt = 0 THEN
        SET @dyn_sql = CONCAT('ALTER TABLE `', tbl_name, '` ADD COLUMN `', col_name, '` ', col_def);
        PREPARE stmt FROM @dyn_sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END //

DELIMITER ;

-- ==================== 安全添加索引的存储过程 ====================
DROP PROCEDURE IF EXISTS `v34_add_index_if_missing`;

DELIMITER //

CREATE PROCEDURE `v34_add_index_if_missing`(
    IN tbl_name VARCHAR(128),
    IN idx_name VARCHAR(128),
    IN idx_def  VARCHAR(512)
)
BEGIN
    DECLARE cnt INT DEFAULT 0;
    SELECT COUNT(*) INTO cnt
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = tbl_name
      AND INDEX_NAME = idx_name;

    IF cnt = 0 THEN
        SET @dyn_sql = CONCAT('CREATE UNIQUE INDEX `', idx_name, '` ON `', tbl_name, '` ', idx_def);
        PREPARE stmt FROM @dyn_sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END //

DELIMITER ;

-- ==================== pro_work_order 新增字段 ====================
CALL v34_add_column_if_missing('pro_work_order', 'request_id',
    "VARCHAR(64) NULL COMMENT '请求追踪ID（审计用，非幂等唯一约束）'");
CALL v34_add_column_if_missing('pro_work_order', 'version',
    "INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号'");
CALL v34_add_column_if_missing('pro_work_order', 'actual_start_time',
    "DATETIME NULL COMMENT '实际开始时间'");
CALL v34_add_column_if_missing('pro_work_order', 'actual_end_time',
    "DATETIME NULL COMMENT '实际结束时间'");

-- ==================== pro_work_process 新增字段 ====================
CALL v34_add_column_if_missing('pro_work_process', 'request_id',
    "VARCHAR(64) NULL COMMENT '请求追踪ID（审计用，非幂等唯一约束）'");
CALL v34_add_column_if_missing('pro_work_process', 'version',
    "INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号'");
CALL v34_add_column_if_missing('pro_work_process', 'step_seq',
    "INT NOT NULL DEFAULT 0 COMMENT '工序步骤序号'");
CALL v34_add_column_if_missing('pro_work_process', 'rework_count',
    "INT NOT NULL DEFAULT 0 COMMENT '返工次数'");
CALL v34_add_column_if_missing('pro_work_process', 'qc_result_note',
    "VARCHAR(500) NULL COMMENT '质检结果备注'");

-- ==================== pro_work_process step_seq 唯一索引 ====================
-- ⚠️ 警告：以下 DELETE 语句会静默删除重复工序的业务数据，已注释。
-- 这是不可逆的破坏性操作，不应在生产环境自动执行。
-- 如需清理重复数据，请使用 migration_v3.6_unique_constraint_safe.sql（包含预检和安全中止）。
-- 如果当前是全新部署（空库），可直接执行下面的 CREATE UNIQUE INDEX。
-- DELETE p1 FROM pro_work_process p1
-- INNER JOIN pro_work_process p2
-- WHERE p1.process_record_id < p2.process_record_id
--   AND p1.work_order_id = p2.work_order_id
--   AND p1.step_seq = p2.step_seq
--   AND p1.step_seq > 0;

CALL v34_add_index_if_missing('pro_work_process', 'uk_wp_wo_step',
    "(`work_order_id`, `step_seq`)");

-- ==================== qms_inspection 新增 version (乐观锁) ====================
CALL v34_add_column_if_missing('qms_inspection', 'version',
    "INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号'");

-- ==================== 独立幂等记录表 ====================
-- [幂等保护] 唯一索引 (operator_id, business_type, action, idempotency_key)
-- V3.7 修改：operator_id 改为 NOT NULL，唯一索引改为包含 operator_id，
--   新增 updated_at 列和 idx_idm_status 索引
CREATE TABLE IF NOT EXISTS `pro_idempotency_record` (
    `id`               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `idempotency_key`  VARCHAR(128) NOT NULL COMMENT '幂等键（客户端生成，建议UUID）',
    `business_type`    VARCHAR(32)  NOT NULL COMMENT '业务类型: WORK_ORDER/WORK_PROCESS/INSPECTION',
    `business_id`      BIGINT       NULL     COMMENT '业务实体ID',
    `action`           VARCHAR(64)  NOT NULL COMMENT '操作: unified_report/start/release/rework_start/qc_pass 等',
    `request_hash`     VARCHAR(128) NOT NULL COMMENT '请求参数 SHA-256 哈希',
    `process_status`   CHAR(1)      NOT NULL DEFAULT '0' COMMENT '0=处理中 1=成功 2=失败',
    `response_code`    INT          NULL     COMMENT '业务响应码',
    `response_data`    TEXT         NULL     COMMENT '响应数据快照(JSON)',
    `operator_id`      BIGINT       NOT NULL COMMENT '操作人ID',
    `create_time`      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`       DATETIME     NULL     DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `expire_time`      DATETIME     NOT NULL COMMENT '过期时间（默认24小时后）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_idm_user_op_key` (`operator_id`, `business_type`, `action`, `idempotency_key`),
    INDEX `idx_idm_expire` (`expire_time`),
    INDEX `idx_idm_status` (`process_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='幂等记录表';

-- V3.7 迁移语句：对已存在的旧表进行结构升级
-- ALTER TABLE `pro_idempotency_record`
--     MODIFY COLUMN `operator_id` BIGINT NOT NULL COMMENT '操作人ID',
--     ADD COLUMN `updated_at` DATETIME NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间' AFTER `create_time`,
--     DROP INDEX `uk_idm_biz_key`,
--     ADD UNIQUE INDEX `uk_idm_user_op_key` (`operator_id`, `business_type`, `action`, `idempotency_key`),
--     ADD INDEX `idx_idm_status` (`process_status`);

-- ==================== 状态流转日志表 ====================
CREATE TABLE IF NOT EXISTS `pro_status_transition_log` (
    `log_id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '日志ID',
    `entity_type`       VARCHAR(32)  NOT NULL COMMENT '实体类型: WORK_ORDER / WORK_PROCESS',
    `entity_id`         BIGINT       NOT NULL COMMENT '实体主键ID',
    `from_status`       CHAR(1)      NOT NULL COMMENT '变更前状态',
    `to_status`         CHAR(1)      NOT NULL COMMENT '变更后状态',
    `action`            VARCHAR(32)  NOT NULL COMMENT '操作动作',
    `operator_user_id`  BIGINT       NULL     COMMENT '操作人ID',
    `operator_name`     VARCHAR(64)  NULL     COMMENT '操作人姓名',
    `request_id`        VARCHAR(64)  NULL     COMMENT '请求追踪ID',
    `remark`            VARCHAR(500) NULL     COMMENT '备注',
    `transition_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '变更时间',
    PRIMARY KEY (`log_id`),
    INDEX `idx_tsl_entity` (`entity_type`, `entity_id`),
    INDEX `idx_tsl_time` (`transition_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='状态流转日志表';

-- 将 request_id 列加入状态流转日志
CALL v34_add_column_if_missing('pro_status_transition_log', 'request_id',
    "VARCHAR(64) NULL COMMENT '请求追踪ID'");

-- ==================== 消息消费记录表（MQ 幂等） ====================
CREATE TABLE IF NOT EXISTS `pro_message_consume_log` (
    `log_id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '日志ID',
    `event_id`        VARCHAR(128) NOT NULL COMMENT '事件ID',
    `event_type`      VARCHAR(64)  NOT NULL COMMENT '事件类型',
    `aggregate_type`  VARCHAR(32)  NOT NULL COMMENT '聚合类型: WORK_ORDER/WORK_PROCESS',
    `aggregate_id`    BIGINT       NOT NULL COMMENT '聚合ID',
    `work_order_id`   BIGINT       NULL     COMMENT '工单ID',
    `message_body`    TEXT         NULL     COMMENT '消息体快照',
    `status`          CHAR(1)      NOT NULL DEFAULT '0' COMMENT '0=待处理 1=已处理 2=处理失败',
    `consume_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '消费时间',
    `remark`          VARCHAR(500) NULL     COMMENT '备注',
    PRIMARY KEY (`log_id`),
    UNIQUE KEY `uk_mcl_event_id` (`event_id`),
    INDEX `idx_mcl_aggregate` (`aggregate_type`, `aggregate_id`),
    INDEX `idx_mcl_time` (`consume_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='消息消费记录表（MQ幂等）';

-- 清理存储过程
DROP PROCEDURE IF EXISTS `v34_add_column_if_missing`;
DROP PROCEDURE IF EXISTS `v34_add_index_if_missing`;
