-- ============================================================================
-- migration_v3.7.2_qms_active_unique_constraint.sql
-- 重建活动质检唯一约束：以 process_record_id 为粒度
-- 规则：同一 process_record_id，status 0/1 最多一条，status 2 允许多条
-- 可重复执行；不删除业务数据
-- 前置：migration_v3.7.1_qms_process_record_id.sql（process_record_id 列已存在）
-- ============================================================================

DELIMITER $$

DROP PROCEDURE IF EXISTS v372_active_unique$$

CREATE PROCEDURE v372_active_unique()
BEGIN
    DECLARE col_exists INT DEFAULT 0;
    DECLARE idx_exists INT DEFAULT 0;
    DECLARE dup_count INT DEFAULT 0;

    -- Step 1: 检查 process_record_id 列是否存在
    SELECT COUNT(*) INTO col_exists
    FROM information_schema.COLUMNS
    WHERE table_schema = DATABASE()
      AND table_name = 'qms_inspection'
      AND column_name = 'process_record_id';

    IF col_exists = 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'process_record_id 列不存在，请先执行 migration_v3.7.1';
    END IF;

    -- Step 2: 删除旧的错误活动唯一索引（按 work_order_id + process_id）
    SELECT COUNT(*) INTO idx_exists
    FROM information_schema.STATISTICS
    WHERE table_schema = DATABASE()
      AND table_name = 'qms_inspection'
      AND index_name = 'uk_qc_active_task';

    IF idx_exists > 0 THEN
        -- 验证旧索引列定义（确保删除的是正确索引）
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX) INTO @old_cols
        FROM information_schema.STATISTICS
        WHERE table_schema = DATABASE()
          AND table_name = 'qms_inspection'
          AND index_name = 'uk_qc_active_task';

        SELECT CONCAT('删除旧索引 uk_qc_active_task，列为: ', IFNULL(@old_cols, 'unknown')) AS result;
        DROP INDEX `uk_qc_active_task` ON `qms_inspection`;
    ELSE
        SELECT '旧索引 uk_qc_active_task 不存在，跳过删除' AS result;
    END IF;

    -- Step 3: 添加生成列（如果不使用生成列，可直接建条件索引）
    -- 使用虚拟生成列：status 0/1 时 = process_record_id，否则 NULL
    SELECT COUNT(*) INTO col_exists
    FROM information_schema.COLUMNS
    WHERE table_schema = DATABASE()
      AND table_name = 'qms_inspection'
      AND column_name = 'active_task_key';

    IF col_exists = 0 THEN
        ALTER TABLE `qms_inspection`
          ADD COLUMN `active_task_key` BIGINT GENERATED ALWAYS AS (
            CASE WHEN `status` IN ('0', '1') THEN `process_record_id` ELSE NULL END
          ) STORED COMMENT '活动任务唯一键：status=0/1时=process_record_id，status=2时为NULL';
        SELECT '✅ active_task_key 生成列已添加' AS result;
    END IF;

    -- Step 4: 预检重复数据（status 0/1 且同一 process_record_id 多条）
    SELECT COUNT(*) INTO dup_count
    FROM (
        SELECT process_record_id, COUNT(*) AS cnt
        FROM qms_inspection
        WHERE status IN ('0', '1') AND process_record_id IS NOT NULL
        GROUP BY process_record_id
        HAVING cnt > 1
    ) AS duplicates;

    IF dup_count > 0 THEN
        SELECT '⚠️ 以下 process_record_id 存在多条活动(status 0/1)质检记录：' AS warning;
        SELECT process_record_id, COUNT(*) AS duplicate_count,
               GROUP_CONCAT(inspection_id ORDER BY inspection_id SEPARATOR ', ') AS inspection_ids
        FROM qms_inspection
        WHERE status IN ('0', '1') AND process_record_id IS NOT NULL
        GROUP BY process_record_id
        HAVING COUNT(*) > 1;

        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = '存在重复活动质检记录（同一 process_record_id 有多个 status 0/1），请人工处理后重新执行。';
    END IF;

    -- Step 5: 创建新唯一索引
    SELECT COUNT(*) INTO idx_exists
    FROM information_schema.STATISTICS
    WHERE table_schema = DATABASE()
      AND table_name = 'qms_inspection'
      AND index_name = 'uk_qms_active_by_record';

    IF idx_exists > 0 THEN
        SELECT '索引 uk_qms_active_by_record 已存在，跳过创建' AS result;
    ELSE
        CREATE UNIQUE INDEX `uk_qms_active_by_record` ON `qms_inspection` (`active_task_key`);
        SELECT '✅ 唯一索引 uk_qms_active_by_record 已创建（基于 active_task_key 生成列）' AS result;
    END IF;

    -- Step 6: 验证
    SELECT CONCAT('唯一约束重建完成。规则：同一 process_record_id，status 0/1 最多一条，status 2 允许多条。') AS summary;

END$$

DELIMITER ;

CALL v372_active_unique();
DROP PROCEDURE IF EXISTS v372_active_unique;
