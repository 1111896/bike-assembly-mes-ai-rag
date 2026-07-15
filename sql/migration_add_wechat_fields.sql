-- ============================================================
-- Migration: Add WeChat mini-program fields to sys_user
-- Run this against an existing database to add openid and avatar support.
-- 可重复执行（使用存储过程安全 ALTER）
-- 兼容 MySQL 5.7+ / 8.0+
-- ============================================================

-- ==================== 安全 ALTER 辅助存储过程 ====================

DROP PROCEDURE IF EXISTS `wx_add_column_if_missing`;
DROP PROCEDURE IF EXISTS `wx_add_index_if_missing`;

DELIMITER //

CREATE PROCEDURE `wx_add_column_if_missing`(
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

CREATE PROCEDURE `wx_add_index_if_missing`(
    IN tbl_name   VARCHAR(128),
    IN idx_name   VARCHAR(128),
    IN idx_type   VARCHAR(32),   -- 'UNIQUE' or 'INDEX'
    IN idx_cols   VARCHAR(512)
)
BEGIN
    DECLARE cnt INT DEFAULT 0;
    SELECT COUNT(*) INTO cnt
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = tbl_name
      AND INDEX_NAME = idx_name;

    IF cnt = 0 THEN
        IF idx_type = 'UNIQUE' THEN
            SET @dyn_sql = CONCAT('CREATE UNIQUE INDEX `', idx_name, '` ON `', tbl_name, '` (', idx_cols, ')');
        ELSE
            SET @dyn_sql = CONCAT('CREATE INDEX `', idx_name, '` ON `', tbl_name, '` (', idx_cols, ')');
        END IF;
        PREPARE stmt FROM @dyn_sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END //

DELIMITER ;

-- ==================== Section A: 添加 openid 字段 ====================
CALL wx_add_column_if_missing('sys_user', 'openid', "VARCHAR(128) NULL COMMENT '微信openid' AFTER `role_id`");

-- ==================== Section B: 添加 avatar 字段 ====================
CALL wx_add_column_if_missing('sys_user', 'avatar', "VARCHAR(512) NULL COMMENT '微信头像URL' AFTER `openid`");

-- ==================== Section C: 添加 update_time 字段（若不存在） ====================
CALL wx_add_column_if_missing('sys_user', 'update_time', "DATETIME NULL COMMENT '更新时间' AFTER `create_time`");

-- ==================== Section D: 唯一索引（防止同一 openid 重复注册） ====================
-- 先检查是否有重复的 openid（不含 NULL 和空字符串），有则报告
SELECT CONCAT('=== openid 重复检查 ===') AS step;
SELECT openid, COUNT(*) AS cnt
FROM sys_user
WHERE openid IS NOT NULL AND openid != ''
GROUP BY openid
HAVING COUNT(*) > 1;

-- 添加唯一索引
CALL wx_add_index_if_missing('sys_user', 'uk_sys_user_openid', 'UNIQUE', 'openid');

-- ==================== 清理存储过程 ====================
DROP PROCEDURE IF EXISTS `wx_add_column_if_missing`;
DROP PROCEDURE IF EXISTS `wx_add_index_if_missing`;

-- ==================== 验证 ====================
SELECT '=== sys_user 表结构验证 ===' AS step;
SHOW COLUMNS FROM sys_user;
SHOW INDEX FROM sys_user;

-- ==================== DONE ====================
