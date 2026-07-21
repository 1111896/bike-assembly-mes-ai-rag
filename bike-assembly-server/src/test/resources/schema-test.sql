-- ============================================================
-- Test Schema Init: 测试环境自动初始化 V3.4 完整 Schema
-- 幂等：所有操作使用 IF NOT EXISTS / 条件判断
-- 确保 ./mvnw clean test 即可获得完整测试数据库
-- ============================================================

-- ==================== 安全 DDL 存储过程 ====================
DROP PROCEDURE IF EXISTS `ts_add_column_if_missing`;
DELIMITER //
CREATE PROCEDURE `ts_add_column_if_missing`(
    IN tbl_name VARCHAR(128), IN col_name VARCHAR(128), IN col_def VARCHAR(512)
)
BEGIN
    DECLARE cnt INT DEFAULT 0;
    SELECT COUNT(*) INTO cnt FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = tbl_name AND COLUMN_NAME = col_name;
    IF cnt = 0 THEN
        SET @dyn_sql = CONCAT('ALTER TABLE `', tbl_name, '` ADD COLUMN `', col_name, '` ', col_def);
        PREPARE stmt FROM @dyn_sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
    END IF;
END //
DELIMITER ;

DROP PROCEDURE IF EXISTS `ts_add_index_if_missing`;
DELIMITER //
CREATE PROCEDURE `ts_add_index_if_missing`(
    IN tbl_name VARCHAR(128), IN idx_name VARCHAR(128), IN idx_def VARCHAR(512)
)
BEGIN
    DECLARE cnt INT DEFAULT 0;
    SELECT COUNT(*) INTO cnt FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = tbl_name AND INDEX_NAME = idx_name;
    IF cnt = 0 THEN
        SET @dyn_sql = CONCAT('CREATE UNIQUE INDEX `', idx_name, '` ON `', tbl_name, '` ', idx_def);
        PREPARE stmt FROM @dyn_sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
    END IF;
END //
DELIMITER ;

-- ==================== 认证安全表 ====================
CREATE TABLE IF NOT EXISTS `user_refresh_token` (
    `id` BIGINT NOT NULL AUTO_INCREMENT, `user_id` BIGINT NOT NULL,
    `client_type` VARCHAR(16) NOT NULL, `token_jti` VARCHAR(64) NOT NULL,
    `token_hash` VARCHAR(128) NOT NULL, `expires_at` DATETIME NOT NULL,
    `revoked` TINYINT NOT NULL DEFAULT 0, `revoked_at` DATETIME NULL,
    `replaced_by_jti` VARCHAR(64) NULL, `device_info` VARCHAR(256) NULL,
    `ip_address` VARCHAR(64) NULL, `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`), UNIQUE KEY `uk_token_jti` (`token_jti`),
    INDEX `idx_ut_user_client` (`user_id`, `client_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `sys_user_password_history` (
    `history_id` BIGINT NOT NULL AUTO_INCREMENT, `user_id` BIGINT NOT NULL,
    `password_hash` VARCHAR(128) NOT NULL,
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`history_id`), INDEX `idx_uph_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- sys_user 安全字段
CALL ts_add_column_if_missing('sys_user', 'password_changed_at', "DATETIME NULL COMMENT '密码最后修改时间'");
CALL ts_add_column_if_missing('sys_user', 'password_expire_at', "DATETIME NULL COMMENT '密码过期时间'");
CALL ts_add_column_if_missing('sys_user', 'must_change_password', "TINYINT NOT NULL DEFAULT 0 COMMENT '是否必须修改密码'");
CALL ts_add_column_if_missing('sys_user', 'login_fail_count', "INT NOT NULL DEFAULT 0 COMMENT '连续登录失败次数'");
CALL ts_add_column_if_missing('sys_user', 'locked_until', "DATETIME NULL COMMENT '账号锁定截止时间'");
CALL ts_add_column_if_missing('sys_user', 'last_login_time', "DATETIME NULL COMMENT '最后登录时间'");
CALL ts_add_column_if_missing('sys_user', 'last_login_ip', "VARCHAR(64) NULL COMMENT '最后登录IP'");

-- 密码安全策略
INSERT INTO `sys_config` (`config_key`, `config_value`, `config_name`, `remark`) VALUES
('password.min_length', '8', '密码最小长度', '默认8位'),
('password.max_length', '64', '密码最大长度', '默认64位'),
('password.history_count', '5', '密码历史保留数', '最近N次密码不可重复使用'),
('password.expire_days', '90', '密码过期天数', '0=永不过期'),
('login.max_fail_count', '5', '登录最大失败次数', '连续失败N次锁定'),
('login.lock_minutes', '15', '登录锁定分钟数', '锁定N分钟后自动解锁')
ON DUPLICATE KEY UPDATE `config_name` = VALUES(`config_name`), `remark` = VALUES(`remark`);

-- ==================== V3.4 状态机 Schema ====================

-- request_id 审计字段
CALL ts_add_column_if_missing('pro_work_order', 'request_id', "VARCHAR(64) NULL COMMENT '请求追踪ID（审计用）'");
CALL ts_add_column_if_missing('pro_work_process', 'request_id', "VARCHAR(64) NULL COMMENT '请求追踪ID（审计用）'");
CALL ts_add_column_if_missing('pro_work_process', 'version', "INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号'");
CALL ts_add_column_if_missing('pro_work_process', 'step_seq', "INT NOT NULL DEFAULT 0 COMMENT '工序顺序号（从1开始）'");
CALL ts_add_column_if_missing('pro_work_process', 'rework_count', "INT NOT NULL DEFAULT 0 COMMENT '返工次数'");
CALL ts_add_column_if_missing('pro_work_process', 'qc_result_note', "VARCHAR(500) NULL COMMENT '质检备注'");
CALL ts_add_column_if_missing('pro_work_order', 'version', "INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号'");
CALL ts_add_column_if_missing('pro_work_order', 'actual_start_time', "DATETIME NULL COMMENT '实际开始时间'");
CALL ts_add_column_if_missing('pro_work_order', 'actual_end_time', "DATETIME NULL COMMENT '实际完工时间'");
CALL ts_add_column_if_missing('qms_inspection', 'version', "INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号'");
CALL ts_add_column_if_missing('qms_inspection', 'process_record_id', "BIGINT NULL COMMENT '关联工序执行记录ID'");
CALL ts_add_column_if_missing('qms_inspection', 'inspection_round', "INT NOT NULL DEFAULT 1 COMMENT '质检轮次（从1开始）'");
CALL ts_add_column_if_missing('qms_inspection', 'parent_inspection_id', "BIGINT NULL COMMENT '上一张质检单ID'");
CALL ts_add_column_if_missing('qms_inspection', 'confirmed_by', "VARCHAR(64) NULL COMMENT '确认人'");
CALL ts_add_column_if_missing('qms_inspection', 'confirmed_user_id', "BIGINT NULL COMMENT '确认人ID'");
CALL ts_add_column_if_missing('qms_inspection', 'confirm_time', "DATETIME NULL COMMENT '确认时间'");
CALL ts_add_column_if_missing('qms_inspection', 'create_time', "DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'");

-- step_seq 唯一索引
DELETE p1 FROM pro_work_process p1 INNER JOIN pro_work_process p2
WHERE p1.process_record_id < p2.process_record_id
  AND p1.work_order_id = p2.work_order_id AND p1.step_seq = p2.step_seq AND p1.step_seq > 0;
CALL ts_add_index_if_missing('pro_work_process', 'uk_wp_wo_step', "(`work_order_id`, `step_seq`)");

-- 状态流转日志表
CREATE TABLE IF NOT EXISTS `pro_status_transition_log` (
    `log_id` BIGINT NOT NULL AUTO_INCREMENT, `entity_type` VARCHAR(32) NOT NULL,
    `entity_id` BIGINT NOT NULL, `from_status` CHAR(1) NOT NULL,
    `to_status` CHAR(1) NOT NULL, `action` VARCHAR(32) NOT NULL,
    `operator_user_id` BIGINT NULL, `operator_name` VARCHAR(64) NULL,
    `request_id` VARCHAR(64) NULL, `remark` VARCHAR(500) NULL,
    `transition_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`log_id`), INDEX `idx_tsl_entity` (`entity_type`, `entity_id`),
    INDEX `idx_tsl_time` (`transition_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CALL ts_add_column_if_missing('pro_status_transition_log', 'request_id', "VARCHAR(64) NULL COMMENT '请求追踪ID'");

-- 独立幂等记录表 (V3.7: operator_id NOT NULL, uk_idm_user_op_key)
CREATE TABLE IF NOT EXISTS `pro_idempotency_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT, `idempotency_key` VARCHAR(128) NOT NULL,
    `business_type` VARCHAR(32) NOT NULL, `business_id` BIGINT NULL,
    `action` VARCHAR(64) NOT NULL, `request_hash` VARCHAR(128) NOT NULL,
    `process_status` CHAR(1) NOT NULL DEFAULT '0',
    `response_code` INT NULL, `response_data` TEXT NULL,
    `operator_id` BIGINT NOT NULL, `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP,
    `expire_time` DATETIME NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_idm_user_op_key` (`operator_id`, `business_type`, `action`, `idempotency_key`),
    INDEX `idx_idm_expire` (`expire_time`),
    INDEX `idx_idm_status` (`process_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 消息消费记录表
CREATE TABLE IF NOT EXISTS `pro_message_consume_log` (
    `log_id` BIGINT NOT NULL AUTO_INCREMENT, `event_id` VARCHAR(128) NOT NULL,
    `event_type` VARCHAR(64) NOT NULL, `aggregate_type` VARCHAR(32) NOT NULL,
    `aggregate_id` BIGINT NOT NULL, `work_order_id` BIGINT NULL,
    `message_body` TEXT NULL, `status` CHAR(1) NOT NULL DEFAULT '0',
    `consume_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `remark` VARCHAR(500) NULL,
    PRIMARY KEY (`log_id`), UNIQUE KEY `uk_mcl_event_id` (`event_id`),
    INDEX `idx_mcl_aggregate` (`aggregate_type`, `aggregate_id`),
    INDEX `idx_mcl_time` (`consume_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 清理
DROP PROCEDURE IF EXISTS `ts_add_column_if_missing`;
DROP PROCEDURE IF EXISTS `ts_add_index_if_missing`;
