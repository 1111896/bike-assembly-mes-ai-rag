-- ============================================================
-- Migration: RBAC user_id 存量数据回填审计
-- 兼容 MySQL 5.7+ / 8.0+
-- 可审计、不删除数据、不覆盖非空 user_id
-- 不执行 DROP 或 TRUNCATE
-- ============================================================

-- ==================== 审计前核对 ====================
SELECT '=== 审计前 ===' AS step;
SELECT 'pro_work_process' AS tbl, COUNT(*) AS total,
       COUNT(operator_user_id) AS filled,
       COUNT(*) - COUNT(operator_user_id) AS unfilled
FROM pro_work_process;

SELECT 'qms_inspection' AS tbl, COUNT(*) AS total,
       COUNT(inspector_user_id) AS filled,
       COUNT(*) - COUNT(inspector_user_id) AS unfilled
FROM qms_inspection;

SELECT 'andon_alert' AS tbl, COUNT(*) AS total,
       COUNT(reporter_user_id) AS filled,
       COUNT(*) - COUNT(reporter_user_id) AS unfilled
FROM andon_alert;

SELECT 'eqm_repair_order' AS tbl, COUNT(*) AS total,
       COUNT(reporter_user_id) AS filled,
       COUNT(*) - COUNT(reporter_user_id) AS unfilled
FROM eqm_repair_order;


-- ==================== 审计查询 ====================

-- 1a. pro_work_process：多用户同名（同一 operator 名匹配到多个 sys_user）
SELECT 'pwp:多用户同名' AS issue, pwp.process_record_id, pwp.operator, COUNT(*) AS match_cnt
FROM pro_work_process pwp
INNER JOIN sys_user su ON su.nickname = pwp.operator AND su.status = '0'
WHERE pwp.operator_user_id IS NULL AND pwp.operator IS NOT NULL AND pwp.operator != ''
GROUP BY pwp.process_record_id, pwp.operator
HAVING COUNT(*) > 1;

-- 1b. pro_work_process：未匹配（operator 名在 sys_user 中找不到）
SELECT 'pwp:未匹配' AS issue, pwp.process_record_id, pwp.operator
FROM pro_work_process pwp
WHERE pwp.operator_user_id IS NULL
  AND pwp.operator IS NOT NULL AND pwp.operator != ''
  AND NOT EXISTS (SELECT 1 FROM sys_user su WHERE su.nickname = pwp.operator AND su.status = '0');

-- 2a. qms_inspection：多用户同名
SELECT 'qi:多用户同名' AS issue, qi.inspection_id, qi.inspector, COUNT(*) AS match_cnt
FROM qms_inspection qi
INNER JOIN sys_user su ON su.nickname = qi.inspector AND su.status = '0'
WHERE qi.inspector_user_id IS NULL AND qi.inspector IS NOT NULL AND qi.inspector != ''
GROUP BY qi.inspection_id, qi.inspector
HAVING COUNT(*) > 1;

-- 2b. qms_inspection：未匹配
SELECT 'qi:未匹配' AS issue, qi.inspection_id, qi.inspector
FROM qms_inspection qi
WHERE qi.inspector_user_id IS NULL
  AND qi.inspector IS NOT NULL AND qi.inspector != ''
  AND NOT EXISTS (SELECT 1 FROM sys_user su WHERE su.nickname = qi.inspector AND su.status = '0');

-- 3a. eqm_repair_order：多用户同名
SELECT 'ero:多用户同名' AS issue, ero.repair_id, ero.report_user, COUNT(*) AS match_cnt
FROM eqm_repair_order ero
INNER JOIN sys_user su ON su.nickname = ero.report_user AND su.status = '0'
WHERE ero.reporter_user_id IS NULL AND ero.report_user IS NOT NULL AND ero.report_user != ''
GROUP BY ero.repair_id, ero.report_user
HAVING COUNT(*) > 1;

-- 3b. eqm_repair_order：未匹配
SELECT 'ero:未匹配' AS issue, ero.repair_id, ero.report_user
FROM eqm_repair_order ero
WHERE ero.reporter_user_id IS NULL
  AND ero.report_user IS NOT NULL AND ero.report_user != ''
  AND NOT EXISTS (SELECT 1 FROM sys_user su WHERE su.nickname = ero.report_user AND su.status = '0');

-- 4. andon_alert：上报人字段状态（andon_alert 没有独立的姓名字段，只有 reporter_user_id）
SELECT 'andon_alert 状态' AS info, COUNT(*) AS total,
       COUNT(reporter_user_id) AS has_reporter,
       COUNT(handler_user_id) AS has_handler
FROM andon_alert;

-- 5. 工单未指派统计
SELECT COUNT(*) AS work_orders_without_assignee
FROM pro_work_order
WHERE assignee_user_id IS NULL;


-- ==================== 可执行 UPDATE（仅唯一匹配） ====================
-- 策略：nickname 只匹配到 1 个 sys_user 时才更新
-- 使用 NOT EXISTS 避免引用正在更新的同一张表（MySQL 1093 错误）

-- 1. pro_work_process.operator → operator_user_id
-- 预览
SELECT '=== 即将更新的 pro_work_process ===' AS step;
SELECT pwp.process_record_id, pwp.operator, su.user_id, su.nickname, su.username
FROM pro_work_process pwp
JOIN sys_user su ON su.nickname = pwp.operator AND su.status = '0'
WHERE pwp.operator_user_id IS NULL
  AND pwp.operator IS NOT NULL AND pwp.operator != ''
  AND NOT EXISTS (
    SELECT 1 FROM sys_user su2
    WHERE su2.nickname = pwp.operator AND su2.status = '0'
      AND su2.user_id != su.user_id
  );

-- 执行
UPDATE pro_work_process pwp
JOIN sys_user su ON su.nickname = pwp.operator AND su.status = '0'
SET pwp.operator_user_id = su.user_id
WHERE pwp.operator_user_id IS NULL
  AND pwp.operator IS NOT NULL AND pwp.operator != ''
  AND NOT EXISTS (
    SELECT 1 FROM sys_user su2
    WHERE su2.nickname = pwp.operator AND su2.status = '0'
      AND su2.user_id != su.user_id
  );

SELECT CONCAT('pro_work_process 更新行数: ', ROW_COUNT()) AS result;

-- 2. qms_inspection.inspector → inspector_user_id
SELECT '=== 即将更新的 qms_inspection ===' AS step;
SELECT qi.inspection_id, qi.inspector, su.user_id, su.nickname, su.username
FROM qms_inspection qi
JOIN sys_user su ON su.nickname = qi.inspector AND su.status = '0'
WHERE qi.inspector_user_id IS NULL
  AND qi.inspector IS NOT NULL AND qi.inspector != ''
  AND NOT EXISTS (
    SELECT 1 FROM sys_user su2
    WHERE su2.nickname = qi.inspector AND su2.status = '0'
      AND su2.user_id != su.user_id
  );

UPDATE qms_inspection qi
JOIN sys_user su ON su.nickname = qi.inspector AND su.status = '0'
SET qi.inspector_user_id = su.user_id
WHERE qi.inspector_user_id IS NULL
  AND qi.inspector IS NOT NULL AND qi.inspector != ''
  AND NOT EXISTS (
    SELECT 1 FROM sys_user su2
    WHERE su2.nickname = qi.inspector AND su2.status = '0'
      AND su2.user_id != su.user_id
  );

SELECT CONCAT('qms_inspection 更新行数: ', ROW_COUNT()) AS result;

-- 3. eqm_repair_order.report_user → reporter_user_id
SELECT '=== 即将更新的 eqm_repair_order ===' AS step;
SELECT ero.repair_id, ero.report_user, su.user_id, su.nickname, su.username
FROM eqm_repair_order ero
JOIN sys_user su ON su.nickname = ero.report_user AND su.status = '0'
WHERE ero.reporter_user_id IS NULL
  AND ero.report_user IS NOT NULL AND ero.report_user != ''
  AND NOT EXISTS (
    SELECT 1 FROM sys_user su2
    WHERE su2.nickname = ero.report_user AND su2.status = '0'
      AND su2.user_id != su.user_id
  );

UPDATE eqm_repair_order ero
JOIN sys_user su ON su.nickname = ero.report_user AND su.status = '0'
SET ero.reporter_user_id = su.user_id
WHERE ero.reporter_user_id IS NULL
  AND ero.report_user IS NOT NULL AND ero.report_user != ''
  AND NOT EXISTS (
    SELECT 1 FROM sys_user su2
    WHERE su2.nickname = ero.report_user AND su2.status = '0'
      AND su2.user_id != su.user_id
  );

SELECT CONCAT('eqm_repair_order 更新行数: ', ROW_COUNT()) AS result;


-- ==================== 待人工确认记录 ====================

CREATE TABLE IF NOT EXISTS _rbac_backfill_pending (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    source_table VARCHAR(64) NOT NULL,
    source_id BIGINT NOT NULL,
    original_name VARCHAR(128),
    issue_type VARCHAR(32) NOT NULL COMMENT 'MULTI_MATCH | NO_MATCH | EMPTY',
    note VARCHAR(500),
    create_time DATETIME DEFAULT NOW()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 清理旧的本轮数据
DELETE FROM _rbac_backfill_pending
WHERE source_table IN ('pro_work_process','qms_inspection','eqm_repair_order');

-- 多用户同名（各表分开写避免复杂子查询）
INSERT INTO _rbac_backfill_pending (source_table, source_id, original_name, issue_type, note)
SELECT 'pro_work_process', pwp.process_record_id, pwp.operator, 'MULTI_MATCH', '同一姓名匹配到多个用户'
FROM pro_work_process pwp
WHERE pwp.operator_user_id IS NULL AND pwp.operator IS NOT NULL AND pwp.operator != ''
  AND (SELECT COUNT(*) FROM sys_user su WHERE su.nickname = pwp.operator AND su.status = '0') > 1;

INSERT INTO _rbac_backfill_pending (source_table, source_id, original_name, issue_type, note)
SELECT 'qms_inspection', qi.inspection_id, qi.inspector, 'MULTI_MATCH', '同一姓名匹配到多个用户'
FROM qms_inspection qi
WHERE qi.inspector_user_id IS NULL AND qi.inspector IS NOT NULL AND qi.inspector != ''
  AND (SELECT COUNT(*) FROM sys_user su WHERE su.nickname = qi.inspector AND su.status = '0') > 1;

INSERT INTO _rbac_backfill_pending (source_table, source_id, original_name, issue_type, note)
SELECT 'eqm_repair_order', ero.repair_id, ero.report_user, 'MULTI_MATCH', '同一姓名匹配到多个用户'
FROM eqm_repair_order ero
WHERE ero.reporter_user_id IS NULL AND ero.report_user IS NOT NULL AND ero.report_user != ''
  AND (SELECT COUNT(*) FROM sys_user su WHERE su.nickname = ero.report_user AND su.status = '0') > 1;

-- 未匹配
INSERT INTO _rbac_backfill_pending (source_table, source_id, original_name, issue_type, note)
SELECT 'pro_work_process', pwp.process_record_id, pwp.operator, 'NO_MATCH', '无匹配用户'
FROM pro_work_process pwp
WHERE pwp.operator_user_id IS NULL
  AND pwp.operator IS NOT NULL AND pwp.operator != ''
  AND NOT EXISTS (SELECT 1 FROM sys_user su WHERE su.nickname = pwp.operator AND su.status = '0');

INSERT INTO _rbac_backfill_pending (source_table, source_id, original_name, issue_type, note)
SELECT 'qms_inspection', qi.inspection_id, qi.inspector, 'NO_MATCH', '无匹配用户'
FROM qms_inspection qi
WHERE qi.inspector_user_id IS NULL
  AND qi.inspector IS NOT NULL AND qi.inspector != ''
  AND NOT EXISTS (SELECT 1 FROM sys_user su WHERE su.nickname = qi.inspector AND su.status = '0');

INSERT INTO _rbac_backfill_pending (source_table, source_id, original_name, issue_type, note)
SELECT 'eqm_repair_order', ero.repair_id, ero.report_user, 'NO_MATCH', '无匹配用户'
FROM eqm_repair_order ero
WHERE ero.reporter_user_id IS NULL
  AND ero.report_user IS NOT NULL AND ero.report_user != ''
  AND NOT EXISTS (SELECT 1 FROM sys_user su WHERE su.nickname = ero.report_user AND su.status = '0');

-- 原字段为空
INSERT INTO _rbac_backfill_pending (source_table, source_id, original_name, issue_type, note)
SELECT 'pro_work_process', pwp.process_record_id, NULL, 'EMPTY', 'operator 字段为空'
FROM pro_work_process pwp
WHERE pwp.operator_user_id IS NULL
  AND (pwp.operator IS NULL OR pwp.operator = '');


-- ==================== 审计后核对 ====================
SELECT '=== 审计后 ===' AS step;
SELECT 'pro_work_process' AS tbl, COUNT(*) AS total,
       COUNT(operator_user_id) AS filled,
       COUNT(*) - COUNT(operator_user_id) AS unfilled
FROM pro_work_process;

SELECT 'qms_inspection' AS tbl, COUNT(*) AS total,
       COUNT(inspector_user_id) AS filled,
       COUNT(*) - COUNT(inspector_user_id) AS unfilled
FROM qms_inspection;

SELECT 'andon_alert' AS tbl, COUNT(*) AS total,
       COUNT(reporter_user_id) AS filled,
       COUNT(*) - COUNT(reporter_user_id) AS unfilled
FROM andon_alert;

SELECT 'eqm_repair_order' AS tbl, COUNT(*) AS total,
       COUNT(reporter_user_id) AS filled,
       COUNT(*) - COUNT(reporter_user_id) AS unfilled
FROM eqm_repair_order;

-- 待处理汇总
SELECT '=== 待人工确认汇总 ===' AS step;
SELECT issue_type, COUNT(*) AS cnt FROM _rbac_backfill_pending GROUP BY issue_type;

SELECT '=== 待人工确认明细 ===' AS step;
SELECT * FROM _rbac_backfill_pending ORDER BY source_table, issue_type, source_id;

-- ==================== DONE ====================
