-- ============================================================================
-- migration_v3.7.1_qms_process_record_id.sql
-- 为 qms_inspection 增加 process_record_id 列，关联 pro_work_process 主键
-- 可重复执行；不删除业务数据
-- ============================================================================

DELIMITER $$

DROP PROCEDURE IF EXISTS v371_add_process_record_id$$

CREATE PROCEDURE v371_add_process_record_id()
BEGIN
    DECLARE tbl_exists INT DEFAULT 0;
    DECLARE col_exists INT DEFAULT 0;
    DECLARE idx_exists INT DEFAULT 0;

    -- Step 1: 检查表是否存在
    SELECT COUNT(*) INTO tbl_exists
    FROM information_schema.TABLES
    WHERE table_schema = DATABASE()
      AND table_name = 'qms_inspection';

    IF tbl_exists = 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'qms_inspection 表不存在，请先执行 init.sql';
    END IF;

    -- Step 2: 检查列是否存在（可重复执行）
    SELECT COUNT(*) INTO col_exists
    FROM information_schema.COLUMNS
    WHERE table_schema = DATABASE()
      AND table_name = 'qms_inspection'
      AND column_name = 'process_record_id';

    IF col_exists = 0 THEN
        ALTER TABLE `qms_inspection`
          ADD COLUMN `process_record_id` BIGINT NULL COMMENT '关联工序执行记录ID(pro_work_process.process_record_id)'
          AFTER `process_id`;
        SELECT '✅ process_record_id 列已添加' AS result;
    ELSE
        SELECT 'process_record_id 列已存在，跳过添加' AS result;
    END IF;

    -- Step 3: 添加普通索引（可重复执行）
    SELECT COUNT(*) INTO idx_exists
    FROM information_schema.STATISTICS
    WHERE table_schema = DATABASE()
      AND table_name = 'qms_inspection'
      AND index_name = 'idx_qms_process_record';

    IF idx_exists = 0 THEN
        CREATE INDEX `idx_qms_process_record` ON `qms_inspection` (`process_record_id`);
        SELECT '✅ 索引 idx_qms_process_record 已创建' AS result;
    ELSE
        SELECT '索引 idx_qms_process_record 已存在，跳过创建' AS result;
    END IF;

    -- Step 4: 历史数据回填检查
    SELECT '=== 历史数据回填预检 ===' AS result;

    -- 4.1 唯一匹配：同一 (work_order_id, process_id) 只对应一条 process_record
    SELECT COUNT(*) INTO @unique_match
    FROM qms_inspection qi
    INNER JOIN (
        SELECT work_order_id, process_id, COUNT(*) AS cnt
        FROM pro_work_process
        GROUP BY work_order_id, process_id
        HAVING COUNT(*) = 1
    ) pp_unique ON qi.work_order_id = pp_unique.work_order_id
                AND qi.process_id = pp_unique.process_id
    WHERE qi.process_record_id IS NULL;

    SELECT CONCAT('可唯一匹配回填的记录数: ', IFNULL(@unique_match, 0)) AS result;

    -- 4.2 多条匹配：同一 (work_order_id, process_id) 对应多条 process_record
    SELECT COUNT(*) INTO @multi_match
    FROM qms_inspection qi
    INNER JOIN (
        SELECT work_order_id, process_id, COUNT(*) AS cnt
        FROM pro_work_process
        GROUP BY work_order_id, process_id
        HAVING COUNT(*) > 1
    ) pp_multi ON qi.work_order_id = pp_multi.work_order_id
               AND qi.process_id = pp_multi.process_id
    WHERE qi.process_record_id IS NULL;

    IF @multi_match > 0 THEN
        SELECT '⚠️ 以下质检记录存在多条匹配的工序执行记录，无法自动回填：' AS warning;
        SELECT qi.inspection_id, qi.work_order_id, qi.process_id, qi.status,
               qi.inspection_no
        FROM qms_inspection qi
        INNER JOIN (
            SELECT work_order_id, process_id
            FROM pro_work_process
            GROUP BY work_order_id, process_id
            HAVING COUNT(*) > 1
        ) pp_multi ON qi.work_order_id = pp_multi.work_order_id
                   AND qi.process_id = pp_multi.process_id
        WHERE qi.process_record_id IS NULL;

        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = '存在多条匹配的质检记录（同一路线重复使用相同基础工序），无法自动回填。请人工确定每条质检记录对应的具体 process_record_id 后再执行本 migration。';
    END IF;

    -- 4.3 无匹配：work_order_id + process_id 在 pro_work_process 中不存在
    SELECT COUNT(*) INTO @no_match
    FROM qms_inspection qi
    WHERE qi.process_record_id IS NULL
      AND NOT EXISTS (
          SELECT 1 FROM pro_work_process pp
          WHERE pp.work_order_id = qi.work_order_id
            AND pp.process_id = qi.process_id
      );

    SELECT CONCAT('无匹配记录数（可能是历史脏数据或已删除工序）: ', IFNULL(@no_match, 0)) AS result;

    -- 4.4 执行唯一匹配回填
    IF @unique_match > 0 THEN
        UPDATE qms_inspection qi
        INNER JOIN (
            SELECT pp.work_order_id, pp.process_id, pp.process_record_id
            FROM pro_work_process pp
            INNER JOIN (
                SELECT work_order_id, process_id
                FROM pro_work_process
                GROUP BY work_order_id, process_id
                HAVING COUNT(*) = 1
            ) pp_unique ON pp.work_order_id = pp_unique.work_order_id
                        AND pp.process_id = pp_unique.process_id
        ) match ON qi.work_order_id = match.work_order_id
                AND qi.process_id = match.process_id
        SET qi.process_record_id = match.process_record_id
        WHERE qi.process_record_id IS NULL;

        SELECT CONCAT('✅ 已回填 ', @unique_match, ' 条记录') AS result;
    END IF;

    -- Step 5: 验证
    SELECT COUNT(*) AS remaining_null, 'process_record_id 仍为空的记录数' AS note
    FROM qms_inspection
    WHERE process_record_id IS NULL;

END$$

DELIMITER ;

CALL v371_add_process_record_id();
DROP PROCEDURE IF EXISTS v371_add_process_record_id;
