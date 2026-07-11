-- ============================================================================
-- Bike Assembly MES — 开发假数据清理脚本
-- File: sql/dev-clean-demo-data.sql
-- Purpose: 只删除 demo_ 前缀的假数据，不删除 admin 和真实数据
-- ============================================================================
-- 使用方法:
--   mysql -u root -p bike_assembly_mes < sql/dev-clean-demo-data.sql
-- 或:
--   source sql/dev-clean-demo-data.sql;
-- ============================================================================
-- 注意:
--   1. 按 FK 依赖逆序删除，避免外键约束报错
--   2. 只删除 WHERE 条件匹配 demo_ 前缀的数据
--   3. 不删除 sys_user (admin)
--   4. 不删除 sys_role (admin, user)
--   5. 不删除 sys_menu
--   6. 不删除 config_id=1 (system.name)
--   7. 脚本可重复执行
-- ============================================================================

START TRANSACTION;

-- ============================================================================
-- Level 4: 最深 FK 依赖 — 先删除被其他表引用的数据
-- ============================================================================

-- qms_defect: FK → qms_inspection, pro_work_order, base_process
DELETE FROM `qms_defect`
WHERE `work_order_id` IN (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` LIKE 'demo_%');

-- ============================================================================
-- Level 3: 依赖工单 / 工序 / 设备 / 库位
-- ============================================================================

-- qms_inspection: FK → pro_work_order, base_process
DELETE FROM `qms_inspection`
WHERE `inspection_no` LIKE 'demo_%';

-- pro_work_process: FK → pro_work_order, base_process, base_equipment
DELETE FROM `pro_work_process`
WHERE `work_order_id` IN (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` LIKE 'demo_%');

-- andon_alert: FK → pro_work_order, base_work_unit, base_equipment
DELETE FROM `andon_alert`
WHERE `alert_no` LIKE 'demo_%';

-- eqm_maintenance: FK → base_equipment
DELETE FROM `eqm_maintenance`
WHERE `remark` LIKE 'demo_%';

-- eqm_repair_order: FK → base_equipment
DELETE FROM `eqm_repair_order`
WHERE `fault_desc` LIKE 'demo_%';

-- wms_inventory: FK → base_item, wms_location
DELETE FROM `wms_inventory`
WHERE `batch_no` LIKE 'demo_%';

-- ============================================================================
-- Level 2: 依赖基础数据表
-- ============================================================================

-- pro_work_order: FK → base_item, base_work_unit, base_route
DELETE FROM `pro_work_order`
WHERE `work_order_no` LIKE 'demo_%';

-- ============================================================================
-- Level 1: 依赖 base_item / base_work_unit / base_process / wms_location
-- ============================================================================

-- base_bom: FK → base_item
DELETE FROM `base_bom`
WHERE `bom_code` LIKE 'demo_%';

-- base_route: FK → base_item
DELETE FROM `base_route`
WHERE `route_code` LIKE 'demo_%';

-- base_equipment: FK → base_work_unit
DELETE FROM `base_equipment`
WHERE `equipment_code` LIKE 'demo_%';

-- qms_inspection_item: FK → base_process
DELETE FROM `qms_inspection_item`
WHERE `item_name` LIKE 'demo_%';

-- ============================================================================
-- Level 0: 无 FK 依赖的基础表
-- ============================================================================

DELETE FROM `base_process`
WHERE `process_code` LIKE 'demo_%';

DELETE FROM `base_work_unit`
WHERE `unit_code` LIKE 'demo_%';

DELETE FROM `base_item`
WHERE `item_code` LIKE 'demo_%';

DELETE FROM `wms_location`
WHERE `location_code` LIKE 'demo_%';

-- ============================================================================
-- 无 FK 依赖的独立表
-- ============================================================================

DELETE FROM `wms_stock_doc`
WHERE `doc_no` LIKE 'demo_%';

DELETE FROM `sys_config`
WHERE `config_key` LIKE 'demo_%';

DELETE FROM `erp_sync_log`
WHERE `biz_id` LIKE 'demo_%';

DELETE FROM `sys_oper_log`
WHERE `module` LIKE 'demo_%';

DELETE FROM `saf_training`
WHERE `training_title` LIKE 'demo_%';

DELETE FROM `saf_safety_event`
WHERE `title` LIKE 'demo_%';

COMMIT;

-- ============================================================================
-- 验证：以下查询应全部返回 0
-- ============================================================================
-- SELECT 'base_item',          COUNT(*) FROM base_item          WHERE item_code        LIKE 'demo_%';
-- SELECT 'base_work_unit',     COUNT(*) FROM base_work_unit     WHERE unit_code        LIKE 'demo_%';
-- SELECT 'base_process',       COUNT(*) FROM base_process       WHERE process_code     LIKE 'demo_%';
-- SELECT 'base_bom',           COUNT(*) FROM base_bom           WHERE bom_code         LIKE 'demo_%';
-- SELECT 'base_route',         COUNT(*) FROM base_route         WHERE route_code       LIKE 'demo_%';
-- SELECT 'base_equipment',     COUNT(*) FROM base_equipment     WHERE equipment_code   LIKE 'demo_%';
-- SELECT 'pro_work_order',     COUNT(*) FROM pro_work_order     WHERE work_order_no    LIKE 'demo_%';
-- SELECT 'pro_work_process',   COUNT(*) FROM pro_work_process   WHERE operator         LIKE 'demo_%';
-- SELECT 'wms_location',       COUNT(*) FROM wms_location       WHERE location_code    LIKE 'demo_%';
-- SELECT 'wms_inventory',      COUNT(*) FROM wms_inventory      WHERE batch_no         LIKE 'demo_%';
-- SELECT 'wms_stock_doc',      COUNT(*) FROM wms_stock_doc      WHERE doc_no           LIKE 'demo_%';
-- SELECT 'qms_inspection_item',COUNT(*) FROM qms_inspection_item WHERE item_name        LIKE 'demo_%';
-- SELECT 'qms_inspection',     COUNT(*) FROM qms_inspection     WHERE inspection_no    LIKE 'demo_%';
-- SELECT 'qms_defect',         COUNT(*) FROM qms_defect         WHERE defect_type      LIKE 'demo_%';
-- SELECT 'andon_alert',        COUNT(*) FROM andon_alert        WHERE alert_no         LIKE 'demo_%';
-- SELECT 'saf_training',       COUNT(*) FROM saf_training       WHERE training_title   LIKE 'demo_%';
-- SELECT 'saf_safety_event',   COUNT(*) FROM saf_safety_event   WHERE title            LIKE 'demo_%';
-- SELECT 'sys_config',         COUNT(*) FROM sys_config         WHERE config_key       LIKE 'demo_%';
-- SELECT 'erp_sync_log',       COUNT(*) FROM erp_sync_log       WHERE biz_id           LIKE 'demo_%';
-- SELECT 'sys_oper_log',       COUNT(*) FROM sys_oper_log       WHERE module           LIKE 'demo_%';
-- SELECT 'eqm_maintenance',    COUNT(*) FROM eqm_maintenance    WHERE remark           LIKE 'demo_%';
-- SELECT 'eqm_repair_order',   COUNT(*) FROM eqm_repair_order   WHERE fault_desc       LIKE 'demo_%';

-- ============================================================================
-- END
-- ============================================================================
