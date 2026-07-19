-- ============================================================================
-- migration_v3.6_unique_constraint_safe.sql
-- 安全创建 pro_work_process 唯一约束 (work_order_id, step_seq)
--
-- 与 V3.4 的区别：
--   - V3.4 静默 DELETE 重复数据 → 已注释禁用
--   - 本 migration 预检重复，存在时 SIGNAL 中止 → 要求人工修复
--   - 可重复执行
-- ============================================================================

DELIMITER $$

DROP PROCEDURE IF EXISTS safe_add_uk_wp_wo_step$$

CREATE PROCEDURE safe_add_uk_wp_wo_step()
BEGIN
    DECLARE dup_count INT DEFAULT 0;
    DECLARE idx_count INT DEFAULT 0;
    DECLARE col_exists INT DEFAULT 0;

    -- Step 1: 检查表是否存在
    SELECT COUNT(*) INTO @tbl_exists
    FROM information_schema.TABLES
    WHERE table_schema = DATABASE()
      AND table_name = 'pro_work_process';

    IF @tbl_exists = 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'pro_work_process 表不存在，请先执行 init.sql';
    END IF;

    -- Step 2: 检查 step_seq 列是否存在
    SELECT COUNT(*) INTO col_exists
    FROM information_schema.COLUMNS
    WHERE table_schema = DATABASE()
      AND table_name = 'pro_work_process'
      AND column_name = 'step_seq';

    IF col_exists = 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'pro_work_process.step_seq 列不存在，请先执行 V3.4 migration 添加该列';
    END IF;

    -- Step 3: 检查唯一索引是否已存在（可重复执行）
    SELECT COUNT(*) INTO idx_count
    FROM information_schema.STATISTICS
    WHERE table_schema = DATABASE()
      AND table_name = 'pro_work_process'
      AND index_name = 'uk_wp_wo_step';

    IF idx_count > 0 THEN
        SELECT 'uk_wp_wo_step 唯一索引已存在，跳过创建' AS result;
        LEAVE safe_add_uk_wp_wo_step;
    END IF;

    -- Step 4: 预检重复数据
    SELECT COUNT(*) INTO dup_count
    FROM (
        SELECT work_order_id, step_seq, COUNT(*) AS cnt
        FROM pro_work_process
        WHERE step_seq > 0
        GROUP BY work_order_id, step_seq
        HAVING cnt > 1
    ) AS duplicates;

    IF dup_count > 0 THEN
        -- 输出重复清单
        SELECT '⚠️ 以下 (work_order_id, step_seq) 组合存在重复，请人工处理后重新执行本 migration：' AS error_message;

        SELECT work_order_id, step_seq, COUNT(*) AS duplicate_count,
               GROUP_CONCAT(process_record_id ORDER BY process_record_id SEPARATOR ', ') AS record_ids
        FROM pro_work_process
        WHERE step_seq > 0
        GROUP BY work_order_id, step_seq
        HAVING COUNT(*) > 1;

        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'pro_work_process 存在重复的 (work_order_id, step_seq)，已在上方输出清单。请人工确定保留规则后修复，再重新执行本 migration。';
    END IF;

    -- Step 5: 无不重复数据，安全创建唯一索引
    CREATE UNIQUE INDEX `uk_wp_wo_step` ON `pro_work_process` (`work_order_id`, `step_seq`);

    SELECT '✅ uk_wp_wo_step 唯一索引创建成功' AS result;
END$$

DELIMITER ;

CALL safe_add_uk_wp_wo_step();
DROP PROCEDURE IF EXISTS safe_add_uk_wp_wo_step;
