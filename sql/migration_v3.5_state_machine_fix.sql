-- ============================================================
-- Migration v3.5: 状态机关键约束
-- 用途：工序记录唯一索引 + 质检单活动任务唯一约束
-- 日期：2026-07-17
-- 可重复执行：使用存储过程判断结构是否存在
-- ============================================================

-- ============================================================
-- 1. 工单工序唯一索引：同一工单下，工序顺序号不可重复
-- 配合乐观锁使用，防止并发下达时生成重复工序记录
-- ============================================================
-- 执行前检查重复数据：
--   SELECT work_order_id, step_seq, COUNT(*) AS cnt
--   FROM pro_work_process
--   GROUP BY work_order_id, step_seq
--   HAVING COUNT(*) > 1;
-- 处理方式：保留最早创建的记录，删除重复的：
--   DELETE t1 FROM pro_work_process t1
--   INNER JOIN pro_work_process t2
--   WHERE t1.work_order_id = t2.work_order_id
--     AND t1.step_seq = t2.step_seq
--     AND t1.process_record_id > t2.process_record_id;

DELIMITER //
DROP PROCEDURE IF EXISTS add_uk_wp_wo_step //
CREATE PROCEDURE add_uk_wp_wo_step()
BEGIN
    DECLARE idx_exists INT DEFAULT 0;
    SELECT COUNT(*) INTO idx_exists
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'pro_work_process'
      AND index_name = 'uk_wp_wo_step';
    IF idx_exists = 0 THEN
        ALTER TABLE pro_work_process ADD UNIQUE INDEX uk_wp_wo_step (work_order_id, step_seq);
    END IF;
END //
DELIMITER ;
CALL add_uk_wp_wo_step();
DROP PROCEDURE IF EXISTS add_uk_wp_wo_step;

-- ============================================================
-- 2. 质检单活动任务唯一约束（替换错误的 uk_qc_wo_process）
--
-- 设计目标：
--   同一 (work_order_id, process_id) 最多存在一张 status=0 或 status=1 的活动质检单
--   允许存在多张 status=2 的历史已确认记录
--
-- 实现方式：MySQL 生成列 + 唯一索引允许多 NULL 特性
--   active_task_key 在 status='0' 或 '1' 时为 "workOrderId:processId"
--   在 status='2' 时为 NULL（不参与唯一约束）
-- ============================================================

-- 2a. 删除错误的旧索引（如果存在）
DELIMITER //
DROP PROCEDURE IF EXISTS drop_uk_qc_wo_process //
CREATE PROCEDURE drop_uk_qc_wo_process()
BEGIN
    DECLARE idx_exists INT DEFAULT 0;
    SELECT COUNT(*) INTO idx_exists
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'qms_inspection'
      AND index_name = 'uk_qc_wo_process';
    IF idx_exists > 0 THEN
        ALTER TABLE qms_inspection DROP INDEX uk_qc_wo_process;
    END IF;
END //
DELIMITER ;
CALL drop_uk_qc_wo_process();
DROP PROCEDURE IF EXISTS drop_uk_qc_wo_process;

-- 2b. 新增生成列 active_task_key（如果不存在）
DELIMITER //
DROP PROCEDURE IF EXISTS add_active_task_key //
CREATE PROCEDURE add_active_task_key()
BEGIN
    DECLARE col_exists INT DEFAULT 0;
    SELECT COUNT(*) INTO col_exists
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'qms_inspection'
      AND column_name = 'active_task_key';
    IF col_exists = 0 THEN
        ALTER TABLE qms_inspection
        ADD COLUMN active_task_key VARCHAR(128)
        GENERATED ALWAYS AS (
            CASE
                WHEN status IN ('0', '1')
                THEN CONCAT(work_order_id, ':', process_id)
                ELSE NULL
            END
        ) STORED;
    END IF;
END //
DELIMITER ;
CALL add_active_task_key();
DROP PROCEDURE IF EXISTS add_active_task_key;

-- 2c. 在 active_task_key 上建唯一索引
-- MySQL 唯一索引允许多个 NULL：status='2' 的历史记录全部是 NULL，不冲突
DELIMITER //
DROP PROCEDURE IF EXISTS add_uk_qc_active_task //
CREATE PROCEDURE add_uk_qc_active_task()
BEGIN
    DECLARE idx_exists INT DEFAULT 0;
    SELECT COUNT(*) INTO idx_exists
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'qms_inspection'
      AND index_name = 'uk_qc_active_task';
    IF idx_exists = 0 THEN
        -- 执行前检查是否存在违反唯一约束的活动重复数据
        -- 如果有重复，需要人工处理后再执行
        ALTER TABLE qms_inspection ADD UNIQUE INDEX uk_qc_active_task (active_task_key);
    END IF;
END //
DELIMITER ;
CALL add_uk_qc_active_task();
DROP PROCEDURE IF EXISTS add_uk_qc_active_task;
