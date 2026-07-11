-- ============================================================================
-- Bike Assembly MES — 开发假数据脚本
-- File: sql/dev-seed-demo-data.sql
-- Purpose: 插入以 demo_ 为前缀的假数据，用于前端联调和展示
-- ============================================================================
-- 使用方法:
--   mysql -u root -p bike_assembly_mes < sql/dev-seed-demo-data.sql
-- 或:
--   source sql/dev-seed-demo-data.sql;
-- ============================================================================
-- 注意:
--   1. 所有假数据编码/编号均以 demo_ 开头
--   2. 脚本可重复执行，执行前会先删除旧的 demo_ 数据
--   3. 不删除/修改 admin 用户和已有真实数据
--   4. 按 FK 依赖顺序插入
-- ============================================================================

START TRANSACTION;

-- ============================================================================
-- 0. 清理旧 demo_ 数据（按 FK 依赖逆序删除，只删 demo_ 前缀）
-- ============================================================================

-- Level 4: 最深依赖
DELETE FROM `qms_defect`        WHERE `work_order_id` IN (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` LIKE 'demo_%');

-- Level 3: 依赖工单 / 工序 / 设备
DELETE FROM `qms_inspection`    WHERE `inspection_no` LIKE 'demo_%';
DELETE FROM `pro_work_process`  WHERE `work_order_id` IN (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` LIKE 'demo_%');
DELETE FROM `andon_alert`       WHERE `alert_no` LIKE 'demo_%';
DELETE FROM `eqm_maintenance`   WHERE `remark` LIKE 'demo_%';
DELETE FROM `eqm_repair_order`  WHERE `fault_desc` LIKE 'demo_%';
DELETE FROM `wms_inventory`     WHERE `batch_no` LIKE 'demo_%';

-- Level 2: 依赖基础资料
DELETE FROM `pro_work_order`    WHERE `work_order_no` LIKE 'demo_%';

-- Level 1: 依赖 base_item / base_work_unit / base_process
DELETE FROM `base_bom`          WHERE `bom_code` LIKE 'demo_%';
DELETE FROM `base_route`        WHERE `route_code` LIKE 'demo_%';
DELETE FROM `base_equipment`    WHERE `equipment_code` LIKE 'demo_%';
DELETE FROM `qms_inspection_item` WHERE `item_name` LIKE 'demo_%';

-- Level 0: 无 FK 依赖的基础表
DELETE FROM `base_process`      WHERE `process_code` LIKE 'demo_%';
DELETE FROM `base_work_unit`    WHERE `unit_code` LIKE 'demo_%';
DELETE FROM `base_item`         WHERE `item_code` LIKE 'demo_%';
DELETE FROM `wms_location`      WHERE `location_code` LIKE 'demo_%';

-- 无 FK 依赖的独立表
DELETE FROM `wms_stock_doc`     WHERE `doc_no` LIKE 'demo_%';
DELETE FROM `sys_config`        WHERE `config_key` LIKE 'demo_%';
DELETE FROM `erp_sync_log`      WHERE `biz_id` LIKE 'demo_%';
DELETE FROM `sys_oper_log`      WHERE `module` LIKE 'demo_%';
DELETE FROM `sys_menu`         WHERE `perms` LIKE 'demo_%';
DELETE FROM `sys_role`         WHERE `role_key` LIKE 'demo_%';
DELETE FROM `saf_training`      WHERE `training_title` LIKE 'demo_%';
DELETE FROM `saf_safety_event`  WHERE `title` LIKE 'demo_%';


-- ============================================================================
-- 1. 基础资料 — base_item（15 条）
-- ============================================================================
-- item_type: P=成品, S=半成品, M=零部件, R=原材料

INSERT INTO `base_item` (`item_code`, `item_name`, `item_type`, `spec_model`, `unit`, `status`, `create_time`)
VALUES
('demo_item_mtb_001',       'demo_山地车整车 X1',       'P', 'MTB-X1-29',   '辆',   '0', NOW()),
('demo_item_rb_001',        'demo_公路车整车 R1',       'P', 'RB-R1-700C',  '辆',   '0', NOW()),
('demo_item_frame_mtb_001', 'demo_山地车车架 A1',       'S', 'FR-MTB-A1',   '个',   '0', NOW()),
('demo_item_frame_rb_001',  'demo_公路车车架 B1',       'S', 'FR-RB-B1',    '个',   '0', NOW()),
('demo_item_fork_001',      'demo_前叉 气叉',           'M', 'FK-AIR-100',  '个',   '0', NOW()),
('demo_item_wheelset_001',  'demo_轮组 29寸',           'M', 'WS-29-AL',    '套',   '0', NOW()),
('demo_item_brake_001',     'demo_碟刹套装 液压',       'M', 'BR-HD-01',    '套',   '0', NOW()),
('demo_item_chain_001',     'demo_链条 11速',           'M', 'CH-11S',      '条',   '0', NOW()),
('demo_item_derailleur_001','demo_变速器 后拨 11速',    'M', 'RD-11S',      '个',   '0', NOW()),
('demo_item_handlebar_001', 'demo_车把 铝合金',         'M', 'HB-AL-720',   '个',   '0', NOW()),
('demo_item_saddle_001',    'demo_坐垫 运动型',         'M', 'SD-SPORT',    '个',   '0', NOW()),
('demo_item_pedal_001',     'demo_脚踏套装',            'M', 'PD-FLAT',     '套',   '0', NOW()),
('demo_item_tire_001',      'demo_外胎 29x2.25',        'R', 'TR-29-225',   '条',   '0', NOW()),
('demo_item_cable_001',     'demo_刹车线 不锈钢',       'R', 'CB-SS',       '根',   '0', NOW()),
('demo_item_grip_001',      'demo_把套 硅胶',           'M', 'GP-SI',       '对',   '0', NOW());

-- 捕获物料 ID
SET @item_mtb     = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_mtb_001');
SET @item_rb      = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_rb_001');
SET @item_frame_mtb = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_frame_mtb_001');
SET @item_frame_rb  = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_frame_rb_001');
SET @item_fork    = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_fork_001');
SET @item_wheelset = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_wheelset_001');
SET @item_brake   = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_brake_001');
SET @item_chain   = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_chain_001');
SET @item_derailleur = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_derailleur_001');
SET @item_handlebar = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_handlebar_001');
SET @item_saddle  = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_saddle_001');
SET @item_pedal   = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_pedal_001');
SET @item_tire    = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_tire_001');
SET @item_cable   = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_cable_001');
SET @item_grip    = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_grip_001');


-- ============================================================================
-- 2. 基础资料 — base_work_unit（5 条）
-- ============================================================================
-- unit_type: D=部门, W=车间, L=产线, S=工位

INSERT INTO `base_work_unit` (`parent_id`, `unit_code`, `unit_name`, `unit_type`, `leader`, `status`, `create_time`)
VALUES
(0, 'demo_unit_assy_001',   'demo_车架装配线',   'L', 'demo_李工', '0', NOW()),
(0, 'demo_unit_wheel_001',  'demo_轮组装配线',   'L', 'demo_王工', '0', NOW()),
(0, 'demo_unit_final_001',  'demo_总装线',       'L', 'demo_张工', '0', NOW()),
(0, 'demo_unit_qc_001',     'demo_质检工位',     'S', 'demo_陈工', '0', NOW()),
(0, 'demo_unit_pack_001',   'demo_包装工位',     'S', 'demo_刘工', '0', NOW());

SET @unit_assy   = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'demo_unit_assy_001');
SET @unit_wheel  = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'demo_unit_wheel_001');
SET @unit_final  = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'demo_unit_final_001');
SET @unit_qc     = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'demo_unit_qc_001');
SET @unit_pack   = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'demo_unit_pack_001');


-- ============================================================================
-- 3. 基础资料 — base_process（8 条）
-- ============================================================================

INSERT INTO `base_process` (`process_code`, `process_name`, `standard_minutes`, `status`, `create_time`)
VALUES
('demo_proc_frame_prep',    'demo_车架预装',       30, '0', NOW()),
('demo_proc_fork_install',  'demo_前叉安装',       15, '0', NOW()),
('demo_proc_wheel_install', 'demo_轮组安装',       20, '0', NOW()),
('demo_proc_brake_install', 'demo_刹车安装',       25, '0', NOW()),
('demo_proc_transmission',  'demo_传动系统安装',   30, '0', NOW()),
('demo_proc_elec_check',    'demo_电气检查',       10, '0', NOW()),
('demo_proc_final_qc',      'demo_整车质检',       20, '0', NOW()),
('demo_proc_pack',          'demo_包装入库',       15, '0', NOW());

SET @proc_frame_prep    = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'demo_proc_frame_prep');
SET @proc_fork_install  = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'demo_proc_fork_install');
SET @proc_wheel_install = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'demo_proc_wheel_install');
SET @proc_brake_install = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'demo_proc_brake_install');
SET @proc_transmission  = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'demo_proc_transmission');
SET @proc_elec_check    = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'demo_proc_elec_check');
SET @proc_final_qc      = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'demo_proc_final_qc');
SET @proc_pack          = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'demo_proc_pack');


-- ============================================================================
-- 4. 仓储 — wms_location（6 条）
-- ============================================================================
-- location_type: W=仓库, A=库区, L=库位

INSERT INTO `wms_location` (`parent_id`, `location_code`, `location_name`, `location_type`, `status`, `create_time`)
VALUES
(0, 'demo_loc_wh_001',  'demo_原材料仓',   'W', '0', NOW()),
(0, 'demo_loc_wh_002',  'demo_半成品仓',   'W', '0', NOW()),
(0, 'demo_loc_wh_003',  'demo_成品仓',     'W', '0', NOW()),
(0, 'demo_loc_area_a01','demo_A区-车架配件','A', '0', NOW()),
(0, 'demo_loc_area_b01','demo_B区-传动配件','A', '0', NOW()),
(0, 'demo_loc_area_c01','demo_C区-总装辅料','A', '0', NOW());

SET @loc_raw     = (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'demo_loc_wh_001');
SET @loc_semi    = (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'demo_loc_wh_002');
SET @loc_fin     = (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'demo_loc_wh_003');
SET @loc_area_a  = (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'demo_loc_area_a01');
SET @loc_area_b  = (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'demo_loc_area_b01');
SET @loc_area_c  = (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'demo_loc_area_c01');


-- ============================================================================
-- 5. 基础资料 — base_bom（3 条）
-- ============================================================================

INSERT INTO `base_bom` (`item_id`, `bom_code`, `version`, `details_json`, `status`, `create_time`)
VALUES
(
  @item_mtb,
  'demo_bom_mtb_001',
  'V1.0',
  JSON_ARRAY(
    JSON_OBJECT('item_code', 'demo_item_frame_mtb_001',  'item_name', 'demo_山地车车架 A1',      'qty', 1, 'unit', '个'),
    JSON_OBJECT('item_code', 'demo_item_fork_001',       'item_name', 'demo_前叉 气叉',          'qty', 1, 'unit', '个'),
    JSON_OBJECT('item_code', 'demo_item_wheelset_001',   'item_name', 'demo_轮组 29寸',          'qty', 1, 'unit', '套'),
    JSON_OBJECT('item_code', 'demo_item_brake_001',      'item_name', 'demo_碟刹套装 液压',      'qty', 1, 'unit', '套'),
    JSON_OBJECT('item_code', 'demo_item_chain_001',      'item_name', 'demo_链条 11速',          'qty', 1, 'unit', '条'),
    JSON_OBJECT('item_code', 'demo_item_derailleur_001', 'item_name', 'demo_变速器 后拨 11速',   'qty', 1, 'unit', '个'),
    JSON_OBJECT('item_code', 'demo_item_handlebar_001',  'item_name', 'demo_车把 铝合金',        'qty', 1, 'unit', '个'),
    JSON_OBJECT('item_code', 'demo_item_saddle_001',     'item_name', 'demo_坐垫 运动型',        'qty', 1, 'unit', '个'),
    JSON_OBJECT('item_code', 'demo_item_pedal_001',      'item_name', 'demo_脚踏套装',           'qty', 1, 'unit', '套'),
    JSON_OBJECT('item_code', 'demo_item_grip_001',       'item_name', 'demo_把套 硅胶',          'qty', 1, 'unit', '对'),
    JSON_OBJECT('item_code', 'demo_item_tire_001',       'item_name', 'demo_外胎 29x2.25',       'qty', 2, 'unit', '条'),
    JSON_OBJECT('item_code', 'demo_item_cable_001',      'item_name', 'demo_刹车线 不锈钢',      'qty', 2, 'unit', '根')
  ),
  '0',
  NOW()
),
(
  @item_rb,
  'demo_bom_rb_001',
  'V1.0',
  JSON_ARRAY(
    JSON_OBJECT('item_code', 'demo_item_frame_rb_001',   'item_name', 'demo_公路车车架 B1',      'qty', 1, 'unit', '个'),
    JSON_OBJECT('item_code', 'demo_item_fork_001',       'item_name', 'demo_前叉 气叉',          'qty', 1, 'unit', '个'),
    JSON_OBJECT('item_code', 'demo_item_wheelset_001',   'item_name', 'demo_轮组 29寸',          'qty', 1, 'unit', '套'),
    JSON_OBJECT('item_code', 'demo_item_brake_001',      'item_name', 'demo_碟刹套装 液压',      'qty', 1, 'unit', '套'),
    JSON_OBJECT('item_code', 'demo_item_chain_001',      'item_name', 'demo_链条 11速',          'qty', 1, 'unit', '条'),
    JSON_OBJECT('item_code', 'demo_item_derailleur_001', 'item_name', 'demo_变速器 后拨 11速',   'qty', 1, 'unit', '个'),
    JSON_OBJECT('item_code', 'demo_item_handlebar_001',  'item_name', 'demo_车把 铝合金',        'qty', 1, 'unit', '个'),
    JSON_OBJECT('item_code', 'demo_item_saddle_001',     'item_name', 'demo_坐垫 运动型',        'qty', 1, 'unit', '个')
  ),
  '0',
  NOW()
),
(
  @item_frame_mtb,
  'demo_bom_frame_mtb_001',
  'V1.0',
  JSON_ARRAY(
    JSON_OBJECT('item_code', 'demo_item_tire_001',  'item_name', 'demo_外胎 29x2.25',   'qty', 1, 'unit', '条'),
    JSON_OBJECT('item_code', 'demo_item_cable_001', 'item_name', 'demo_刹车线 不锈钢',  'qty', 1, 'unit', '根')
  ),
  '0',
  NOW()
);

SET @bom_mtb   = (SELECT `bom_id` FROM `base_bom` WHERE `bom_code` = 'demo_bom_mtb_001');
SET @bom_rb    = (SELECT `bom_id` FROM `base_bom` WHERE `bom_code` = 'demo_bom_rb_001');
SET @bom_frame = (SELECT `bom_id` FROM `base_bom` WHERE `bom_code` = 'demo_bom_frame_mtb_001');


-- ============================================================================
-- 6. 基础资料 — base_route（3 条）
-- ============================================================================

INSERT INTO `base_route` (`item_id`, `route_code`, `version`, `steps_json`, `status`, `create_time`)
VALUES
(
  @item_mtb,
  'demo_route_mtb_001',
  'V1.0',
  JSON_ARRAY(
    JSON_OBJECT('seq', 1, 'process_code', 'demo_proc_frame_prep',    'process_name', 'demo_车架预装',      'standard_minutes', 30),
    JSON_OBJECT('seq', 2, 'process_code', 'demo_proc_fork_install',  'process_name', 'demo_前叉安装',      'standard_minutes', 15),
    JSON_OBJECT('seq', 3, 'process_code', 'demo_proc_wheel_install', 'process_name', 'demo_轮组安装',      'standard_minutes', 20),
    JSON_OBJECT('seq', 4, 'process_code', 'demo_proc_brake_install', 'process_name', 'demo_刹车安装',      'standard_minutes', 25),
    JSON_OBJECT('seq', 5, 'process_code', 'demo_proc_transmission',  'process_name', 'demo_传动系统安装',  'standard_minutes', 30),
    JSON_OBJECT('seq', 6, 'process_code', 'demo_proc_elec_check',    'process_name', 'demo_电气检查',      'standard_minutes', 10),
    JSON_OBJECT('seq', 7, 'process_code', 'demo_proc_final_qc',      'process_name', 'demo_整车质检',      'standard_minutes', 20),
    JSON_OBJECT('seq', 8, 'process_code', 'demo_proc_pack',          'process_name', 'demo_包装入库',      'standard_minutes', 15)
  ),
  '0',
  NOW()
),
(
  @item_rb,
  'demo_route_rb_001',
  'V1.0',
  JSON_ARRAY(
    JSON_OBJECT('seq', 1, 'process_code', 'demo_proc_frame_prep',    'process_name', 'demo_车架预装',      'standard_minutes', 25),
    JSON_OBJECT('seq', 2, 'process_code', 'demo_proc_fork_install',  'process_name', 'demo_前叉安装',      'standard_minutes', 10),
    JSON_OBJECT('seq', 3, 'process_code', 'demo_proc_wheel_install', 'process_name', 'demo_轮组安装',      'standard_minutes', 15),
    JSON_OBJECT('seq', 4, 'process_code', 'demo_proc_brake_install', 'process_name', 'demo_刹车安装',      'standard_minutes', 20),
    JSON_OBJECT('seq', 5, 'process_code', 'demo_proc_transmission',  'process_name', 'demo_传动系统安装',  'standard_minutes', 25),
    JSON_OBJECT('seq', 6, 'process_code', 'demo_proc_elec_check',    'process_name', 'demo_电气检查',      'standard_minutes', 10),
    JSON_OBJECT('seq', 7, 'process_code', 'demo_proc_final_qc',      'process_name', 'demo_整车质检',      'standard_minutes', 20),
    JSON_OBJECT('seq', 8, 'process_code', 'demo_proc_pack',          'process_name', 'demo_包装入库',      'standard_minutes', 15)
  ),
  '0',
  NOW()
),
(
  @item_frame_mtb,
  'demo_route_frame_001',
  'V1.0',
  JSON_ARRAY(
    JSON_OBJECT('seq', 1, 'process_code', 'demo_proc_wheel_install', 'process_name', 'demo_轮组安装',  'standard_minutes', 20),
    JSON_OBJECT('seq', 2, 'process_code', 'demo_proc_final_qc',      'process_name', 'demo_整车质检',  'standard_minutes', 20)
  ),
  '0',
  NOW()
);

SET @route_mtb   = (SELECT `route_id` FROM `base_route` WHERE `route_code` = 'demo_route_mtb_001');
SET @route_rb    = (SELECT `route_id` FROM `base_route` WHERE `route_code` = 'demo_route_rb_001');
SET @route_frame = (SELECT `route_id` FROM `base_route` WHERE `route_code` = 'demo_route_frame_001');


-- ============================================================================
-- 7. 基础资料 — base_equipment（8 条）
-- ============================================================================
-- status: 0=正常, 1=停用, 2=维修中, 3=报废

INSERT INTO `base_equipment` (`equipment_code`, `equipment_name`, `unit_id`, `model`, `status`, `create_time`)
VALUES
('demo_equip_torque_001',       'demo_扭矩扳手',       @unit_assy,  'TQ-200',        '0', NOW()),
('demo_equip_pneumatic_001',    'demo_气动工具',       @unit_final, 'PN-500',        '0', NOW()),
('demo_equip_wheel_stand_001',  'demo_轮组校正台',     @unit_wheel, 'WS-TS-100',     '0', NOW()),
('demo_equip_brake_tester_001', 'demo_制动测试台',     @unit_qc,    'BT-200',        '0', NOW()),
('demo_equip_bike_tester_001',  'demo_整车检测台',     @unit_qc,    'BI-TEST-01',    '0', NOW()),
('demo_equip_lift_001',         'demo_装配升降台',     @unit_final, 'LIFT-300',      '0', NOW()),
('demo_equip_packer_001',       'demo_自动包装机',     @unit_pack,  'PK-AUTO-01',    '0', NOW()),
('demo_equip_alignment_001',    'demo_车架校正工具',   @unit_assy,  'AL-TOOL-01',    '0', NOW());

SET @equip_torque       = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'demo_equip_torque_001');
SET @equip_pneumatic    = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'demo_equip_pneumatic_001');
SET @equip_wheel_stand  = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'demo_equip_wheel_stand_001');
SET @equip_brake_tester = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'demo_equip_brake_tester_001');
SET @equip_bike_tester  = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'demo_equip_bike_tester_001');
SET @equip_lift         = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'demo_equip_lift_001');
SET @equip_packer       = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'demo_equip_packer_001');
SET @equip_alignment    = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'demo_equip_alignment_001');


-- ============================================================================
-- 8. 生产 — pro_work_order（5 条）
-- ============================================================================
-- status: 0=待生产, 1=生产中, 2=已完成, 3=已关闭

INSERT INTO `pro_work_order` (`work_order_no`, `order_no`, `item_id`, `plan_qty`, `unit`, `plan_start_time`, `plan_end_time`, `work_unit_id`, `route_id`, `status`, `create_time`)
VALUES
('demo_wo_20240701_001', 'demo_order_20240701_001', @item_mtb, 10, '辆', DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_ADD(NOW(), INTERVAL 5 DAY), @unit_final, @route_mtb, '1', DATE_SUB(NOW(), INTERVAL 5 DAY)),
('demo_wo_20240702_001', 'demo_order_20240702_001', @item_rb,   5, '辆', DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_ADD(NOW(), INTERVAL 7 DAY), @unit_final, @route_rb,  '1', DATE_SUB(NOW(), INTERVAL 3 DAY)),
('demo_wo_20240703_001', 'demo_order_20240703_001', @item_mtb,  8, '辆', DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_ADD(NOW(), INTERVAL 9 DAY), @unit_final, @route_mtb, '0', DATE_SUB(NOW(), INTERVAL 1 DAY)),
('demo_wo_20240704_001', 'demo_order_20240704_001', @item_rb,   3, '辆', NOW(),                           DATE_ADD(NOW(), INTERVAL 10 DAY),@unit_final, @route_rb,  '0', NOW()),
('demo_wo_20240705_001', 'demo_order_20240705_001', @item_mtb, 12, '辆', DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY), @unit_final, @route_mtb, '2', DATE_SUB(NOW(), INTERVAL 7 DAY));

SET @wo_001 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'demo_wo_20240701_001');
SET @wo_002 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'demo_wo_20240702_001');
SET @wo_003 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'demo_wo_20240703_001');
SET @wo_004 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'demo_wo_20240704_001');
SET @wo_005 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'demo_wo_20240705_001');


-- ============================================================================
-- 9. 生产 — pro_work_process（10 条）
-- ============================================================================
-- status: 0=待加工, 1=加工中, 2=已完成
-- qc_result: P=合格, F=不合格, N=未检

INSERT INTO `pro_work_process` (`work_order_id`, `process_id`, `equipment_id`, `operator`, `start_time`, `end_time`, `report_qty`, `qc_result`, `status`, `create_time`)
VALUES
-- 工单1：已完成的工序流转（5道）
(@wo_001, @proc_frame_prep,    @equip_alignment,    'demo_操作工A', DATE_SUB(NOW(), INTERVAL 4 DAY), DATE_SUB(NOW(), INTERVAL 4 DAY), 10, 'P', '2', DATE_SUB(NOW(), INTERVAL 4 DAY)),
(@wo_001, @proc_fork_install,  @equip_torque,       'demo_操作工A', DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY), 10, 'P', '2', DATE_SUB(NOW(), INTERVAL 3 DAY)),
(@wo_001, @proc_wheel_install, @equip_wheel_stand,  'demo_操作工B', DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY), 10, 'P', '2', DATE_SUB(NOW(), INTERVAL 2 DAY)),
(@wo_001, @proc_brake_install, @equip_brake_tester, 'demo_操作工B', DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY), 10, 'P', '2', DATE_SUB(NOW(), INTERVAL 1 DAY)),
(@wo_001, @proc_transmission,  @equip_torque,       'demo_操作工C', DATE_SUB(NOW(), INTERVAL 1 DAY), NULL,                          8,  'N', '1', DATE_SUB(NOW(), INTERVAL 1 DAY)),

-- 工单2：部分完成的工序流转（3道）
(@wo_002, @proc_frame_prep,    @equip_pneumatic,    'demo_操作工D', DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY), 5, 'P', '2', DATE_SUB(NOW(), INTERVAL 2 DAY)),
(@wo_002, @proc_fork_install,  @equip_torque,       'demo_操作工D', DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY), 5, 'P', '2', DATE_SUB(NOW(), INTERVAL 1 DAY)),
(@wo_002, @proc_wheel_install, @equip_wheel_stand,  'demo_操作工E', NOW(),                           NULL,                          3,  'N', '1', NOW()),

-- 工单5：已完成的工序流转（2道）
(@wo_005, @proc_frame_prep,    @equip_alignment,    'demo_操作工A', DATE_SUB(NOW(), INTERVAL 6 DAY), DATE_SUB(NOW(), INTERVAL 6 DAY), 12, 'P', '2', DATE_SUB(NOW(), INTERVAL 6 DAY)),
(@wo_005, @proc_fork_install,  @equip_torque,       'demo_操作工A', DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY), 12, 'P', '2', DATE_SUB(NOW(), INTERVAL 5 DAY));

SET @wpp_001 = (SELECT `process_record_id` FROM `pro_work_process` WHERE `work_order_id` = @wo_001 AND `process_id` = @proc_frame_prep    LIMIT 1);
SET @wpp_002 = (SELECT `process_record_id` FROM `pro_work_process` WHERE `work_order_id` = @wo_001 AND `process_id` = @proc_fork_install  LIMIT 1);
SET @wpp_003 = (SELECT `process_record_id` FROM `pro_work_process` WHERE `work_order_id` = @wo_001 AND `process_id` = @proc_wheel_install LIMIT 1);
SET @wpp_004 = (SELECT `process_record_id` FROM `pro_work_process` WHERE `work_order_id` = @wo_001 AND `process_id` = @proc_brake_install LIMIT 1);
SET @wpp_005 = (SELECT `process_record_id` FROM `pro_work_process` WHERE `work_order_id` = @wo_001 AND `process_id` = @proc_transmission  LIMIT 1);
SET @wpp_006 = (SELECT `process_record_id` FROM `pro_work_process` WHERE `work_order_id` = @wo_002 AND `process_id` = @proc_frame_prep    LIMIT 1);
SET @wpp_007 = (SELECT `process_record_id` FROM `pro_work_process` WHERE `work_order_id` = @wo_002 AND `process_id` = @proc_fork_install  LIMIT 1);
SET @wpp_008 = (SELECT `process_record_id` FROM `pro_work_process` WHERE `work_order_id` = @wo_002 AND `process_id` = @proc_wheel_install LIMIT 1);
SET @wpp_009 = (SELECT `process_record_id` FROM `pro_work_process` WHERE `work_order_id` = @wo_005 AND `process_id` = @proc_frame_prep    LIMIT 1);
SET @wpp_010 = (SELECT `process_record_id` FROM `pro_work_process` WHERE `work_order_id` = @wo_005 AND `process_id` = @proc_fork_install  LIMIT 1);


-- ============================================================================
-- 10. 仓储 — wms_inventory（10 条）
-- ============================================================================

INSERT INTO `wms_inventory` (`item_id`, `location_id`, `qty`, `locked_qty`, `batch_no`, `update_time`)
VALUES
(@item_frame_mtb,  @loc_raw,    50, 0,  'demo_batch_20240701', NOW()),
(@item_frame_rb,   @loc_raw,    30, 0,  'demo_batch_20240701', NOW()),
(@item_fork,       @loc_area_a, 80, 5,  'demo_batch_20240701', NOW()),
(@item_wheelset,   @loc_area_a, 40, 2,  'demo_batch_20240702', NOW()),
(@item_brake,      @loc_area_b, 60, 0,  'demo_batch_20240702', NOW()),
(@item_chain,      @loc_area_b, 100,0,  'demo_batch_20240703', NOW()),
(@item_derailleur, @loc_area_b, 45, 3,  'demo_batch_20240703', NOW()),
(@item_handlebar,  @loc_area_c, 70, 0,  'demo_batch_20240704', NOW()),
(@item_saddle,     @loc_area_c, 55, 0,  'demo_batch_20240704', NOW()),
(@item_tire,       @loc_raw,    120,10, 'demo_batch_20240705', NOW());


-- ============================================================================
-- 11. 仓储 — wms_stock_doc（5 条）
-- ============================================================================
-- doc_type: I=入库, O=出库, T=移库

INSERT INTO `wms_stock_doc` (`doc_no`, `doc_type`, `related_order_no`, `status`, `details_json`, `create_time`)
VALUES
(
  'demo_doc_in_20240701_001',
  'I',
  'demo_po_20240701_001',
  '2',
  JSON_ARRAY(
    JSON_OBJECT('item_code', 'demo_item_frame_mtb_001',  'item_name', 'demo_山地车车架 A1',  'qty', 20, 'location_code', 'demo_loc_wh_001'),
    JSON_OBJECT('item_code', 'demo_item_fork_001',       'item_name', 'demo_前叉 气叉',      'qty', 30, 'location_code', 'demo_loc_area_a01')
  ),
  DATE_SUB(NOW(), INTERVAL 7 DAY)
),
(
  'demo_doc_in_20240702_001',
  'I',
  'demo_po_20240702_001',
  '2',
  JSON_ARRAY(
    JSON_OBJECT('item_code', 'demo_item_brake_001', 'item_name', 'demo_碟刹套装 液压', 'qty', 20, 'location_code', 'demo_loc_area_b01'),
    JSON_OBJECT('item_code', 'demo_item_chain_001', 'item_name', 'demo_链条 11速',     'qty', 50, 'location_code', 'demo_loc_area_b01')
  ),
  DATE_SUB(NOW(), INTERVAL 5 DAY)
),
(
  'demo_doc_out_20240703_001',
  'O',
  'demo_wo_20240701_001',
  '2',
  JSON_ARRAY(
    JSON_OBJECT('item_code', 'demo_item_frame_mtb_001', 'item_name', 'demo_山地车车架 A1', 'qty', 10, 'location_code', 'demo_loc_wh_001'),
    JSON_OBJECT('item_code', 'demo_item_fork_001',      'item_name', 'demo_前叉 气叉',     'qty', 10, 'location_code', 'demo_loc_area_a01')
  ),
  DATE_SUB(NOW(), INTERVAL 4 DAY)
),
(
  'demo_doc_trans_20240704_001',
  'T',
  NULL,
  '2',
  JSON_ARRAY(
    JSON_OBJECT('item_code', 'demo_item_tire_001', 'item_name', 'demo_外胎 29x2.25', 'qty', 40, 'location_code_from', 'demo_loc_wh_001', 'location_code_to', 'demo_loc_area_c01')
  ),
  DATE_SUB(NOW(), INTERVAL 3 DAY)
),
(
  'demo_doc_out_20240705_001',
  'O',
  'demo_wo_20240702_001',
  '1',
  JSON_ARRAY(
    JSON_OBJECT('item_code', 'demo_item_wheelset_001', 'item_name', 'demo_轮组 29寸', 'qty', 5, 'location_code', 'demo_loc_area_a01')
  ),
  DATE_SUB(NOW(), INTERVAL 1 DAY)
);


-- ============================================================================
-- 12. 质量 — qms_inspection_item（8 条）
-- ============================================================================

INSERT INTO `qms_inspection_item` (`process_id`, `item_name`, `standard`, `check_method`, `status`, `create_time`)
VALUES
(@proc_frame_prep,    'demo_车架外观检查',     'demo_无裂纹、无变形、焊接饱满',          '目视',   '0', NOW()),
(@proc_fork_install,  'demo_前叉安装扭矩',     'demo_扭矩 25±2 N·m',                     '扭矩扳手','0', NOW()),
(@proc_wheel_install, 'demo_轮组偏摆检查',     'demo_径向跳动 ≤0.5mm，轴向跳动 ≤0.5mm',   '偏摆仪', '0', NOW()),
(@proc_brake_install, 'demo_刹车制动力测试',   'demo_前后制动力均 ≥200N',                '制动测试台','0', NOW()),
(@proc_transmission,  'demo_变速准确性检查',   'demo_各档位变速顺畅、无异响',            '手动测试','0', NOW()),
(@proc_elec_check,    'demo_电气功能检查',     'demo_灯光、喇叭、仪表功能正常',          '功能测试','0', NOW()),
(@proc_final_qc,      'demo_整车路试检查',     'demo_骑乘无异响、刹车灵敏、转向灵活',    '路试',   '0', NOW()),
(@proc_pack,          'demo_包装完整性检查',   'demo_附件齐全、标签正确、包装完好',      '目视',   '0', NOW());

SET @qc_item_01 = (SELECT `inspection_item_id` FROM `qms_inspection_item` WHERE `item_name` = 'demo_车架外观检查'     AND `process_id` = @proc_frame_prep    LIMIT 1);
SET @qc_item_02 = (SELECT `inspection_item_id` FROM `qms_inspection_item` WHERE `item_name` = 'demo_前叉安装扭矩'     AND `process_id` = @proc_fork_install  LIMIT 1);
SET @qc_item_03 = (SELECT `inspection_item_id` FROM `qms_inspection_item` WHERE `item_name` = 'demo_轮组偏摆检查'     AND `process_id` = @proc_wheel_install LIMIT 1);
SET @qc_item_04 = (SELECT `inspection_item_id` FROM `qms_inspection_item` WHERE `item_name` = 'demo_刹车制动力测试'   AND `process_id` = @proc_brake_install LIMIT 1);
SET @qc_item_05 = (SELECT `inspection_item_id` FROM `qms_inspection_item` WHERE `item_name` = 'demo_变速准确性检查'   AND `process_id` = @proc_transmission  LIMIT 1);
SET @qc_item_06 = (SELECT `inspection_item_id` FROM `qms_inspection_item` WHERE `item_name` = 'demo_电气功能检查'     AND `process_id` = @proc_elec_check    LIMIT 1);
SET @qc_item_07 = (SELECT `inspection_item_id` FROM `qms_inspection_item` WHERE `item_name` = 'demo_整车路试检查'     AND `process_id` = @proc_final_qc      LIMIT 1);
SET @qc_item_08 = (SELECT `inspection_item_id` FROM `qms_inspection_item` WHERE `item_name` = 'demo_包装完整性检查'   AND `process_id` = @proc_pack          LIMIT 1);


-- ============================================================================
-- 13. 质量 — qms_inspection（5 条）
-- ============================================================================
-- result: P=合格, F=不合格
-- status: 1=正常, 0=作废

INSERT INTO `qms_inspection` (`inspection_no`, `work_order_id`, `process_id`, `result`, `details_json`, `inspector`, `inspection_time`, `status`)
VALUES
(
  'demo_qc_20240701_001',
  @wo_001, @proc_frame_prep,
  'P',
  JSON_ARRAY(
    JSON_OBJECT('item_name', 'demo_车架外观检查',   'standard', 'demo_无裂纹、无变形、焊接饱满',         'result', 'P', 'actual', 'demo_外观完好，焊接均匀'),
    JSON_OBJECT('item_name', 'demo_车架尺寸检查',   'standard', 'demo_头管角度 67±0.5°，轴距 1200±2mm',    'result', 'P', 'actual', 'demo_头管67.2°，轴距1200mm')
  ),
  'demo_质检员A', DATE_SUB(NOW(), INTERVAL 4 DAY), '1'
),
(
  'demo_qc_20240701_002',
  @wo_001, @proc_fork_install,
  'P',
  JSON_ARRAY(
    JSON_OBJECT('item_name', 'demo_前叉安装扭矩',   'standard', 'demo_扭矩 25±2 N·m',                     'result', 'P', 'actual', 'demo_26.1 N·m')
  ),
  'demo_质检员A', DATE_SUB(NOW(), INTERVAL 3 DAY), '1'
),
(
  'demo_qc_20240701_003',
  @wo_001, @proc_wheel_install,
  'F',
  JSON_ARRAY(
    JSON_OBJECT('item_name', 'demo_轮组偏摆检查',   'standard', 'demo_径向跳动 ≤0.5mm，轴向跳动 ≤0.5mm',   'result', 'F', 'actual', 'demo_前轮径向跳动 0.8mm，超差')
  ),
  'demo_质检员B', DATE_SUB(NOW(), INTERVAL 2 DAY), '1'
),
(
  'demo_qc_20240702_001',
  @wo_002, @proc_frame_prep,
  'P',
  JSON_ARRAY(
    JSON_OBJECT('item_name', 'demo_车架外观检查',   'standard', 'demo_无裂纹、无变形、焊接饱满',         'result', 'P', 'actual', 'demo_外观完好')
  ),
  'demo_质检员A', DATE_SUB(NOW(), INTERVAL 2 DAY), '1'
),
(
  'demo_qc_20240705_001',
  @wo_005, @proc_frame_prep,
  'P',
  JSON_ARRAY(
    JSON_OBJECT('item_name', 'demo_车架外观检查',   'standard', 'demo_无裂纹、无变形、焊接饱满',         'result', 'P', 'actual', 'demo_外观完好，焊接均匀'),
    JSON_OBJECT('item_name', 'demo_车架尺寸检查',   'standard', 'demo_头管角度 67±0.5°，轴距 1200±2mm',    'result', 'P', 'actual', 'demo_头管67.0°，轴距1201mm')
  ),
  'demo_质检员A', DATE_SUB(NOW(), INTERVAL 6 DAY), '1'
);

SET @qc_01 = (SELECT `inspection_id` FROM `qms_inspection` WHERE `inspection_no` = 'demo_qc_20240701_001');
SET @qc_02 = (SELECT `inspection_id` FROM `qms_inspection` WHERE `inspection_no` = 'demo_qc_20240701_002');
SET @qc_03 = (SELECT `inspection_id` FROM `qms_inspection` WHERE `inspection_no` = 'demo_qc_20240701_003');
SET @qc_04 = (SELECT `inspection_id` FROM `qms_inspection` WHERE `inspection_no` = 'demo_qc_20240702_001');
SET @qc_05 = (SELECT `inspection_id` FROM `qms_inspection` WHERE `inspection_no` = 'demo_qc_20240705_001');


-- ============================================================================
-- 14. 质量 — qms_defect（3 条，关联不合格质检）
-- ============================================================================

INSERT INTO `qms_defect` (`inspection_id`, `work_order_id`, `process_id`, `defect_type`, `qty`, `handle_result`, `status`, `create_time`)
VALUES
(@qc_03, @wo_001, @proc_wheel_install, 'demo_轮组偏摆超差', 1, 'demo_返工调整后复检合格', '2', DATE_SUB(NOW(), INTERVAL 2 DAY)),
(NULL,   @wo_001, @proc_brake_install, 'demo_刹车异响',     1, 'demo_更换刹车片后合格',   '2', DATE_SUB(NOW(), INTERVAL 1 DAY)),
(NULL,   @wo_005, @proc_fork_install,  'demo_前叉漏油',     1, 'demo_更换油封后合格',     '2', DATE_SUB(NOW(), INTERVAL 5 DAY));


-- ============================================================================
-- 15. 安灯 — andon_alert（5 条）
-- ============================================================================
-- alert_level: 1=一般, 2=紧急, 3=严重
-- status: 0=待处理, 1=处理中, 2=已处理

INSERT INTO `andon_alert` (`alert_no`, `work_order_id`, `unit_id`, `equipment_id`, `alert_type`, `alert_level`, `status`, `create_time`, `handle_time`)
VALUES
('demo_andon_20240701_001', @wo_001, @unit_assy,  @equip_torque,       'demo_工具故障',  '2', '2', DATE_SUB(NOW(), INTERVAL 4 DAY), DATE_SUB(NOW(), INTERVAL 4 DAY)),
('demo_andon_20240702_001', @wo_002, @unit_wheel, @equip_wheel_stand,  'demo_设备异常',  '2', '2', DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY)),
('demo_andon_20240703_001', @wo_001, @unit_final, @equip_pneumatic,    'demo_物料短缺',  '1', '1', DATE_SUB(NOW(), INTERVAL 1 DAY), NULL),
('demo_andon_20240704_001', NULL,    @unit_qc,    @equip_brake_tester, 'demo_质检异常',  '3', '0', NOW(),                           NULL),
('demo_andon_20240705_001', @wo_003, @unit_final, NULL,                'demo_缺料报警',  '1', '2', DATE_SUB(NOW(), INTERVAL 1 DAY), NOW());


-- ============================================================================
-- 16. 安全 — saf_training（5 条）
-- ============================================================================
-- status: 0=计划中, 1=进行中, 2=已完成

INSERT INTO `saf_training` (`training_title`, `training_type`, `trainer`, `start_time`, `end_time`, `users_json`, `status`)
VALUES
(
  'demo_新员工安全入职培训',
  'demo_入职培训',
  'demo_安全主管-赵工',
  DATE_SUB(NOW(), INTERVAL 30 DAY),
  DATE_SUB(NOW(), INTERVAL 30 DAY),
  JSON_ARRAY('demo_操作工A', 'demo_操作工B', 'demo_操作工C', 'demo_操作工D', 'demo_操作工E'),
  '2'
),
(
  'demo_装配线机械安全操作',
  'demo_操作培训',
  'demo_安全主管-赵工',
  DATE_SUB(NOW(), INTERVAL 20 DAY),
  DATE_SUB(NOW(), INTERVAL 20 DAY),
  JSON_ARRAY('demo_操作工A', 'demo_操作工B', 'demo_操作工C'),
  '2'
),
(
  'demo_化学品安全使用培训',
  'demo_专项培训',
  'demo_化学品专员-孙工',
  DATE_SUB(NOW(), INTERVAL 10 DAY),
  DATE_SUB(NOW(), INTERVAL 10 DAY),
  JSON_ARRAY('demo_操作工D', 'demo_操作工E'),
  '2'
),
(
  'demo_月度安全演练-消防疏散',
  'demo_应急演练',
  'demo_安全主管-赵工',
  DATE_ADD(NOW(), INTERVAL 5 DAY),
  DATE_ADD(NOW(), INTERVAL 5 DAY),
  JSON_ARRAY('demo_操作工A', 'demo_操作工B', 'demo_操作工C', 'demo_操作工D', 'demo_操作工E', 'demo_质检员A', 'demo_质检员B'),
  '0'
),
(
  'demo_紧急救护与心肺复苏',
  'demo_技能培训',
  'demo_医护室-周医生',
  DATE_SUB(NOW(), INTERVAL 5 DAY),
  DATE_SUB(NOW(), INTERVAL 5 DAY),
  JSON_ARRAY('demo_操作工A', 'demo_操作工B', 'demo_质检员A', 'demo_质检员B'),
  '2'
);


-- ============================================================================
-- 17. 安全 — saf_safety_event（3 条）
-- ============================================================================
-- event_type: I=检查, H=隐患, A=事故
-- level: L=低, M=中, H=高
-- status: 0=待处理, 1=处理中, 2=已关闭

INSERT INTO `saf_safety_event` (`parent_id`, `event_type`, `title`, `level`, `responsible_user`, `status`, `event_time`, `close_time`)
VALUES
(0, 'I', 'demo_月度安全检查-车架装配线',   'L', 'demo_李工', '2', DATE_SUB(NOW(), INTERVAL 15 DAY), DATE_SUB(NOW(), INTERVAL 15 DAY)),
(0, 'H', 'demo_气动工具气管老化隐患',      'M', 'demo_王工', '1', DATE_SUB(NOW(), INTERVAL 7 DAY),  NULL),
(0, 'H', 'demo_轮组校正台安全防护罩缺失',  'H', 'demo_王工', '0', DATE_SUB(NOW(), INTERVAL 2 DAY),  NULL);


-- ============================================================================
-- 18. 系统配置 — sys_config（若干 demo 配置）
-- ============================================================================
-- 不删除现有 config_id=1 (system.name)，只新增 demo_ 配置

INSERT INTO `sys_config` (`config_key`, `config_value`, `config_name`, `config_type`, `status`, `update_time`)
VALUES
('demo.assembly.line.speed',        '1.5',          'demo_装配线速度(m/s)',   'production', '0', NOW()),
('demo.qc.tolerance.wheel_runout',  '0.5',          'demo_轮组偏摆公差(mm)',   'quality',    '0', NOW()),
('demo.qc.tolerance.torque_range',  '±2',           'demo_扭矩公差范围(N·m)',  'quality',    '0', NOW()),
('demo.system.alert.timeout',       '300',          'demo_安灯超时报警(秒)',   'andon',      '0', NOW()),
('demo.erp.sync.interval',          '600',          'demo_ERP同步间隔(秒)',    'integration','0', NOW()),
('demo.batch.prefix',               'demo_batch_',  'demo_批次号前缀',         'production', '0', NOW());


-- ============================================================================
-- 19. ERP同步 — erp_sync_log（5 条）
-- ============================================================================
-- sync_direction: I=入站(ERP→MES), O=出站(MES→ERP)
-- sync_status: 0=成功, 1=失败

INSERT INTO `erp_sync_log` (`biz_type`, `biz_id`, `sync_direction`, `sync_status`, `request_data`, `response_data`, `sync_time`)
VALUES
(
  'ITEM',
  'demo_item_mtb_001',
  'I',
  '0',
  JSON_OBJECT('item_code', 'demo_item_mtb_001', 'item_name', 'demo_山地车整车 X1'),
  JSON_OBJECT('code', '200', 'message', '同步成功'),
  DATE_SUB(NOW(), INTERVAL 6 DAY)
),
(
  'ITEM',
  'demo_item_rb_001',
  'I',
  '0',
  JSON_OBJECT('item_code', 'demo_item_rb_001', 'item_name', 'demo_公路车整车 R1'),
  JSON_OBJECT('code', '200', 'message', '同步成功'),
  DATE_SUB(NOW(), INTERVAL 6 DAY)
),
(
  'ORDER',
  'demo_order_20240701_001',
  'I',
  '0',
  JSON_OBJECT('order_no', 'demo_order_20240701_001', 'item_code', 'demo_item_mtb_001', 'qty', 10),
  JSON_OBJECT('code', '200', 'message', '同步成功'),
  DATE_SUB(NOW(), INTERVAL 5 DAY)
),
(
  'WORK_ORDER',
  'demo_wo_20240701_001',
  'O',
  '0',
  JSON_OBJECT('work_order_no', 'demo_wo_20240701_001', 'status', '1'),
  JSON_OBJECT('code', '200', 'message', '同步成功'),
  DATE_SUB(NOW(), INTERVAL 4 DAY)
),
(
  'INVENTORY',
  'demo_batch_20240701',
  'O',
  '1',
  JSON_OBJECT('batch_no', 'demo_batch_20240701', 'qty_total', 80),
  JSON_OBJECT('code', '500', 'message', 'demo_网络超时'),
  DATE_SUB(NOW(), INTERVAL 3 DAY)
);


-- ============================================================================
-- 20. 系统管理 — sys_role（4 条 demo_ 角色）
-- ============================================================================
-- 注意: init.sql 已有 role_id=1 admin、role_id=2 user
-- 这里补充 demo_ 前缀角色，role_key 以 demo_ 开头以便清理脚本识别

INSERT INTO `sys_role` (`role_key`, `role_name`, `status`, `create_time`)
VALUES
('demo_admin',     'demo_管理员',   '0', NOW()),
('demo_manager',   'demo_生产经理', '0', NOW()),
('demo_operator',  'demo_操作员',   '0', NOW()),
('demo_viewer',    'demo_只读用户', '0', NOW());


-- ============================================================================
-- 21. 系统管理 — sys_menu（种子菜单，对应现有前端路由）
-- ============================================================================
-- menu_type: M=目录 C=菜单 F=按钮
-- 注意: 目前 sys_menu 页面 menuType 表单存在 CHAR(1) vs 中文值不匹配问题（待后续修复）
-- 种子数据直接使用编码值

-- 顶级目录
INSERT INTO `sys_menu` (`parent_id`, `menu_name`, `path`, `perms`, `menu_type`, `order_num`, `status`)
VALUES
(0, '系统管理', NULL,       'demo_system',         'M', 1, '0'),
(0, '基础数据', NULL,       'demo_base',           'M', 2, '0'),
(0, '生产执行', NULL,       'demo_production',     'M', 3, '0'),
(0, '仓储库存', NULL,       'demo_warehouse',      'M', 4, '0'),
(0, '质量管理', NULL,       'demo_quality',        'M', 5, '0'),
(0, '报表中心', NULL,       'demo_report',         'M', 6, '0');

-- 系统管理子菜单（parent_id 引用上面插入的自增 ID，这里重新用子查询）
INSERT INTO `sys_menu` (`parent_id`, `menu_name`, `path`, `perms`, `menu_type`, `order_num`, `status`)
SELECT m.menu_id, '用户管理', '/system/user',           'demo_system:user:list',      'C', 1, '0' FROM `sys_menu` m WHERE m.perms = 'demo_system'
UNION ALL
SELECT m.menu_id, '角色管理', '/system/role',           'demo_system:role:list',      'C', 2, '0' FROM `sys_menu` m WHERE m.perms = 'demo_system'
UNION ALL
SELECT m.menu_id, '菜单管理', '/system/menu',           'demo_system:menu:list',      'C', 3, '0' FROM `sys_menu` m WHERE m.perms = 'demo_system'
UNION ALL
SELECT m.menu_id, '参数配置', '/system/config',         'demo_system:config:list',    'C', 4, '0' FROM `sys_menu` m WHERE m.perms = 'demo_system'
UNION ALL
SELECT m.menu_id, '操作日志', '/system/oper-log',       'demo_system:operlog:list',   'C', 5, '0' FROM `sys_menu` m WHERE m.perms = 'demo_system'
UNION ALL
SELECT m.menu_id, 'ERP同步日志','/system/erp-sync-log', 'demo_system:erpsync:list',   'C', 6, '0' FROM `sys_menu` m WHERE m.perms = 'demo_system';

-- 基础数据子菜单
INSERT INTO `sys_menu` (`parent_id`, `menu_name`, `path`, `perms`, `menu_type`, `order_num`, `status`)
SELECT m.menu_id, '物料管理', '/base/item',           'demo_base:item:list',         'C', 1, '0' FROM `sys_menu` m WHERE m.perms = 'demo_base'
UNION ALL
SELECT m.menu_id, '设备台账', '/base/equipment',      'demo_base:equipment:list',    'C', 2, '0' FROM `sys_menu` m WHERE m.perms = 'demo_base'
UNION ALL
SELECT m.menu_id, '工序管理', '/base/process',        'demo_base:process:list',      'C', 3, '0' FROM `sys_menu` m WHERE m.perms = 'demo_base'
UNION ALL
SELECT m.menu_id, '工作单元', '/base/work-unit',      'demo_base:workunit:list',     'C', 4, '0' FROM `sys_menu` m WHERE m.perms = 'demo_base'
UNION ALL
SELECT m.menu_id, 'BOM管理',  '/base/bom',            'demo_base:bom:list',          'C', 5, '0' FROM `sys_menu` m WHERE m.perms = 'demo_base'
UNION ALL
SELECT m.menu_id, '工艺路线', '/base/route',          'demo_base:route:list',        'C', 6, '0' FROM `sys_menu` m WHERE m.perms = 'demo_base';

-- 生产执行子菜单
INSERT INTO `sys_menu` (`parent_id`, `menu_name`, `path`, `perms`, `menu_type`, `order_num`, `status`)
SELECT m.menu_id, '工单管理',     '/production/work-order',     'demo_production:workorder:list',     'C', 1, '0' FROM `sys_menu` m WHERE m.perms = 'demo_production'
UNION ALL
SELECT m.menu_id, '生产工序',     '/production/work-process',   'demo_production:workprocess:list',   'C', 2, '0' FROM `sys_menu` m WHERE m.perms = 'demo_production'
UNION ALL
SELECT m.menu_id, '安灯告警管理', '/production/andon-alert',    'demo_production:andon:list',        'C', 3, '0' FROM `sys_menu` m WHERE m.perms = 'demo_production'
UNION ALL
SELECT m.menu_id, '设备保养',     '/production/maintenance',    'demo_production:maintenance:list',   'C', 4, '0' FROM `sys_menu` m WHERE m.perms = 'demo_production'
UNION ALL
SELECT m.menu_id, '设备维修工单', '/production/repair-order',   'demo_production:repairorder:list',   'C', 5, '0' FROM `sys_menu` m WHERE m.perms = 'demo_production'
UNION ALL
SELECT m.menu_id, '安全事件',     '/production/safety-event',   'demo_production:safetyevent:list',   'C', 6, '0' FROM `sys_menu` m WHERE m.perms = 'demo_production'
UNION ALL
SELECT m.menu_id, '安全培训',     '/production/safety-training','demo_production:safetytraining:list','C', 7, '0' FROM `sys_menu` m WHERE m.perms = 'demo_production';

-- 仓储库存子菜单
INSERT INTO `sys_menu` (`parent_id`, `menu_name`, `path`, `perms`, `menu_type`, `order_num`, `status`)
SELECT m.menu_id, '库存管理', '/warehouse/inventory',  'demo_warehouse:inventory:list',  'C', 1, '0' FROM `sys_menu` m WHERE m.perms = 'demo_warehouse'
UNION ALL
SELECT m.menu_id, '库位管理', '/warehouse/location',   'demo_warehouse:location:list',   'C', 2, '0' FROM `sys_menu` m WHERE m.perms = 'demo_warehouse'
UNION ALL
SELECT m.menu_id, '库存单据', '/warehouse/stock-doc',  'demo_warehouse:stockdoc:list',   'C', 3, '0' FROM `sys_menu` m WHERE m.perms = 'demo_warehouse';

-- 质量管理子菜单
INSERT INTO `sys_menu` (`parent_id`, `menu_name`, `path`, `perms`, `menu_type`, `order_num`, `status`)
SELECT m.menu_id, '质检单',     '/quality/inspection',       'demo_quality:inspection:list',      'C', 1, '0' FROM `sys_menu` m WHERE m.perms = 'demo_quality'
UNION ALL
SELECT m.menu_id, '缺陷管理',   '/quality/defect',           'demo_quality:defect:list',          'C', 2, '0' FROM `sys_menu` m WHERE m.perms = 'demo_quality'
UNION ALL
SELECT m.menu_id, '质检项管理', '/quality/inspection-item',  'demo_quality:inspectionitem:list',   'C', 3, '0' FROM `sys_menu` m WHERE m.perms = 'demo_quality';

-- 报表中心子菜单
INSERT INTO `sys_menu` (`parent_id`, `menu_name`, `path`, `perms`, `menu_type`, `order_num`, `status`)
SELECT m.menu_id, '生产工单报表', '/report/work-order',       'demo_report:workorder:list',        'C', 1, '0' FROM `sys_menu` m WHERE m.perms = 'demo_report'
UNION ALL
SELECT m.menu_id, '库存报表',     '/report/inventory',        'demo_report:inventory:list',        'C', 2, '0' FROM `sys_menu` m WHERE m.perms = 'demo_report'
UNION ALL
SELECT m.menu_id, '质量检验报表', '/report/quality',          'demo_report:quality:list',          'C', 3, '0' FROM `sys_menu` m WHERE m.perms = 'demo_report'
UNION ALL
SELECT m.menu_id, '设备维修报表', '/report/equipment-repair', 'demo_report:equipmentrepair:list',  'C', 4, '0' FROM `sys_menu` m WHERE m.perms = 'demo_report'
UNION ALL
SELECT m.menu_id, '安灯告警报表', '/report/andon',            'demo_report:andon:list',            'C', 5, '0' FROM `sys_menu` m WHERE m.perms = 'demo_report';


-- ============================================================================
-- 22. 操作日志 — sys_oper_log（5 条）
-- ============================================================================

INSERT INTO `sys_oper_log` (`module`, `oper_type`, `oper_user`, `oper_ip`, `request_method`, `status`, `oper_time`, `error_msg`)
VALUES
('demo_基础数据', 'INSERT', 'admin', '192.168.1.100', 'POST',   '0', DATE_SUB(NOW(), INTERVAL 6 DAY), NULL),
('demo_生产工单', 'INSERT', 'admin', '192.168.1.100', 'POST',   '0', DATE_SUB(NOW(), INTERVAL 5 DAY), NULL),
('demo_质检管理', 'UPDATE', 'admin', '192.168.1.101', 'PUT',    '0', DATE_SUB(NOW(), INTERVAL 4 DAY), NULL),
('demo_设备管理', 'DELETE', 'admin', '192.168.1.102', 'DELETE', '0', DATE_SUB(NOW(), INTERVAL 3 DAY), NULL),
('demo_仓储管理', 'INSERT', 'admin', '192.168.1.100', 'POST',   '1', DATE_SUB(NOW(), INTERVAL 2 DAY), 'demo_库存数量校验失败');


-- ============================================================================
-- 23. 设备管理 — eqm_maintenance（3 条）
-- ============================================================================
-- maintenance_type: P=计划维护, E=紧急维护, R=定期保养

INSERT INTO `eqm_maintenance` (`equipment_id`, `maintenance_type`, `plan_time`, `finish_time`, `responsible_user`, `status`, `remark`)
VALUES
(@equip_torque,       'R', DATE_SUB(NOW(), INTERVAL 14 DAY), DATE_SUB(NOW(), INTERVAL 14 DAY), 'demo_张工', '2', 'demo_扭矩扳手月度校准'),
(@equip_wheel_stand,  'P', DATE_SUB(NOW(), INTERVAL 7 DAY),  DATE_SUB(NOW(), INTERVAL 7 DAY),  'demo_王工', '2', 'demo_轮组校正台季度保养'),
(@equip_pneumatic,    'E', DATE_SUB(NOW(), INTERVAL 3 DAY),  DATE_SUB(NOW(), INTERVAL 3 DAY),  'demo_张工', '2', 'demo_气动工具气管更换');


-- ============================================================================
-- 24. 设备管理 — eqm_repair_order（3 条）
-- ============================================================================
-- status: 0=待维修, 1=维修中, 2=已完成

INSERT INTO `eqm_repair_order` (`equipment_id`, `fault_desc`, `report_user`, `report_time`, `repair_user`, `finish_time`, `status`, `result_desc`)
VALUES
(@equip_torque,       'demo_扭矩扳手显示异常',       'demo_操作工A', DATE_SUB(NOW(), INTERVAL 14 DAY), 'demo_张工', DATE_SUB(NOW(), INTERVAL 14 DAY), '2', 'demo_更换电池后恢复正常'),
(@equip_wheel_stand,  'demo_轮组校正台读数不准',     'demo_操作工B', DATE_SUB(NOW(), INTERVAL 7 DAY),  'demo_王工', DATE_SUB(NOW(), INTERVAL 7 DAY),  '2', 'demo_重新校准传感器后正常'),
(@equip_pneumatic,    'demo_气动工具压力不足',       'demo_操作工D', DATE_SUB(NOW(), INTERVAL 3 DAY),  'demo_张工', DATE_SUB(NOW(), INTERVAL 3 DAY),  '2', 'demo_更换气管接头后恢复正常');


COMMIT;

-- ============================================================================
-- 验证：查看插入结果
-- ============================================================================
-- SELECT 'base_item',         COUNT(*) FROM base_item         WHERE item_code        LIKE 'demo_%';
-- SELECT 'base_work_unit',    COUNT(*) FROM base_work_unit    WHERE unit_code        LIKE 'demo_%';
-- SELECT 'base_process',      COUNT(*) FROM base_process      WHERE process_code     LIKE 'demo_%';
-- SELECT 'base_bom',          COUNT(*) FROM base_bom          WHERE bom_code         LIKE 'demo_%';
-- SELECT 'base_route',        COUNT(*) FROM base_route        WHERE route_code       LIKE 'demo_%';
-- SELECT 'base_equipment',    COUNT(*) FROM base_equipment    WHERE equipment_code   LIKE 'demo_%';
-- SELECT 'pro_work_order',    COUNT(*) FROM pro_work_order    WHERE work_order_no    LIKE 'demo_%';
-- SELECT 'pro_work_process',  COUNT(*) FROM pro_work_process  WHERE operator         LIKE 'demo_%';
-- SELECT 'wms_location',      COUNT(*) FROM wms_location      WHERE location_code    LIKE 'demo_%';
-- SELECT 'wms_inventory',     COUNT(*) FROM wms_inventory     WHERE batch_no         LIKE 'demo_%';
-- SELECT 'wms_stock_doc',     COUNT(*) FROM wms_stock_doc     WHERE doc_no           LIKE 'demo_%';
-- SELECT 'qms_inspection_item',COUNT(*) FROM qms_inspection_item WHERE item_name      LIKE 'demo_%';
-- SELECT 'qms_inspection',    COUNT(*) FROM qms_inspection    WHERE inspection_no    LIKE 'demo_%';
-- SELECT 'qms_defect',        COUNT(*) FROM qms_defect        WHERE defect_type      LIKE 'demo_%';
-- SELECT 'andon_alert',       COUNT(*) FROM andon_alert       WHERE alert_no         LIKE 'demo_%';
-- SELECT 'saf_training',      COUNT(*) FROM saf_training      WHERE training_title   LIKE 'demo_%';
-- SELECT 'saf_safety_event',  COUNT(*) FROM saf_safety_event  WHERE title           LIKE 'demo_%';
-- SELECT 'sys_config',        COUNT(*) FROM sys_config        WHERE config_key       LIKE 'demo_%';
-- SELECT 'erp_sync_log',      COUNT(*) FROM erp_sync_log      WHERE biz_id           LIKE 'demo_%';
-- SELECT 'sys_oper_log',      COUNT(*) FROM sys_oper_log      WHERE module           LIKE 'demo_%';
-- SELECT 'eqm_maintenance',   COUNT(*) FROM eqm_maintenance   WHERE remark           LIKE 'demo_%';
-- SELECT 'eqm_repair_order',  COUNT(*) FROM eqm_repair_order  WHERE fault_desc       LIKE 'demo_%';

-- ============================================================================
-- END
-- ============================================================================
