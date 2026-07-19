-- ============================================================================
-- migration_v3.6_qms_status_default.sql
-- 修复 qms_inspection.status 默认值：新任务应为 0 (PENDING/待录入)
-- 当前 init.sql 默认值为 '1'，与服务端语义（0=PENDING, 1=ENTERED, 2=CONFIRMED）不一致
-- 可重复执行；不修改已有业务数据
-- ============================================================================

-- Step 1: 检查表和列是否存在
SELECT COUNT(*) INTO @tbl_exists
FROM information_schema.TABLES
WHERE table_schema = DATABASE()
  AND table_name = 'qms_inspection';

SELECT COUNT(*) INTO @col_exists
FROM information_schema.COLUMNS
WHERE table_schema = DATABASE()
  AND table_name = 'qms_inspection'
  AND column_name = 'status';

-- Step 2: 读取当前默认值
SELECT COLUMN_DEFAULT INTO @cur_default
FROM information_schema.COLUMNS
WHERE table_schema = DATABASE()
  AND table_name = 'qms_inspection'
  AND column_name = 'status';

-- Step 3: 条件修复 — 仅当表存在、列存在且默认值为 '1' 时才修改
-- SIGNAL 需要 MySQL 5.5+；在存储过程中使用
DELIMITER $$

DROP PROCEDURE IF EXISTS fix_qms_status_default$$
CREATE PROCEDURE fix_qms_status_default()
BEGIN
    DECLARE tbl_exists INT DEFAULT 0;
    DECLARE col_exists INT DEFAULT 0;
    DECLARE cur_default VARCHAR(256) DEFAULT NULL;

    SELECT COUNT(*) INTO tbl_exists
    FROM information_schema.TABLES
    WHERE table_schema = DATABASE()
      AND table_name = 'qms_inspection';

    IF tbl_exists = 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'qms_inspection 表不存在，请先执行 init.sql';
    END IF;

    SELECT COUNT(*) INTO col_exists
    FROM information_schema.COLUMNS
    WHERE table_schema = DATABASE()
      AND table_name = 'qms_inspection'
      AND column_name = 'status';

    IF col_exists = 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'qms_inspection.status 列不存在';
    END IF;

    SELECT COLUMN_DEFAULT INTO cur_default
    FROM information_schema.COLUMNS
    WHERE table_schema = DATABASE()
      AND table_name = 'qms_inspection'
      AND column_name = 'status';

    -- 仅当当前默认值为 '1' 时才修改（可重复执行）
    IF cur_default = '1' THEN
        ALTER TABLE `qms_inspection`
          MODIFY COLUMN `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态: 0=待录入 1=已录入待确认 2=已确认';
        SELECT 'qms_inspection.status DEFAULT 已从 1 修改为 0' AS result;
    ELSE
        SELECT CONCAT('qms_inspection.status DEFAULT 当前已是 ', IFNULL(cur_default, 'NULL'), '，无需修改') AS result;
    END IF;

    -- 验证
    SELECT COLUMN_DEFAULT INTO cur_default
    FROM information_schema.COLUMNS
    WHERE table_schema = DATABASE()
      AND table_name = 'qms_inspection'
      AND column_name = 'status';

    SELECT CONCAT('最终默认值: ', IFNULL(cur_default, 'NULL')) AS verification;
END$$

DELIMITER ;

CALL fix_qms_status_default();
DROP PROCEDURE IF EXISTS fix_qms_status_default;
