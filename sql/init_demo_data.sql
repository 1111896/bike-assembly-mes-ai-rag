-- ============================================================================
-- Bike Assembly MES — 演示数据脚本
-- File: sql/init_demo_data.sql
-- Version: 2.1
-- Date: 2026-07-15
-- ============================================================================
-- 用途:
--   填充演示用户及各业务表的演示数据，用于前端联调、功能演示和开发测试。
-- ============================================================================
-- 前置条件:
--   必须已执行 sql/init_database.sql（建表 + 角色/菜单/管理员种子数据）
-- ============================================================================
-- 执行命令:
--   mysql -u root -p --default-character-set=utf8mb4 bike_assembly_mes < sql/init_demo_data.sql
-- ============================================================================
-- 演示用户一览（密码均为 123456）:
--   demo_operator1   demo_李工    生产操作员  role_id=3
--   demo_operator2   demo_王工    生产操作员  role_id=3
--   demo_operator3   demo_赵工    生产操作员  role_id=3
--   demo_inspector1  demo_陈质检  质量检验员  role_id=4
--   demo_inspector2  demo_刘质检  质量检验员  role_id=4
--   demo_maintainer1 demo_张维修  维修人员    role_id=5
--   demo_supervisor1 demo_周班长  班组管理员  role_id=6
--   demo_supervisor2 demo_吴班长  班组管理员  role_id=6
--   demo_warehouse1  demo_郑仓管  仓库人员    role_id=7
-- ============================================================================
-- 特性:
--   · 所有演示数据编码/编号均以 demo_ 开头，方便识别和清理
--   · 幂等：可重复执行（先删后插 + 事务）
--   · 不删除/修改 admin 用户及 init_database.sql 中的基础数据
--   · 按外键依赖顺序操作
-- ============================================================================

USE `bike_assembly_mes`;

START TRANSACTION;

-- ============================================================================
-- 0. 清理旧 demo_ 数据（按 FK 依赖逆序）
-- ============================================================================

-- Level 4: 最深依赖
DELETE FROM `qms_defect`        WHERE `defect_type`      LIKE 'demo_%';
DELETE FROM `sys_oper_log`      WHERE `module`           LIKE 'demo_%';

-- Level 3
DELETE FROM `qms_inspection`    WHERE `inspection_no`    LIKE 'demo_%';
DELETE FROM `pro_work_process`  WHERE `work_order_id` IN (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` LIKE 'demo_%');
DELETE FROM `andon_alert`       WHERE `alert_no`         LIKE 'demo_%';
DELETE FROM `eqm_maintenance`   WHERE `remark`           LIKE 'demo_%';
DELETE FROM `eqm_repair_order`  WHERE `fault_desc`       LIKE 'demo_%';
DELETE FROM `wms_inventory`     WHERE `batch_no`         LIKE 'demo_%';

-- Level 2
DELETE FROM `wms_stock_doc`     WHERE `doc_no`           LIKE 'demo_%';
DELETE FROM `pro_work_order`    WHERE `work_order_no`    LIKE 'demo_%';
DELETE FROM `erp_sync_log`      WHERE `biz_id`           LIKE 'demo_%';
DELETE FROM `saf_training`      WHERE `training_title`   LIKE 'demo_%';
DELETE FROM `saf_safety_event`  WHERE `title`            LIKE 'demo_%';

-- Level 1
DELETE FROM `base_bom`          WHERE `bom_code`         LIKE 'demo_%';
DELETE FROM `base_route`        WHERE `route_code`       LIKE 'demo_%';
DELETE FROM `base_equipment`    WHERE `equipment_code`   LIKE 'demo_%';
DELETE FROM `qms_inspection_item` WHERE `item_name`      LIKE 'demo_%';

-- Level 0: 无 FK 依赖的基础表
DELETE FROM `base_process`      WHERE `process_code`     LIKE 'demo_%';
DELETE FROM `base_work_unit`    WHERE `unit_code`        LIKE 'demo_%';
DELETE FROM `base_item`         WHERE `item_code`        LIKE 'demo_%';
DELETE FROM `wms_location`      WHERE `location_code`    LIKE 'demo_%';
DELETE FROM `sys_config`        WHERE `config_key`       LIKE 'demo_%';

-- 演示角色/菜单/用户（清理旧版脚本残留 + 本次演示数据）
DELETE FROM `sys_role_menu`     WHERE `role_id` IN (SELECT `role_id` FROM `sys_role` WHERE `role_key` LIKE 'demo_%');
DELETE FROM `sys_menu`          WHERE `perms`            LIKE 'demo_%';
DELETE FROM `sys_role`          WHERE `role_key`         LIKE 'demo_%';
DELETE FROM `sys_user`          WHERE `username`         LIKE 'demo_%';


-- ============================================================================
-- 1. 演示用户 — sys_user（覆盖所有角色，密码均为 123456）
-- ============================================================================
-- BCrypt hash of "123456": $2a$10$ki4/.FAg.PqBpJPT8idcsOagQwGCCFcgVYxMbysApSVR3Xb0t7j.i

INSERT INTO `sys_user` (`username`, `password`, `nickname`, `phone`, `role_id`, `status`, `create_time`) VALUES
-- 生产操作员（3人 — role_id=3）
('demo_operator1',  '$2a$10$ki4/.FAg.PqBpJPT8idcsOagQwGCCFcgVYxMbysApSVR3Xb0t7j.i', 'demo_李工',   '13800000003', 3, '0', NOW()),
('demo_operator2',  '$2a$10$ki4/.FAg.PqBpJPT8idcsOagQwGCCFcgVYxMbysApSVR3Xb0t7j.i', 'demo_王工',   '13800000004', 3, '0', NOW()),
('demo_operator3',  '$2a$10$ki4/.FAg.PqBpJPT8idcsOagQwGCCFcgVYxMbysApSVR3Xb0t7j.i', 'demo_赵工',   '13800000005', 3, '0', NOW()),
-- 质量检验员（2人 — role_id=4）
('demo_inspector1', '$2a$10$ki4/.FAg.PqBpJPT8idcsOagQwGCCFcgVYxMbysApSVR3Xb0t7j.i', 'demo_陈质检', '13800000006', 4, '0', NOW()),
('demo_inspector2', '$2a$10$ki4/.FAg.PqBpJPT8idcsOagQwGCCFcgVYxMbysApSVR3Xb0t7j.i', 'demo_刘质检', '13800000007', 4, '0', NOW()),
-- 维修人员（1人 — role_id=5）
('demo_maintainer1','$2a$10$ki4/.FAg.PqBpJPT8idcsOagQwGCCFcgVYxMbysApSVR3Xb0t7j.i', 'demo_张维修', '13800000008', 5, '0', NOW()),
-- 班组管理员（2人 — role_id=6）
('demo_supervisor1','$2a$10$ki4/.FAg.PqBpJPT8idcsOagQwGCCFcgVYxMbysApSVR3Xb0t7j.i', 'demo_周班长', '13800000009', 6, '0', NOW()),
('demo_supervisor2','$2a$10$ki4/.FAg.PqBpJPT8idcsOagQwGCCFcgVYxMbysApSVR3Xb0t7j.i', 'demo_吴班长', '13800000010', 6, '0', NOW()),
-- 仓库人员（1人 — role_id=7）
('demo_warehouse1', '$2a$10$ki4/.FAg.PqBpJPT8idcsOagQwGCCFcgVYxMbysApSVR3Xb0t7j.i', 'demo_郑仓管', '13800000011', 7, '0', NOW()),
-- 普通用户（1人 — role_id=2）
('demo_user1',      '$2a$10$ki4/.FAg.PqBpJPT8idcsOagQwGCCFcgVYxMbysApSVR3Xb0t7j.i', 'demo_普通用户','13800000012', 2, '0', NOW())
ON DUPLICATE KEY UPDATE `nickname` = VALUES(`nickname`), `role_id` = VALUES(`role_id`), `status` = VALUES(`status`);

-- 捕获演示用户 ID
SET @uid_op1     = (SELECT `user_id` FROM `sys_user` WHERE `username` = 'demo_operator1');
SET @uid_op2     = (SELECT `user_id` FROM `sys_user` WHERE `username` = 'demo_operator2');
SET @uid_op3     = (SELECT `user_id` FROM `sys_user` WHERE `username` = 'demo_operator3');
SET @uid_insp1   = (SELECT `user_id` FROM `sys_user` WHERE `username` = 'demo_inspector1');
SET @uid_insp2   = (SELECT `user_id` FROM `sys_user` WHERE `username` = 'demo_inspector2');
SET @uid_mnt1    = (SELECT `user_id` FROM `sys_user` WHERE `username` = 'demo_maintainer1');
SET @uid_supv1   = (SELECT `user_id` FROM `sys_user` WHERE `username` = 'demo_supervisor1');
SET @uid_supv2   = (SELECT `user_id` FROM `sys_user` WHERE `username` = 'demo_supervisor2');
SET @uid_wh1     = (SELECT `user_id` FROM `sys_user` WHERE `username` = 'demo_warehouse1');
SET @uid_user1   = (SELECT `user_id` FROM `sys_user` WHERE `username` = 'demo_user1');
SET @uid_admin   = 1;

-- 重置 demo_ 用户的 auto_increment 起点（避免 ID 间隙）
-- (不做强制重置，让 MySQL 自然递增即可)


-- ============================================================================
-- 2. 物料/产品 — base_item（15 条，覆盖 P/S/M/R 四种类型）
-- ============================================================================
INSERT INTO `base_item` (`item_code`, `item_name`, `item_type`, `spec_model`, `unit`, `status`, `create_time`) VALUES
('demo_item_mtb_001',       'demo_山地车整车 X1',       'P', 'MTB-X1-29',    '辆',  '0', NOW()),
('demo_item_rb_001',        'demo_公路车整车 R1',       'P', 'RB-R1-700C',   '辆',  '0', NOW()),
('demo_item_city_001',      'demo_城市通勤车 C1',       'P', 'CT-C1-26',     '辆',  '0', NOW()),
('demo_item_frame_mtb_001', 'demo_山地车车架 A1',       'S', 'FR-MTB-A1',    '个',  '0', NOW()),
('demo_item_frame_rb_001',  'demo_公路车车架 B1',       'S', 'FR-RB-B1',     '个',  '0', NOW()),
('demo_item_wheelset_001',  'demo_轮组总成 PRO',        'S', 'WS-29-PRO',    '套',  '0', NOW()),
('demo_item_fork_001',      'demo_前叉 气叉',           'M', 'FK-AIR-100',   '个',  '0', NOW()),
('demo_item_brake_001',     'demo_碟刹套装 液压',       'M', 'BR-HD-01',     '套',  '0', NOW()),
('demo_item_chain_001',     'demo_链条 11速',           'M', 'CH-11S',       '条',  '0', NOW()),
('demo_item_derailleur_001','demo_变速器 后拨 11速',    'M', 'RD-11S',       '个',  '0', NOW()),
('demo_item_handlebar_001', 'demo_车把 铝合金',         'M', 'HB-AL-720',    '个',  '0', NOW()),
('demo_item_saddle_001',    'demo_坐垫 运动型',         'M', 'SD-SPORT',     '个',  '0', NOW()),
('demo_item_pedal_001',     'demo_脚踏套装',            'M', 'PD-FLAT',      '套',  '0', NOW()),
('demo_item_tire_001',      'demo_外胎 29x2.25',        'R', 'TR-29-225',    '条',  '0', NOW()),
('demo_item_cable_001',     'demo_刹车线 不锈钢',       'R', 'CB-SS',        '根',  '0', NOW());

SET @item_mtb        = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_mtb_001');
SET @item_rb         = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_rb_001');
SET @item_city       = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_city_001');
SET @item_frame_mtb  = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_frame_mtb_001');
SET @item_frame_rb   = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_frame_rb_001');
SET @item_wheelset   = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_wheelset_001');
SET @item_fork       = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_fork_001');
SET @item_brake      = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_brake_001');
SET @item_chain      = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_chain_001');
SET @item_derailleur = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_derailleur_001');
SET @item_handlebar  = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_handlebar_001');
SET @item_saddle     = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_saddle_001');
SET @item_pedal      = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_pedal_001');
SET @item_tire       = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_tire_001');
SET @item_cable      = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'demo_item_cable_001');


-- ============================================================================
-- 3. 生产单元 — base_work_unit（8 条，覆盖 D/W/L/S 四种类型）
-- ============================================================================
INSERT INTO `base_work_unit` (`parent_id`, `unit_code`, `unit_name`, `unit_type`, `leader`, `status`, `create_time`) VALUES
(0, 'demo_unit_assy_dept',  'demo_组装部',        'D', 'demo_周班长', '0', NOW()),
(0, 'demo_unit_quality_dept','demo_质量部',        'D', 'demo_吴班长', '0', NOW()),
(0, 'demo_unit_workshop_a', 'demo_一车间',         'W', 'demo_周班长', '0', NOW()),
(0, 'demo_unit_workshop_b', 'demo_二车间',         'W', 'demo_吴班长', '0', NOW()),
(0, 'demo_unit_line_frame', 'demo_车架装配线',     'L', 'demo_李工',   '0', NOW()),
(0, 'demo_unit_line_wheel', 'demo_轮组装配线',     'L', 'demo_王工',   '0', NOW()),
(0, 'demo_unit_line_final', 'demo_总装线',         'L', 'demo_赵工',   '0', NOW()),
(0, 'demo_unit_station_qc', 'demo_终检工位',       'S', 'demo_陈质检', '0', NOW());

SET @unit_assy_dept   = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'demo_unit_assy_dept');
SET @unit_quality_dept= (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'demo_unit_quality_dept');
SET @unit_workshop_a  = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'demo_unit_workshop_a');
SET @unit_workshop_b  = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'demo_unit_workshop_b');
SET @unit_line_frame  = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'demo_unit_line_frame');
SET @unit_line_wheel  = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'demo_unit_line_wheel');
SET @unit_line_final  = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'demo_unit_line_final');
SET @unit_station_qc  = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'demo_unit_station_qc');


-- ============================================================================
-- 4. 工序 — base_process（10 条）
-- ============================================================================
INSERT INTO `base_process` (`process_code`, `process_name`, `standard_minutes`, `status`, `create_time`) VALUES
('demo_proc_frame_prep',    'demo_车架预装',       30, '0', NOW()),
('demo_proc_fork_install',  'demo_前叉安装',       15, '0', NOW()),
('demo_proc_wheel_build',   'demo_轮组编圈',       25, '0', NOW()),
('demo_proc_brake_install', 'demo_刹车系统安装',   25, '0', NOW()),
('demo_proc_transmission',  'demo_传动系统安装',   30, '0', NOW()),
('demo_proc_cockpit',       'demo_操控组件安装',   20, '0', NOW()),
('demo_proc_gear_tune',     'demo_变速调试',       15, '0', NOW()),
('demo_proc_elec_check',    'demo_电气功能检查',   10, '0', NOW()),
('demo_proc_final_qc',      'demo_整车终检',       20, '0', NOW()),
('demo_proc_pack',          'demo_包装入库',       15, '0', NOW());

SET @proc_frame_prep    = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'demo_proc_frame_prep');
SET @proc_fork_install  = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'demo_proc_fork_install');
SET @proc_wheel_build   = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'demo_proc_wheel_build');
SET @proc_brake_install = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'demo_proc_brake_install');
SET @proc_transmission  = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'demo_proc_transmission');
SET @proc_cockpit       = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'demo_proc_cockpit');
SET @proc_gear_tune     = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'demo_proc_gear_tune');
SET @proc_elec_check    = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'demo_proc_elec_check');
SET @proc_final_qc      = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'demo_proc_final_qc');
SET @proc_pack          = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'demo_proc_pack');


-- ============================================================================
-- 5. 仓储位置 — wms_location（8 条，覆盖 W/A/L 三种类型）
-- ============================================================================
INSERT INTO `wms_location` (`parent_id`, `location_code`, `location_name`, `location_type`, `status`, `create_time`) VALUES
(0, 'demo_loc_wh_raw',      'demo_原材料仓',       'W', '0', NOW()),
(0, 'demo_loc_wh_semi',     'demo_半成品仓',       'W', '0', NOW()),
(0, 'demo_loc_wh_fin',      'demo_成品仓',         'W', '0', NOW()),
(0, 'demo_loc_area_frame',  'demo_A区-车架物料',   'A', '0', NOW()),
(0, 'demo_loc_area_drive',  'demo_B区-传动配件',   'A', '0', NOW()),
(0, 'demo_loc_area_ctrl',   'demo_C区-操控配件',   'A', '0', NOW()),
(0, 'demo_loc_slot_a01',    'demo_A01货位',        'L', '0', NOW()),
(0, 'demo_loc_slot_b01',    'demo_B01货位',        'L', '0', NOW());

SET @loc_raw     = (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'demo_loc_wh_raw');
SET @loc_semi    = (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'demo_loc_wh_semi');
SET @loc_fin     = (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'demo_loc_wh_fin');
SET @loc_area_a  = (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'demo_loc_area_frame');
SET @loc_area_b  = (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'demo_loc_area_drive');
SET @loc_area_c  = (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'demo_loc_area_ctrl');
SET @loc_slot_a01= (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'demo_loc_slot_a01');
SET @loc_slot_b01= (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'demo_loc_slot_b01');


-- ============================================================================
-- 6. BOM — base_bom（3 条）
-- ============================================================================
INSERT INTO `base_bom` (`item_id`, `bom_code`, `version`, `details_json`, `status`, `create_time`) VALUES
(@item_mtb, 'demo_bom_mtb_001', 'V1.0',
 JSON_ARRAY(
   JSON_OBJECT('item_code','demo_item_frame_mtb_001', 'item_name','demo_山地车车架 A1',    'qty',1,'unit','个'),
   JSON_OBJECT('item_code','demo_item_fork_001',      'item_name','demo_前叉 气叉',        'qty',1,'unit','个'),
   JSON_OBJECT('item_code','demo_item_wheelset_001',  'item_name','demo_轮组总成 PRO',     'qty',1,'unit','套'),
   JSON_OBJECT('item_code','demo_item_brake_001',     'item_name','demo_碟刹套装 液压',    'qty',1,'unit','套'),
   JSON_OBJECT('item_code','demo_item_chain_001',     'item_name','demo_链条 11速',        'qty',1,'unit','条'),
   JSON_OBJECT('item_code','demo_item_derailleur_001','item_name','demo_变速器 后拨 11速', 'qty',1,'unit','个'),
   JSON_OBJECT('item_code','demo_item_handlebar_001', 'item_name','demo_车把 铝合金',      'qty',1,'unit','个'),
   JSON_OBJECT('item_code','demo_item_saddle_001',    'item_name','demo_坐垫 运动型',      'qty',1,'unit','个'),
   JSON_OBJECT('item_code','demo_item_pedal_001',     'item_name','demo_脚踏套装',         'qty',1,'unit','套'),
   JSON_OBJECT('item_code','demo_item_tire_001',      'item_name','demo_外胎 29x2.25',     'qty',2,'unit','条'),
   JSON_OBJECT('item_code','demo_item_cable_001',     'item_name','demo_刹车线 不锈钢',    'qty',2,'unit','根')
 ), '0', NOW()),
(@item_rb, 'demo_bom_rb_001', 'V1.0',
 JSON_ARRAY(
   JSON_OBJECT('item_code','demo_item_frame_rb_001',  'item_name','demo_公路车车架 B1',    'qty',1,'unit','个'),
   JSON_OBJECT('item_code','demo_item_fork_001',      'item_name','demo_前叉 气叉',        'qty',1,'unit','个'),
   JSON_OBJECT('item_code','demo_item_wheelset_001',  'item_name','demo_轮组总成 PRO',     'qty',1,'unit','套'),
   JSON_OBJECT('item_code','demo_item_brake_001',     'item_name','demo_碟刹套装 液压',    'qty',1,'unit','套'),
   JSON_OBJECT('item_code','demo_item_chain_001',     'item_name','demo_链条 11速',        'qty',1,'unit','条'),
   JSON_OBJECT('item_code','demo_item_derailleur_001','item_name','demo_变速器 后拨 11速', 'qty',1,'unit','个'),
   JSON_OBJECT('item_code','demo_item_saddle_001',    'item_name','demo_坐垫 运动型',      'qty',1,'unit','个')
 ), '0', NOW()),
(@item_city, 'demo_bom_city_001', 'V1.0',
 JSON_ARRAY(
   JSON_OBJECT('item_code','demo_item_frame_mtb_001', 'item_name','demo_山地车车架 A1',    'qty',1,'unit','个'),
   JSON_OBJECT('item_code','demo_item_fork_001',      'item_name','demo_前叉 气叉',        'qty',1,'unit','个'),
   JSON_OBJECT('item_code','demo_item_wheelset_001',  'item_name','demo_轮组总成 PRO',     'qty',1,'unit','套'),
   JSON_OBJECT('item_code','demo_item_brake_001',     'item_name','demo_碟刹套装 液压',    'qty',1,'unit','套'),
   JSON_OBJECT('item_code','demo_item_chain_001',     'item_name','demo_链条 11速',        'qty',1,'unit','条')
 ), '0', NOW());

SET @bom_mtb   = (SELECT `bom_id` FROM `base_bom` WHERE `bom_code` = 'demo_bom_mtb_001');
SET @bom_rb    = (SELECT `bom_id` FROM `base_bom` WHERE `bom_code` = 'demo_bom_rb_001');
SET @bom_city  = (SELECT `bom_id` FROM `base_bom` WHERE `bom_code` = 'demo_bom_city_001');


-- ============================================================================
-- 7. 工艺路线 — base_route（3 条）
-- ============================================================================
INSERT INTO `base_route` (`item_id`, `route_code`, `version`, `steps_json`, `status`, `create_time`) VALUES
(@item_mtb, 'demo_route_mtb_001', 'V1.0',
 JSON_ARRAY(
   JSON_OBJECT('seq',1,'process_code','demo_proc_frame_prep',   'process_name','demo_车架预装',      'standard_minutes',30),
   JSON_OBJECT('seq',2,'process_code','demo_proc_fork_install', 'process_name','demo_前叉安装',      'standard_minutes',15),
   JSON_OBJECT('seq',3,'process_code','demo_proc_wheel_build',  'process_name','demo_轮组编圈',      'standard_minutes',25),
   JSON_OBJECT('seq',4,'process_code','demo_proc_brake_install','process_name','demo_刹车系统安装',  'standard_minutes',25),
   JSON_OBJECT('seq',5,'process_code','demo_proc_transmission', 'process_name','demo_传动系统安装',  'standard_minutes',30),
   JSON_OBJECT('seq',6,'process_code','demo_proc_elec_check',   'process_name','demo_电气功能检查',  'standard_minutes',10),
   JSON_OBJECT('seq',7,'process_code','demo_proc_final_qc',     'process_name','demo_整车终检',      'standard_minutes',20),
   JSON_OBJECT('seq',8,'process_code','demo_proc_pack',         'process_name','demo_包装入库',      'standard_minutes',15)
 ), '0', NOW()),
(@item_rb, 'demo_route_rb_001', 'V1.0',
 JSON_ARRAY(
   JSON_OBJECT('seq',1,'process_code','demo_proc_frame_prep',   'process_name','demo_车架预装',      'standard_minutes',25),
   JSON_OBJECT('seq',2,'process_code','demo_proc_fork_install', 'process_name','demo_前叉安装',      'standard_minutes',10),
   JSON_OBJECT('seq',3,'process_code','demo_proc_wheel_build',  'process_name','demo_轮组编圈',      'standard_minutes',20),
   JSON_OBJECT('seq',4,'process_code','demo_proc_brake_install','process_name','demo_刹车系统安装',  'standard_minutes',20),
   JSON_OBJECT('seq',5,'process_code','demo_proc_transmission', 'process_name','demo_传动系统安装',  'standard_minutes',25),
   JSON_OBJECT('seq',6,'process_code','demo_proc_gear_tune',    'process_name','demo_变速调试',      'standard_minutes',15),
   JSON_OBJECT('seq',7,'process_code','demo_proc_final_qc',     'process_name','demo_整车终检',      'standard_minutes',20)
 ), '0', NOW()),
(@item_city, 'demo_route_city_001', 'V1.0',
 JSON_ARRAY(
   JSON_OBJECT('seq',1,'process_code','demo_proc_frame_prep',   'process_name','demo_车架预装',      'standard_minutes',30),
   JSON_OBJECT('seq',2,'process_code','demo_proc_fork_install', 'process_name','demo_前叉安装',      'standard_minutes',15),
   JSON_OBJECT('seq',3,'process_code','demo_proc_brake_install','process_name','demo_刹车系统安装',  'standard_minutes',25),
   JSON_OBJECT('seq',4,'process_code','demo_proc_transmission', 'process_name','demo_传动系统安装',  'standard_minutes',30),
   JSON_OBJECT('seq',5,'process_code','demo_proc_elec_check',   'process_name','demo_电气功能检查',  'standard_minutes',10),
   JSON_OBJECT('seq',6,'process_code','demo_proc_final_qc',     'process_name','demo_整车终检',      'standard_minutes',20),
   JSON_OBJECT('seq',7,'process_code','demo_proc_pack',         'process_name','demo_包装入库',      'standard_minutes',15)
 ), '0', NOW());

SET @route_mtb   = (SELECT `route_id` FROM `base_route` WHERE `route_code` = 'demo_route_mtb_001');
SET @route_rb    = (SELECT `route_id` FROM `base_route` WHERE `route_code` = 'demo_route_rb_001');
SET @route_city  = (SELECT `route_id` FROM `base_route` WHERE `route_code` = 'demo_route_city_001');


-- ============================================================================
-- 8. 设备台账 — base_equipment（10 条，覆盖 0=正常/1=停用）
-- ============================================================================
INSERT INTO `base_equipment` (`equipment_code`, `equipment_name`, `unit_id`, `model`, `status`, `create_time`) VALUES
('demo_equip_torque_001',       'demo_扭矩扳手 TQ-200',        @unit_line_frame,  'TQ-200',        '0', NOW()),
('demo_equip_pneumatic_001',    'demo_气动扳手 PN-500',        @unit_line_final,  'PN-500',        '0', NOW()),
('demo_equip_wheel_stand_001',  'demo_轮组校正台 WS-TS-100',   @unit_line_wheel,  'WS-TS-100',     '0', NOW()),
('demo_equip_brake_tester_001', 'demo_制动测试台 BT-200',      @unit_station_qc,  'BT-200',        '0', NOW()),
('demo_equip_bike_tester_001',  'demo_整车检测台 BI-TEST-01',  @unit_station_qc,  'BI-TEST-01',    '0', NOW()),
('demo_equip_lift_001',         'demo_装配升降台 LIFT-300',    @unit_line_final,  'LIFT-300',      '0', NOW()),
('demo_equip_packer_001',       'demo_自动包装机 PK-AUTO-01',  @unit_line_final,  'PK-AUTO-01',    '0', NOW()),
('demo_equip_alignment_001',    'demo_车架校正工具 AL-TOOL-01', @unit_line_frame, 'AL-TOOL-01',    '0', NOW()),
('demo_equip_weld_001',         'demo_氩弧焊机 TIG-300',       @unit_line_frame,  'TIG-300',       '0', NOW()),
('demo_equip_old_press_001',    'demo_旧款压机(停用)',         @unit_line_frame,  'OP-100',        '1', NOW());

SET @equip_torque       = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'demo_equip_torque_001');
SET @equip_pneumatic    = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'demo_equip_pneumatic_001');
SET @equip_wheel_stand  = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'demo_equip_wheel_stand_001');
SET @equip_brake_tester = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'demo_equip_brake_tester_001');
SET @equip_bike_tester  = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'demo_equip_bike_tester_001');
SET @equip_lift         = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'demo_equip_lift_001');
SET @equip_packer       = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'demo_equip_packer_001');
SET @equip_alignment    = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'demo_equip_alignment_001');
SET @equip_weld         = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'demo_equip_weld_001');


-- ============================================================================
-- 9. 生产工单 — pro_work_order（8 条，覆盖 0/1/2/3 四种状态）
-- ============================================================================
-- assignee_user_id → 使用 demo_operator1 (@uid_op1)
INSERT INTO `pro_work_order` (`work_order_no`, `order_no`, `item_id`, `plan_qty`, `unit`, `plan_start_time`, `plan_end_time`, `work_unit_id`, `route_id`, `assignee_user_id`, `status`, `create_time`) VALUES
('demo_wo_001', 'demo_order_001', @item_mtb,  10, '辆', DATE_ADD(NOW(), INTERVAL 1 DAY),  DATE_ADD(NOW(), INTERVAL 10 DAY), @unit_line_final, @route_mtb,  @uid_op1, '0', NOW()),
('demo_wo_002', 'demo_order_002', @item_rb,    5, '辆', DATE_ADD(NOW(), INTERVAL 2 DAY),  DATE_ADD(NOW(), INTERVAL 12 DAY), @unit_line_final, @route_rb,   @uid_op2, '0', NOW()),
('demo_wo_003', 'demo_order_003', @item_mtb,  12, '辆', DATE_SUB(NOW(), INTERVAL 5 DAY),  DATE_ADD(NOW(), INTERVAL 5 DAY),  @unit_line_final, @route_mtb,  @uid_op1, '1', DATE_SUB(NOW(), INTERVAL 5 DAY)),
('demo_wo_004', 'demo_order_004', @item_rb,    3, '辆', DATE_SUB(NOW(), INTERVAL 3 DAY),  DATE_ADD(NOW(), INTERVAL 7 DAY),  @unit_line_final, @route_rb,   @uid_op2, '1', DATE_SUB(NOW(), INTERVAL 3 DAY)),
('demo_wo_005', 'demo_order_005', @item_city,  6, '辆', DATE_SUB(NOW(), INTERVAL 1 DAY),  DATE_ADD(NOW(), INTERVAL 9 DAY),  @unit_line_final, @route_city, @uid_op3, '1', DATE_SUB(NOW(), INTERVAL 1 DAY)),
('demo_wo_006', 'demo_order_006', @item_mtb,   8, '辆', DATE_SUB(NOW(), INTERVAL 15 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY),  @unit_line_final, @route_mtb,  @uid_op1, '2', DATE_SUB(NOW(), INTERVAL 15 DAY)),
('demo_wo_007', 'demo_order_007', @item_rb,    4, '辆', DATE_SUB(NOW(), INTERVAL 12 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY),  @unit_line_final, @route_rb,   @uid_op2, '2', DATE_SUB(NOW(), INTERVAL 12 DAY)),
('demo_wo_008', 'demo_order_008', @item_city,  2, '辆', DATE_SUB(NOW(), INTERVAL 30 DAY), DATE_SUB(NOW(), INTERVAL 20 DAY), @unit_line_final, @route_city, @uid_op3, '3', DATE_SUB(NOW(), INTERVAL 30 DAY));

SET @wo_001 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'demo_wo_001');
SET @wo_002 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'demo_wo_002');
SET @wo_003 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'demo_wo_003');
SET @wo_004 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'demo_wo_004');
SET @wo_005 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'demo_wo_005');
SET @wo_006 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'demo_wo_006');
SET @wo_007 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'demo_wo_007');
SET @wo_008 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'demo_wo_008');


-- ============================================================================
-- 10. 工序流转 — pro_work_process（覆盖 0/1/2 三种状态 + P/F/N 质检结果）
-- ============================================================================
-- operator_user_id → @uid_op1=李工, @uid_op2=王工, @uid_op3=赵工
INSERT INTO `pro_work_process` (`work_order_id`, `process_id`, `equipment_id`, `operator`, `operator_user_id`, `start_time`, `end_time`, `report_qty`, `qc_result`, `status`, `create_time`) VALUES
-- ===== 工单6(已完成): 完整8道工序流转 =====
(@wo_006, @proc_frame_prep,    @equip_alignment,    'demo_李工', @uid_op1, DATE_SUB(NOW(), INTERVAL 14 DAY), DATE_SUB(NOW(), INTERVAL 14 DAY), 8, 'P', '2', DATE_SUB(NOW(), INTERVAL 14 DAY)),
(@wo_006, @proc_fork_install,  @equip_torque,       'demo_李工', @uid_op1, DATE_SUB(NOW(), INTERVAL 13 DAY), DATE_SUB(NOW(), INTERVAL 13 DAY), 8, 'P', '2', DATE_SUB(NOW(), INTERVAL 13 DAY)),
(@wo_006, @proc_wheel_build,   @equip_wheel_stand,  'demo_王工', @uid_op2, DATE_SUB(NOW(), INTERVAL 12 DAY), DATE_SUB(NOW(), INTERVAL 12 DAY), 8, 'P', '2', DATE_SUB(NOW(), INTERVAL 12 DAY)),
(@wo_006, @proc_brake_install, @equip_brake_tester, 'demo_王工', @uid_op2, DATE_SUB(NOW(), INTERVAL 11 DAY), DATE_SUB(NOW(), INTERVAL 11 DAY), 8, 'P', '2', DATE_SUB(NOW(), INTERVAL 11 DAY)),
(@wo_006, @proc_transmission,  @equip_torque,       'demo_赵工', @uid_op3, DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY), 8, 'P', '2', DATE_SUB(NOW(), INTERVAL 10 DAY)),
(@wo_006, @proc_cockpit,       @equip_pneumatic,    'demo_赵工', @uid_op3, DATE_SUB(NOW(), INTERVAL 9 DAY),  DATE_SUB(NOW(), INTERVAL 9 DAY),  8, 'P', '2', DATE_SUB(NOW(), INTERVAL 9 DAY)),
(@wo_006, @proc_elec_check,    @equip_bike_tester,  'demo_赵工', @uid_op3, DATE_SUB(NOW(), INTERVAL 8 DAY),  DATE_SUB(NOW(), INTERVAL 8 DAY),  8, 'P', '2', DATE_SUB(NOW(), INTERVAL 8 DAY)),
(@wo_006, @proc_final_qc,      @equip_bike_tester,  'demo_赵工', @uid_op3, DATE_SUB(NOW(), INTERVAL 7 DAY),  DATE_SUB(NOW(), INTERVAL 7 DAY),  8, 'P', '2', DATE_SUB(NOW(), INTERVAL 7 DAY)),

-- ===== 工单3(生产中): 部分完成+进行中+待加工 =====
(@wo_003, @proc_frame_prep,    @equip_alignment,    'demo_李工', @uid_op1, DATE_SUB(NOW(), INTERVAL 4 DAY),  DATE_SUB(NOW(), INTERVAL 4 DAY),  12, 'P', '2', DATE_SUB(NOW(), INTERVAL 4 DAY)),
(@wo_003, @proc_fork_install,  @equip_torque,       'demo_李工', @uid_op1, DATE_SUB(NOW(), INTERVAL 3 DAY),  DATE_SUB(NOW(), INTERVAL 3 DAY),  12, 'P', '2', DATE_SUB(NOW(), INTERVAL 3 DAY)),
(@wo_003, @proc_wheel_build,   @equip_wheel_stand,  'demo_王工', @uid_op2, DATE_SUB(NOW(), INTERVAL 2 DAY),  NULL,                             8,  'N', '1', DATE_SUB(NOW(), INTERVAL 2 DAY)),
(@wo_003, @proc_brake_install, NULL,                 NULL,       NULL,      NULL,                               NULL,                             0,  'N', '0', DATE_SUB(NOW(), INTERVAL 2 DAY)),

-- ===== 工单4(生产中): 含不合格质检 =====
(@wo_004, @proc_frame_prep,    @equip_alignment,    'demo_王工', @uid_op2, DATE_SUB(NOW(), INTERVAL 2 DAY),  DATE_SUB(NOW(), INTERVAL 2 DAY),  3, 'F', '2', DATE_SUB(NOW(), INTERVAL 2 DAY)),
(@wo_004, @proc_fork_install,  @equip_torque,       'demo_王工', @uid_op2, DATE_SUB(NOW(), INTERVAL 1 DAY),  NULL,                             2,  'N', '1', DATE_SUB(NOW(), INTERVAL 1 DAY)),

-- ===== 工单5(生产中): 刚开工 =====
(@wo_005, @proc_frame_prep,    @equip_alignment,    'demo_赵工', @uid_op3, NOW(),                             NULL,                             0,  'N', '1', NOW()),

-- ===== 工单7(已完成): 部分工序 =====
(@wo_007, @proc_frame_prep,    @equip_alignment,    'demo_李工', @uid_op1, DATE_SUB(NOW(), INTERVAL 11 DAY), DATE_SUB(NOW(), INTERVAL 11 DAY), 4, 'P', '2', DATE_SUB(NOW(), INTERVAL 11 DAY)),
(@wo_007, @proc_fork_install,  @equip_torque,       'demo_李工', @uid_op1, DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY), 4, 'P', '2', DATE_SUB(NOW(), INTERVAL 10 DAY)),
(@wo_007, @proc_wheel_build,   @equip_wheel_stand,  'demo_王工', @uid_op2, DATE_SUB(NOW(), INTERVAL 9 DAY),  DATE_SUB(NOW(), INTERVAL 9 DAY),  4, 'P', '2', DATE_SUB(NOW(), INTERVAL 9 DAY));


-- ============================================================================
-- 11. 库存 — wms_inventory（12 条）
-- ============================================================================
INSERT INTO `wms_inventory` (`item_id`, `location_id`, `qty`, `locked_qty`, `batch_no`, `update_time`) VALUES
(@item_frame_mtb,  @loc_raw,     50,  0,  'demo_batch_001', NOW()),
(@item_frame_rb,   @loc_raw,     30,  0,  'demo_batch_001', NOW()),
(@item_fork,       @loc_area_a,  80,  5,  'demo_batch_002', NOW()),
(@item_wheelset,   @loc_area_a,  40,  2,  'demo_batch_002', NOW()),
(@item_brake,      @loc_area_b,  60,  0,  'demo_batch_003', NOW()),
(@item_chain,      @loc_area_b, 100,  0,  'demo_batch_003', NOW()),
(@item_derailleur, @loc_area_b,  45,  3,  'demo_batch_004', NOW()),
(@item_handlebar,  @loc_area_c,  70,  0,  'demo_batch_004', NOW()),
(@item_saddle,     @loc_area_c,  55,  0,  'demo_batch_005', NOW()),
(@item_tire,       @loc_raw,    120, 10,  'demo_batch_005', NOW()),
(@item_mtb,        @loc_fin,      5,  0,  'demo_batch_006', NOW()),
(@item_rb,         @loc_fin,      3,  0,  'demo_batch_006', NOW());


-- ============================================================================
-- 12. 库存单据 — wms_stock_doc（5 条，覆盖 I/O/T 三种类型）
-- ============================================================================
INSERT INTO `wms_stock_doc` (`doc_no`, `doc_type`, `related_order_no`, `status`, `details_json`, `create_time`) VALUES
('demo_doc_in_001', 'I', 'demo_po_001', '2',
 JSON_ARRAY(
   JSON_OBJECT('item_code','demo_item_frame_mtb_001','item_name','demo_山地车车架 A1','qty',20,'location_code','demo_loc_wh_raw'),
   JSON_OBJECT('item_code','demo_item_fork_001',     'item_name','demo_前叉 气叉',    'qty',30,'location_code','demo_loc_area_frame')
 ), DATE_SUB(NOW(), INTERVAL 7 DAY)),
('demo_doc_in_002', 'I', 'demo_po_002', '1',
 JSON_ARRAY(
   JSON_OBJECT('item_code','demo_item_brake_001','item_name','demo_碟刹套装 液压','qty',20,'location_code','demo_loc_area_drive'),
   JSON_OBJECT('item_code','demo_item_chain_001','item_name','demo_链条 11速',    'qty',50,'location_code','demo_loc_area_drive')
 ), DATE_SUB(NOW(), INTERVAL 5 DAY)),
('demo_doc_out_003', 'O', 'demo_wo_003', '2',
 JSON_ARRAY(
   JSON_OBJECT('item_code','demo_item_frame_mtb_001','item_name','demo_山地车车架 A1','qty',10,'location_code','demo_loc_wh_raw'),
   JSON_OBJECT('item_code','demo_item_fork_001',     'item_name','demo_前叉 气叉',    'qty',10,'location_code','demo_loc_area_frame')
 ), DATE_SUB(NOW(), INTERVAL 4 DAY)),
('demo_doc_trans_004', 'T', NULL, '2',
 JSON_ARRAY(
   JSON_OBJECT('item_code','demo_item_tire_001','item_name','demo_外胎 29x2.25','qty',40,'location_code_from','demo_loc_wh_raw','location_code_to','demo_loc_area_ctrl')
 ), DATE_SUB(NOW(), INTERVAL 3 DAY)),
('demo_doc_out_005', 'O', 'demo_wo_004', '1',
 JSON_ARRAY(
   JSON_OBJECT('item_code','demo_item_wheelset_001','item_name','demo_轮组总成 PRO','qty',5,'location_code','demo_loc_area_frame')
 ), DATE_SUB(NOW(), INTERVAL 1 DAY));


-- ============================================================================
-- 13. 质检项标准 — qms_inspection_item（8 条）
-- ============================================================================
INSERT INTO `qms_inspection_item` (`process_id`, `item_name`, `standard`, `check_method`, `status`, `create_time`) VALUES
(@proc_frame_prep,    'demo_车架外观检查',     'demo_无裂纹、无变形、焊接饱满',              '目视',       '0', NOW()),
(@proc_fork_install,  'demo_前叉安装扭矩',     'demo_扭矩 25±2 N·m',                        '扭矩扳手',   '0', NOW()),
(@proc_wheel_build,   'demo_轮组偏摆检查',     'demo_径向跳动 ≤0.5mm，轴向跳动 ≤0.5mm',      '偏摆仪',     '0', NOW()),
(@proc_brake_install, 'demo_刹车制动力测试',   'demo_前后制动力均 ≥200N',                    '制动测试台', '0', NOW()),
(@proc_transmission,  'demo_变速准确性检查',   'demo_各档位变速顺畅、无异响',                '手动测试',   '0', NOW()),
(@proc_elec_check,    'demo_电气功能检查',     'demo_灯光、喇叭、仪表功能正常',              '功能测试',   '0', NOW()),
(@proc_final_qc,      'demo_整车路试检查',     'demo_骑乘无异响、刹车灵敏、转向灵活',        '路试',       '0', NOW()),
(@proc_pack,          'demo_包装完整性检查',   'demo_附件齐全、标签正确、包装完好',          '目视',       '0', NOW());


-- ============================================================================
-- 14. 质检单 — qms_inspection（6 条，覆盖 P/F 两种结果）
-- ============================================================================
-- inspector_user_id → @uid_insp1=陈质检, @uid_insp2=刘质检
INSERT INTO `qms_inspection` (`inspection_no`, `work_order_id`, `process_id`, `result`, `details_json`, `inspector`, `inspector_user_id`, `inspection_time`, `status`) VALUES
('demo_qc_001', @wo_006, @proc_frame_prep, 'P',
 JSON_ARRAY(
   JSON_OBJECT('item_name','demo_车架外观检查','standard','demo_无裂纹、无变形、焊接饱满','result','P','actual','demo_外观完好，焊接均匀')
 ), 'demo_陈质检', @uid_insp1, DATE_SUB(NOW(), INTERVAL 14 DAY), '1'),
('demo_qc_002', @wo_006, @proc_fork_install, 'P',
 JSON_ARRAY(
   JSON_OBJECT('item_name','demo_前叉安装扭矩','standard','demo_扭矩 25±2 N·m','result','P','actual','demo_26.1 N·m')
 ), 'demo_陈质检', @uid_insp1, DATE_SUB(NOW(), INTERVAL 13 DAY), '1'),
('demo_qc_003', @wo_006, @proc_wheel_build, 'F',
 JSON_ARRAY(
   JSON_OBJECT('item_name','demo_轮组偏摆检查','standard','demo_径向跳动 ≤0.5mm','result','F','actual','demo_前轮径向跳动 0.8mm，超差')
 ), 'demo_刘质检', @uid_insp2, DATE_SUB(NOW(), INTERVAL 12 DAY), '1'),
('demo_qc_004', @wo_007, @proc_frame_prep, 'P',
 JSON_ARRAY(
   JSON_OBJECT('item_name','demo_车架外观检查','standard','demo_无裂纹、无变形、焊接饱满','result','P','actual','demo_外观完好')
 ), 'demo_陈质检', @uid_insp1, DATE_SUB(NOW(), INTERVAL 11 DAY), '1'),
('demo_qc_005', @wo_003, @proc_frame_prep, 'P',
 JSON_ARRAY(
   JSON_OBJECT('item_name','demo_车架外观检查','standard','demo_无裂纹、无变形、焊接饱满','result','P','actual','demo_外观完好，焊接均匀')
 ), 'demo_刘质检', @uid_insp2, DATE_SUB(NOW(), INTERVAL 4 DAY), '1'),
('demo_qc_006', @wo_004, @proc_frame_prep, 'F',
 JSON_ARRAY(
   JSON_OBJECT('item_name','demo_车架外观检查','standard','demo_无裂纹、无变形、焊接饱满','result','F','actual','demo_焊缝存在气孔缺陷')
 ), 'demo_陈质检', @uid_insp1, DATE_SUB(NOW(), INTERVAL 2 DAY), '1');

SET @qc_003 = (SELECT `inspection_id` FROM `qms_inspection` WHERE `inspection_no` = 'demo_qc_003');
SET @qc_006 = (SELECT `inspection_id` FROM `qms_inspection` WHERE `inspection_no` = 'demo_qc_006');


-- ============================================================================
-- 15. 不合格品 — qms_defect（4 条，覆盖 0/1/2 三种处理状态）
-- ============================================================================
INSERT INTO `qms_defect` (`inspection_id`, `work_order_id`, `process_id`, `defect_type`, `qty`, `handle_result`, `status`, `create_time`) VALUES
(@qc_003, @wo_006, @proc_wheel_build,   'demo_轮组偏摆超差',   1, 'demo_返工调校后复检合格',     '2', DATE_SUB(NOW(), INTERVAL 12 DAY)),
(@qc_006, @wo_004, @proc_frame_prep,    'demo_焊缝气孔',       1, 'demo_补焊后探伤复检合格',     '2', DATE_SUB(NOW(), INTERVAL 2 DAY)),
(NULL,    @wo_003, @proc_brake_install, 'demo_刹车片异响',     1, 'demo_更换刹车片后异响消除',   '2', DATE_SUB(NOW(), INTERVAL 1 DAY)),
(NULL,    @wo_005, @proc_frame_prep,    'demo_表面划痕',       1, NULL,                           '0', NOW());


-- ============================================================================
-- 16. 安灯告警 — andon_alert（6 条，覆盖 1/2/3 三种等级 + 0/1/2 三种状态）
-- ============================================================================
-- reporter_user_id → @uid_op1(产线工人), handler_user_id → @uid_mnt1(维修工)
INSERT INTO `andon_alert` (`alert_no`, `work_order_id`, `unit_id`, `equipment_id`, `alert_type`, `alert_level`, `reporter_user_id`, `handler_user_id`, `status`, `create_time`, `handle_time`) VALUES
('demo_andon_001', @wo_006, @unit_line_wheel, @equip_wheel_stand,  'demo_设备异常',     '1', @uid_op2,   @uid_mnt1, '2', DATE_SUB(NOW(), INTERVAL 12 DAY), DATE_SUB(NOW(), INTERVAL 12 DAY)),
('demo_andon_002', @wo_003, @unit_line_final, @equip_pneumatic,    'demo_工具故障',     '1', @uid_op1,   @uid_mnt1, '2', DATE_SUB(NOW(), INTERVAL 4 DAY),  DATE_SUB(NOW(), INTERVAL 4 DAY)),
('demo_andon_003', @wo_007, @unit_line_frame, @equip_weld,         'demo_焊接异常',     '2', @uid_op3,   @uid_mnt1, '2', DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY)),
('demo_andon_004', @wo_003, @unit_line_final, @equip_lift,         'demo_设备停机',     '2', @uid_op1,   @uid_mnt1, '1', DATE_SUB(NOW(), INTERVAL 1 DAY),  NULL),
('demo_andon_005', NULL,    @unit_line_frame, @equip_alignment,    'demo_物料短缺',     '1', @uid_op2,   NULL,      '0', DATE_SUB(NOW(), INTERVAL 2 HOUR), NULL),
('demo_andon_006', @wo_004, @unit_station_qc, @equip_brake_tester, 'demo_质检异常',     '3', @uid_insp1, @uid_mnt1, '1', NOW(),                              NULL);


-- ============================================================================
-- 17. 设备保养 — eqm_maintenance（5 条，覆盖 P/R/E 三种类型）
-- ============================================================================
INSERT INTO `eqm_maintenance` (`equipment_id`, `maintenance_type`, `plan_time`, `finish_time`, `responsible_user`, `status`, `remark`) VALUES
(@equip_torque,       'R', DATE_SUB(NOW(), INTERVAL 14 DAY), DATE_SUB(NOW(), INTERVAL 14 DAY), 'demo_张维修', '2', 'demo_扭矩扳手月度校准'),
(@equip_wheel_stand,  'R', DATE_SUB(NOW(), INTERVAL 7 DAY),  DATE_SUB(NOW(), INTERVAL 7 DAY),  'demo_张维修', '2', 'demo_轮组校正台季度保养'),
(@equip_weld,         'P', DATE_ADD(NOW(), INTERVAL 3 DAY),  NULL,                             'demo_张维修', '0', 'demo_焊机半年大修'),
(@equip_lift,         'P', DATE_ADD(NOW(), INTERVAL 7 DAY),  NULL,                             'demo_张维修', '0', 'demo_升降台年度检测'),
(@equip_pneumatic,    'E', DATE_SUB(NOW(), INTERVAL 3 DAY),  DATE_SUB(NOW(), INTERVAL 3 DAY),  'demo_张维修', '2', 'demo_气动工具气管更换');


-- ============================================================================
-- 18. 设备维修 — eqm_repair_order（4 条，覆盖 0/1/2 三种状态）
-- ============================================================================
-- reporter_user_id → @uid_op1/@uid_op2/@uid_op3/@uid_insp1, handler_user_id → @uid_mnt1
INSERT INTO `eqm_repair_order` (`equipment_id`, `fault_desc`, `report_user`, `reporter_user_id`, `report_time`, `repair_user`, `handler_user_id`, `finish_time`, `status`, `result_desc`) VALUES
(@equip_torque,       'demo_扭矩扳手显示异常',       'demo_李工', @uid_op1,   DATE_SUB(NOW(), INTERVAL 14 DAY), 'demo_张维修', @uid_mnt1, DATE_SUB(NOW(), INTERVAL 14 DAY), '2', 'demo_更换电池后恢复正常'),
(@equip_wheel_stand,  'demo_轮组校正台读数不准',     'demo_王工', @uid_op2,   DATE_SUB(NOW(), INTERVAL 7 DAY),  'demo_张维修', @uid_mnt1, DATE_SUB(NOW(), INTERVAL 7 DAY),  '2', 'demo_重新校准传感器后正常'),
(@equip_pneumatic,    'demo_气动工具压力不足',       'demo_赵工', @uid_op3,   DATE_SUB(NOW(), INTERVAL 3 DAY),  'demo_张维修', @uid_mnt1, DATE_SUB(NOW(), INTERVAL 3 DAY),  '2', 'demo_更换气管接头后恢复正常'),
(@equip_brake_tester, 'demo_制动测试台传感器故障',   'demo_陈质检',@uid_insp1, NOW(),                             NULL,         NULL,      NULL,                              '0', NULL);


-- ============================================================================
-- 19. 安全培训 — saf_training（5 条）
-- ============================================================================
INSERT INTO `saf_training` (`training_title`, `training_type`, `trainer`, `start_time`, `end_time`, `users_json`, `status`) VALUES
('demo_新员工安全入职培训',       'demo_入职培训', 'demo_安全主管-赵工',   DATE_SUB(NOW(), INTERVAL 30 DAY), DATE_SUB(NOW(), INTERVAL 30 DAY), JSON_ARRAY('demo_李工','demo_王工','demo_赵工','demo_陈质检'), '2'),
('demo_装配线机械安全操作',       'demo_操作培训', 'demo_安全主管-赵工',   DATE_SUB(NOW(), INTERVAL 20 DAY), DATE_SUB(NOW(), INTERVAL 20 DAY), JSON_ARRAY('demo_李工','demo_王工','demo_赵工'), '2'),
('demo_化学品安全使用培训',       'demo_专项培训', 'demo_化学品专员-孙工', DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY), JSON_ARRAY('demo_赵工','demo_陈质检'), '2'),
('demo_月度安全演练-消防疏散',    'demo_应急演练', 'demo_安全主管-赵工',   DATE_ADD(NOW(), INTERVAL 5 DAY),  DATE_ADD(NOW(), INTERVAL 5 DAY),  JSON_ARRAY('demo_李工','demo_王工','demo_赵工','demo_陈质检'), '0'),
('demo_紧急救护与心肺复苏',       'demo_技能培训', 'demo_医护室-周医生',   DATE_SUB(NOW(), INTERVAL 5 DAY),  DATE_SUB(NOW(), INTERVAL 5 DAY),  JSON_ARRAY('demo_李工','demo_王工'), '2');


-- ============================================================================
-- 20. 安全事件 — saf_safety_event（3 条）
-- ============================================================================
INSERT INTO `saf_safety_event` (`parent_id`, `event_type`, `title`, `level`, `responsible_user`, `status`, `event_time`, `close_time`) VALUES
(0, 'I', 'demo_月度安全检查-车架装配线',   'L', 'demo_李工', '2', DATE_SUB(NOW(), INTERVAL 15 DAY), DATE_SUB(NOW(), INTERVAL 15 DAY)),
(0, 'H', 'demo_气动工具气管老化隐患',      'M', 'demo_王工', '1', DATE_SUB(NOW(), INTERVAL 7 DAY),  NULL),
(0, 'H', 'demo_轮组校正台安全防护罩缺失',  'H', 'demo_王工', '0', DATE_SUB(NOW(), INTERVAL 2 DAY),  NULL);


-- ============================================================================
-- 21. 系统配置 — sys_config
-- ============================================================================
INSERT INTO `sys_config` (`config_key`, `config_value`, `config_name`, `config_type`, `status`, `update_time`) VALUES
('demo.assembly.line.speed',        '1.5',   'demo_装配线速度(m/s)',    'production',  '0', NOW()),
('demo.qc.tolerance.wheel_runout',  '0.5',   'demo_轮组偏摆公差(mm)',    'quality',     '0', NOW()),
('demo.qc.tolerance.torque_range',  '±2',    'demo_扭矩公差范围(N·m)',   'quality',     '0', NOW()),
('demo.system.alert.timeout',       '300',   'demo_安灯超时报警(秒)',    'andon',       '0', NOW()),
('demo.erp.sync.interval',          '600',   'demo_ERP同步间隔(秒)',     'integration', '0', NOW());


-- ============================================================================
-- 22. ERP同步日志 — erp_sync_log（5 条）
-- ============================================================================
INSERT INTO `erp_sync_log` (`biz_type`, `biz_id`, `sync_direction`, `sync_status`, `request_data`, `response_data`, `sync_time`) VALUES
('ITEM',       'demo_item_mtb_001',       'I', '0', JSON_OBJECT('item_code','demo_item_mtb_001','item_name','demo_山地车整车 X1'), JSON_OBJECT('code','200','message','同步成功'), DATE_SUB(NOW(), INTERVAL 6 DAY)),
('ITEM',       'demo_item_rb_001',        'I', '0', JSON_OBJECT('item_code','demo_item_rb_001','item_name','demo_公路车整车 R1'),  JSON_OBJECT('code','200','message','同步成功'), DATE_SUB(NOW(), INTERVAL 6 DAY)),
('ORDER',      'demo_order_003',          'I', '0', JSON_OBJECT('order_no','demo_order_003','item_code','demo_item_mtb_001','qty',12), JSON_OBJECT('code','200','message','同步成功'), DATE_SUB(NOW(), INTERVAL 5 DAY)),
('WORK_ORDER', 'demo_wo_003',             'O', '0', JSON_OBJECT('work_order_no','demo_wo_003','status','1'),  JSON_OBJECT('code','200','message','同步成功'), DATE_SUB(NOW(), INTERVAL 4 DAY)),
('INVENTORY',  'demo_batch_001',          'O', '1', JSON_OBJECT('batch_no','demo_batch_001','qty_total',80),   JSON_OBJECT('code','500','message','demo_网络超时'), DATE_SUB(NOW(), INTERVAL 3 DAY));


-- ============================================================================
-- 23. 操作日志 — sys_oper_log（5 条）
-- ============================================================================
INSERT INTO `sys_oper_log` (`module`, `oper_type`, `oper_user`, `oper_user_id`, `oper_ip`, `request_method`, `status`, `oper_time`, `error_msg`) VALUES
('demo_基础数据', 'INSERT', 'admin', @uid_admin, '192.168.1.100', 'POST',   '0', DATE_SUB(NOW(), INTERVAL 6 DAY), NULL),
('demo_生产工单', 'INSERT', 'admin', @uid_admin, '192.168.1.100', 'POST',   '0', DATE_SUB(NOW(), INTERVAL 5 DAY), NULL),
('demo_质检管理', 'UPDATE', 'admin', @uid_admin, '192.168.1.101', 'PUT',    '0', DATE_SUB(NOW(), INTERVAL 4 DAY), NULL),
('demo_设备管理', 'DELETE', 'admin', @uid_admin, '192.168.1.102', 'DELETE', '0', DATE_SUB(NOW(), INTERVAL 3 DAY), NULL),
('demo_仓储管理', 'INSERT', 'admin', @uid_admin, '192.168.1.100', 'POST',   '1', DATE_SUB(NOW(), INTERVAL 2 DAY), 'demo_库存数量校验失败');


COMMIT;

-- ============================================================================
-- 验证查询（可选执行）
-- ============================================================================
-- SELECT 'demo users' AS item, COUNT(*) AS cnt FROM sys_user WHERE username LIKE 'demo_%';
-- ============================================================================
