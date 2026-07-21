-- ============================================================
-- V3.4 Test DB Auto-Migration
-- 测试启动时自动执行，确保 Schema 完整
-- 使用 ALTER TABLE ... ADD COLUMN IF NOT EXISTS 风格（MySQL 8 不原生支持 IF NOT EXISTS,
-- 因此每个语句独立执行，由 continue-on-error 保证幂等）
-- ============================================================

-- pro_work_order 字段
ALTER TABLE pro_work_order ADD COLUMN IF NOT EXISTS version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号'
--@@
ALTER TABLE pro_work_order ADD COLUMN IF NOT EXISTS actual_start_time DATETIME NULL COMMENT '实际开始时间'
--@@
ALTER TABLE pro_work_order ADD COLUMN IF NOT EXISTS actual_end_time DATETIME NULL COMMENT '实际完工时间'
--@@
ALTER TABLE pro_work_order ADD COLUMN IF NOT EXISTS request_id VARCHAR(64) NULL COMMENT '请求追踪ID'
--@@

-- pro_work_process 字段
ALTER TABLE pro_work_process ADD COLUMN IF NOT EXISTS version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号'
--@@
ALTER TABLE pro_work_process ADD COLUMN IF NOT EXISTS step_seq INT NOT NULL DEFAULT 0 COMMENT '工序顺序号'
--@@
ALTER TABLE pro_work_process ADD COLUMN IF NOT EXISTS rework_count INT NOT NULL DEFAULT 0 COMMENT '返工次数'
--@@
ALTER TABLE pro_work_process ADD COLUMN IF NOT EXISTS qc_result_note VARCHAR(500) NULL COMMENT '质检备注'
--@@
ALTER TABLE pro_work_process ADD COLUMN IF NOT EXISTS request_id VARCHAR(64) NULL COMMENT '请求追踪ID'
--@@

-- qms_inspection
ALTER TABLE qms_inspection ADD COLUMN IF NOT EXISTS version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号'
--@@

-- step_seq 唯一索引（如果列存在且索引不存在）
CREATE UNIQUE INDEX IF NOT EXISTS uk_wp_wo_step ON pro_work_process (work_order_id, step_seq)
--@@

-- 状态流转日志表
CREATE TABLE IF NOT EXISTS pro_status_transition_log (
    log_id BIGINT NOT NULL AUTO_INCREMENT,
    entity_type VARCHAR(32) NOT NULL,
    entity_id BIGINT NOT NULL,
    from_status CHAR(1) NOT NULL,
    to_status CHAR(1) NOT NULL,
    action VARCHAR(32) NOT NULL,
    operator_user_id BIGINT NULL,
    operator_name VARCHAR(64) NULL,
    request_id VARCHAR(64) NULL,
    remark VARCHAR(500) NULL,
    transition_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (log_id),
    INDEX idx_tsl_entity (entity_type, entity_id),
    INDEX idx_tsl_time (transition_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
--@@

-- 幂等记录表 (V3.7: operator_id NOT NULL, uk_idm_user_op_key, updated_at)
CREATE TABLE IF NOT EXISTS pro_idempotency_record (
    id BIGINT NOT NULL AUTO_INCREMENT,
    idempotency_key VARCHAR(128) NOT NULL,
    business_type VARCHAR(32) NOT NULL,
    business_id BIGINT NULL,
    action VARCHAR(64) NOT NULL,
    request_hash VARCHAR(128) NOT NULL,
    process_status CHAR(1) NOT NULL DEFAULT '0',
    response_code INT NULL,
    response_data TEXT NULL,
    operator_id BIGINT NOT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP,
    expire_time DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_idm_user_op_key (operator_id, business_type, action, idempotency_key),
    INDEX idx_idm_expire (expire_time),
    INDEX idx_idm_status (process_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
--@@

-- 消息消费记录表
CREATE TABLE IF NOT EXISTS pro_message_consume_log (
    log_id BIGINT NOT NULL AUTO_INCREMENT,
    event_id VARCHAR(128) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    aggregate_type VARCHAR(32) NOT NULL,
    aggregate_id BIGINT NOT NULL,
    work_order_id BIGINT NULL,
    message_body TEXT NULL,
    status CHAR(1) NOT NULL DEFAULT '0',
    consume_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    remark VARCHAR(500) NULL,
    PRIMARY KEY (log_id),
    UNIQUE KEY uk_mcl_event_id (event_id),
    INDEX idx_mcl_aggregate (aggregate_type, aggregate_id),
    INDEX idx_mcl_time (consume_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
--@@
