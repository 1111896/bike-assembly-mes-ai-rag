-- ============================================================================
-- Bike Assembly MES — 数据库验证脚本
-- File: sql/verify_database.sql
-- Version: 1.0
-- Date: 2026-07-18
-- ============================================================================
-- 用途: 验证数据库结构和演示数据的完整性和正确性
-- 执行: mysql -u root -p bike_assembly_mes < sql/verify_database.sql
-- ============================================================================

SELECT '========================================' AS '';
SELECT '   Bike Assembly MES 数据库验证报告' AS '';
SELECT '========================================' AS '';
SELECT CONCAT('验证时间: ', NOW()) AS '';
SELECT '' AS '';

-- ==================================================================
-- Part 1: 结构检查
-- ==================================================================
SELECT '>>> Part 1: 结构检查' AS '';

-- 1.1 表数量
SELECT '1.1 数据库表数量（预期: 31）' AS '';
SELECT COUNT(*) AS table_count FROM information_schema.TABLES
WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE';

-- 1.2 关键字段存在性
SELECT '1.2 关键字段检查' AS '';

SELECT 'base_equipment.running_status' AS field_check,
  COUNT(*) AS exists_flag
FROM information_schema.COLUMNS
WHERE table_schema = DATABASE() AND table_name = 'base_equipment' AND column_name = 'running_status';

SELECT 'qms_inspection.process_record_id' AS field_check,
  COUNT(*) AS exists_flag
FROM information_schema.COLUMNS
WHERE table_schema = DATABASE() AND table_name = 'qms_inspection' AND column_name = 'process_record_id';

SELECT 'qms_inspection.active_task_key (生成列)' AS field_check,
  COUNT(*) AS exists_flag
FROM information_schema.COLUMNS
WHERE table_schema = DATABASE() AND table_name = 'qms_inspection' AND column_name = 'active_task_key'
  AND generation_expression IS NOT NULL;

SELECT 'pro_work_order.version' AS field_check,
  COUNT(*) AS exists_flag
FROM information_schema.COLUMNS
WHERE table_schema = DATABASE() AND table_name = 'pro_work_order' AND column_name = 'version';

SELECT 'pro_work_process.version' AS field_check,
  COUNT(*) AS exists_flag
FROM information_schema.COLUMNS
WHERE table_schema = DATABASE() AND table_name = 'pro_work_process' AND column_name = 'version';

SELECT 'pro_work_process.step_seq' AS field_check,
  COUNT(*) AS exists_flag
FROM information_schema.COLUMNS
WHERE table_schema = DATABASE() AND table_name = 'pro_work_process' AND column_name = 'step_seq';

SELECT 'pro_work_process.rework_count' AS field_check,
  COUNT(*) AS exists_flag
FROM information_schema.COLUMNS
WHERE table_schema = DATABASE() AND table_name = 'pro_work_process' AND column_name = 'rework_count';

SELECT 'qms_inspection.version' AS field_check,
  COUNT(*) AS exists_flag
FROM information_schema.COLUMNS
WHERE table_schema = DATABASE() AND table_name = 'qms_inspection' AND column_name = 'version';

SELECT 'qms_inspection.inspection_round' AS field_check,
  COUNT(*) AS exists_flag
FROM information_schema.COLUMNS
WHERE table_schema = DATABASE() AND table_name = 'qms_inspection' AND column_name = 'inspection_round';

SELECT 'qms_inspection.parent_inspection_id' AS field_check,
  COUNT(*) AS exists_flag
FROM information_schema.COLUMNS
WHERE table_schema = DATABASE() AND table_name = 'qms_inspection' AND column_name = 'parent_inspection_id';

SELECT 'qms_inspection.confirmed_by' AS field_check,
  COUNT(*) AS exists_flag
FROM information_schema.COLUMNS
WHERE table_schema = DATABASE() AND table_name = 'qms_inspection' AND column_name = 'confirmed_by';

SELECT 'qms_inspection.confirmed_user_id' AS field_check,
  COUNT(*) AS exists_flag
FROM information_schema.COLUMNS
WHERE table_schema = DATABASE() AND table_name = 'qms_inspection' AND column_name = 'confirmed_user_id';

SELECT 'qms_inspection.confirm_time' AS field_check,
  COUNT(*) AS exists_flag
FROM information_schema.COLUMNS
WHERE table_schema = DATABASE() AND table_name = 'qms_inspection' AND column_name = 'confirm_time';

SELECT 'qms_inspection.create_time' AS field_check,
  COUNT(*) AS exists_flag
FROM information_schema.COLUMNS
WHERE table_schema = DATABASE() AND table_name = 'qms_inspection' AND column_name = 'create_time';

-- 1.3 关键索引存在性
SELECT '1.3 关键索引检查' AS '';

SELECT 'uk_wp_wo_step (pro_work_process)' AS index_check,
  COUNT(*) AS exists_flag
FROM information_schema.STATISTICS
WHERE table_schema = DATABASE() AND table_name = 'pro_work_process' AND index_name = 'uk_wp_wo_step';

SELECT 'uk_qms_active_by_record (qms_inspection)' AS index_check,
  COUNT(*) AS exists_flag
FROM information_schema.STATISTICS
WHERE table_schema = DATABASE() AND table_name = 'qms_inspection' AND index_name = 'uk_qms_active_by_record';

SELECT 'uk_role_menu (sys_role_menu)' AS index_check,
  COUNT(*) AS exists_flag
FROM information_schema.STATISTICS
WHERE table_schema = DATABASE() AND table_name = 'sys_role_menu' AND index_name = 'uk_role_menu';

SELECT 'uk_token_jti (user_refresh_token)' AS index_check,
  COUNT(*) AS exists_flag
FROM information_schema.STATISTICS
WHERE table_schema = DATABASE() AND table_name = 'user_refresh_token' AND index_name = 'uk_token_jti';

-- 1.4 字段默认值检查
SELECT '1.4 字段默认值检查' AS '';
SELECT 'base_equipment.running_status DEFAULT' AS default_check,
  COLUMN_DEFAULT
FROM information_schema.COLUMNS
WHERE table_schema = DATABASE() AND table_name = 'base_equipment' AND column_name = 'running_status';

SELECT 'base_equipment.running_status NULLABLE' AS nullable_check,
  IS_NULLABLE
FROM information_schema.COLUMNS
WHERE table_schema = DATABASE() AND table_name = 'base_equipment' AND column_name = 'running_status';

-- ==================================================================
-- Part 2: 数据完整性检查
-- ==================================================================
SELECT '' AS '';
SELECT '>>> Part 2: 数据完整性检查' AS '';

-- 2.1 孤立外键检查
SELECT '2.1 孤立外键检查' AS '';

SELECT 'pro_work_process → 不存在的work_order_id' AS orphan_check,
  COUNT(*) AS orphan_count
FROM pro_work_process pwp
LEFT JOIN pro_work_order pwo ON pwp.work_order_id = pwo.work_order_id
WHERE pwo.work_order_id IS NULL;

SELECT 'pro_work_process → 不存在的process_id' AS orphan_check,
  COUNT(*) AS orphan_count
FROM pro_work_process pwp
LEFT JOIN base_process bp ON pwp.process_id = bp.process_id
WHERE bp.process_id IS NULL;

SELECT 'qms_inspection → 不存在的work_order_id' AS orphan_check,
  COUNT(*) AS orphan_count
FROM qms_inspection qi
LEFT JOIN pro_work_order pwo ON qi.work_order_id = pwo.work_order_id
WHERE pwo.work_order_id IS NULL AND qi.work_order_id IS NOT NULL;

SELECT 'eqm_repair_order → 不存在的equipment_id' AS orphan_check,
  COUNT(*) AS orphan_count
FROM eqm_repair_order ero
LEFT JOIN base_equipment be ON ero.equipment_id = be.equipment_id
WHERE be.equipment_id IS NULL;

SELECT 'wms_inventory → 不存在的item_id' AS orphan_check,
  COUNT(*) AS orphan_count
FROM wms_inventory wi
LEFT JOIN base_item bi ON wi.item_id = bi.item_id
WHERE bi.item_id IS NULL;

SELECT 'wms_inventory → 不存在的location_id' AS orphan_check,
  COUNT(*) AS orphan_count
FROM wms_inventory wi
LEFT JOIN wms_location wl ON wi.location_id = wl.location_id
WHERE wl.location_id IS NULL;

SELECT 'sys_user → 不存在的role_id' AS orphan_check,
  COUNT(*) AS orphan_count
FROM sys_user su
LEFT JOIN sys_role sr ON su.role_id = sr.role_id
WHERE sr.role_id IS NULL AND su.role_id IS NOT NULL;

-- 2.2 重复唯一键检查
SELECT '2.2 重复键检查' AS '';

SELECT 'pro_work_process 重复(work_order_id, step_seq)' AS dup_check,
  COUNT(*) AS dup_count
FROM (
  SELECT work_order_id, step_seq, COUNT(*) AS cnt
  FROM pro_work_process
  WHERE step_seq > 0
  GROUP BY work_order_id, step_seq
  HAVING cnt > 1
) AS duplicates;

SELECT 'pro_work_order 重复work_order_no' AS dup_check,
  COUNT(*) AS dup_count
FROM (
  SELECT work_order_no, COUNT(*) AS cnt
  FROM pro_work_order
  GROUP BY work_order_no
  HAVING cnt > 1
) AS duplicates;

SELECT 'qms_inspection 重复inspection_no' AS dup_check,
  COUNT(*) AS dup_count
FROM (
  SELECT inspection_no, COUNT(*) AS cnt
  FROM qms_inspection
  GROUP BY inspection_no
  HAVING cnt > 1
) AS duplicates;

-- 2.3 活动质检任务唯一性
SELECT '2.3 活动质检任务唯一性检查' AS '';

SELECT 'status=0/1时同一process_record_id多条记录' AS dup_check,
  COUNT(*) AS dup_count
FROM (
  SELECT process_record_id, COUNT(*) AS cnt
  FROM qms_inspection
  WHERE status IN ('0', '1') AND process_record_id IS NOT NULL
  GROUP BY process_record_id
  HAVING cnt > 1
) AS duplicates;

SELECT '活动质检process_record_id为空的记录' AS null_check,
  COUNT(*) AS null_count
FROM qms_inspection
WHERE status IN ('0', '1') AND process_record_id IS NULL;

-- 2.4 状态值合法性
SELECT '2.4 状态值合法性检查' AS '';

SELECT 'pro_work_order 非法status' AS status_check,
  COUNT(*) AS illegal_count
FROM pro_work_order
WHERE status NOT IN ('0','1','2','3','4','5','6');

SELECT 'pro_work_process 非法status' AS status_check,
  COUNT(*) AS illegal_count
FROM pro_work_process
WHERE status NOT IN ('0','1','2','3','4','5','6','7');

SELECT 'qms_inspection 非法status' AS status_check,
  COUNT(*) AS illegal_count
FROM qms_inspection
WHERE status NOT IN ('0','1','2');

SELECT 'base_equipment 非法running_status' AS status_check,
  COUNT(*) AS illegal_count
FROM base_equipment
WHERE running_status NOT IN ('0','1');

SELECT 'eqm_repair_order 非法status' AS status_check,
  COUNT(*) AS illegal_count
FROM eqm_repair_order
WHERE status NOT IN ('0','1','2');

SELECT 'sys_user 非法status' AS status_check,
  COUNT(*) AS illegal_count
FROM sys_user
WHERE status NOT IN ('0','1');

-- 2.5 业务逻辑一致性
SELECT '2.5 业务逻辑一致性检查' AS '';

-- 工单工序数应与路线步骤数一致
SELECT '工单1(route_id=1,7步)工序数检查' AS biz_check,
  (SELECT COUNT(*) FROM pro_work_process WHERE work_order_id = 1) AS actual,
  (SELECT JSON_LENGTH(steps_json) FROM base_route WHERE route_id = 1) AS expected;

SELECT '工单2(route_id=1,7步)工序数检查' AS biz_check,
  (SELECT COUNT(*) FROM pro_work_process WHERE work_order_id = 2) AS actual,
  (SELECT JSON_LENGTH(steps_json) FROM base_route WHERE route_id = 1) AS expected;

SELECT '工单3(route_id=2,5步)工序数检查' AS biz_check,
  (SELECT COUNT(*) FROM pro_work_process WHERE work_order_id = 3) AS actual,
  (SELECT JSON_LENGTH(steps_json) FROM base_route WHERE route_id = 2) AS expected;

-- ==================================================================
-- Part 3: 演示数据检查
-- ==================================================================
SELECT '' AS '';
SELECT '>>> Part 3: 演示数据检查' AS '';

-- 3.1 演示账号
SELECT '3.1 演示账号' AS '';
SELECT user_id, username, nickname, role_id, status FROM sys_user ORDER BY user_id;

-- 3.2 角色
SELECT '3.2 角色' AS '';
SELECT role_id, role_key, role_name, data_scope FROM sys_role ORDER BY role_id;

-- 3.3 各表演示数据行数
SELECT '3.3 各表演示数据行数' AS '';
SELECT 'base_item' AS table_name, COUNT(*) AS row_count FROM base_item
UNION ALL SELECT 'base_work_unit', COUNT(*) FROM base_work_unit
UNION ALL SELECT 'base_process', COUNT(*) FROM base_process
UNION ALL SELECT 'base_bom', COUNT(*) FROM base_bom
UNION ALL SELECT 'base_route', COUNT(*) FROM base_route
UNION ALL SELECT 'base_equipment', COUNT(*) FROM base_equipment
UNION ALL SELECT 'pro_work_order', COUNT(*) FROM pro_work_order
UNION ALL SELECT 'pro_work_process', COUNT(*) FROM pro_work_process
UNION ALL SELECT 'qms_inspection_item', COUNT(*) FROM qms_inspection_item
UNION ALL SELECT 'qms_inspection', COUNT(*) FROM qms_inspection
UNION ALL SELECT 'qms_defect', COUNT(*) FROM qms_defect
UNION ALL SELECT 'eqm_repair_order', COUNT(*) FROM eqm_repair_order
UNION ALL SELECT 'eqm_maintenance', COUNT(*) FROM eqm_maintenance
UNION ALL SELECT 'andon_alert', COUNT(*) FROM andon_alert
UNION ALL SELECT 'wms_location', COUNT(*) FROM wms_location
UNION ALL SELECT 'wms_inventory', COUNT(*) FROM wms_inventory
UNION ALL SELECT 'wms_stock_doc', COUNT(*) FROM wms_stock_doc
UNION ALL SELECT 'saf_safety_event', COUNT(*) FROM saf_safety_event
UNION ALL SELECT 'saf_training', COUNT(*) FROM saf_training
UNION ALL SELECT 'sys_config', COUNT(*) FROM sys_config
UNION ALL SELECT 'sys_menu', COUNT(*) FROM sys_menu
UNION ALL SELECT 'sys_role_menu', COUNT(*) FROM sys_role_menu;

-- 3.4 场景验证
SELECT '3.4 演示场景验证' AS '';

-- 场景A: 正常生产工单
SELECT '场景A: 已完工工单(WO-DEMO-202607-001)' AS scene_check,
  status, COUNT(*) AS cnt
FROM pro_work_order WHERE work_order_no = 'WO-DEMO-202607-001'
GROUP BY status;

-- 场景B: 返工复检
SELECT '场景B: 返工复检工单(WO-DEMO-202607-003)' AS scene_check,
  pwp.process_record_id, pwp.step_seq, pwp.rework_count, pwp.qc_result_note
FROM pro_work_process pwp
JOIN pro_work_order pwo ON pwp.work_order_id = pwo.work_order_id
WHERE pwo.work_order_no = 'WO-DEMO-202607-003' AND pwp.rework_count > 0;

-- 场景C: 维修闭环
SELECT '场景C: 维修单状态分布' AS scene_check,
  status, COUNT(*) AS cnt
FROM eqm_repair_order GROUP BY status;

-- ==================================================================
-- Part 4: 验证结果汇总
-- ==================================================================
SELECT '' AS '';
SELECT '========================================' AS '';
SELECT '   验证完成' AS '';
SELECT '========================================' AS '';
SELECT '如果以上所有检查项均未出现大于0的异常计数，' AS '';
SELECT '则数据库结构和演示数据验证通过。' AS '';
SELECT '' AS '';
SELECT '如有异常，请检查对应的表和数据。' AS '';
