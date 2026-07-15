-- ============================================================
-- Migration: 密码复杂度与账号安全策略
-- 新增 sys_user 安全字段 + 密码历史表 + 系统配置。
-- 可重复执行（幂等）。
-- ============================================================

DROP PROCEDURE IF EXISTS `pw_add_column_if_missing`;

DELIMITER //

CREATE PROCEDURE `pw_add_column_if_missing`(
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

-- ==================== sys_user 安全字段 ====================
CALL pw_add_column_if_missing('sys_user', 'password_changed_at', "DATETIME   NULL     COMMENT '密码最后修改时间'");
CALL pw_add_column_if_missing('sys_user', 'password_expire_at', "DATETIME   NULL     COMMENT '密码过期时间'");
CALL pw_add_column_if_missing('sys_user', 'must_change_password', "TINYINT NOT NULL DEFAULT 0 COMMENT '是否必须修改密码: 0=否 1=是'");
CALL pw_add_column_if_missing('sys_user', 'login_fail_count',   "INT     NOT NULL DEFAULT 0 COMMENT '连续登录失败次数'");
CALL pw_add_column_if_missing('sys_user', 'locked_until',       "DATETIME   NULL     COMMENT '账号锁定截止时间'");
CALL pw_add_column_if_missing('sys_user', 'last_login_time',    "DATETIME   NULL     COMMENT '最后登录时间'");
CALL pw_add_column_if_missing('sys_user', 'last_login_ip',      "VARCHAR(64) NULL    COMMENT '最后登录IP'");

-- ==================== 密码历史表 ====================
CREATE TABLE IF NOT EXISTS `sys_user_password_history` (
    `history_id`   BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`      BIGINT       NOT NULL COMMENT '用户ID',
    `password_hash` VARCHAR(128) NOT NULL COMMENT 'BCrypt 密码哈希',
    `create_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`history_id`),
    INDEX `idx_uph_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='密码历史表';

-- ==================== 系统配置默认值 ====================
INSERT INTO `sys_config` (`config_key`, `config_value`, `config_name`, `remark`) VALUES
('password.min_length', '8', '密码最小长度', '默认8位'),
('password.max_length', '64', '密码最大长度', '默认64位'),
('password.history_count', '5', '密码历史保留数', '最近N次密码不可重复使用'),
('password.expire_days', '90', '密码过期天数', '0=永不过期'),
('login.max_fail_count', '5', '登录最大失败次数', '连续失败N次锁定'),
('login.lock_minutes', '15', '登录锁定分钟数', '锁定N分钟后自动解锁')
ON DUPLICATE KEY UPDATE `config_name` = VALUES(`config_name`), `remark` = VALUES(`remark`);

DROP PROCEDURE IF EXISTS `pw_add_column_if_missing`;
