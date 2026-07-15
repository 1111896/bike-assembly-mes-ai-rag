-- ============================================================================
-- Bike Assembly MES — 完整种子数据脚本
-- File: sql/seed-complete-data.sql
-- Purpose: 覆盖所有表、所有类型、所有状态的完整演示数据
-- ============================================================================
-- 使用方法:
--   mysql -u root -p bike_assembly_mes < sql/seed-complete-data.sql
-- ============================================================================
-- 前提条件:
--   1. 已执行 sql/init.sql（建表 + 种子角色/菜单/管理员）
--   2. 已执行 sql/migration_rbac.sql（RBAC 权限体系 + 角色权限分配）
-- ============================================================================
-- 特性:
--   · 所有编码/编号以 seed_ 开头，方便识别和清理
--   · 可重复执行：先删 seed_ 旧数据再插入
--   · 不删除/修改 admin 用户和已有真实数据
--   · 按外键依赖顺序操作
-- ============================================================================

START TRANSACTION;

-- ============================================================================
-- 0. 清理旧 seed_ 数据（按 FK 依赖逆序删除）
-- ============================================================================

-- Level 4: 最深依赖
DELETE FROM `qms_defect`        WHERE `defect_type`      LIKE 'seed_%';
DELETE FROM `sys_oper_log`      WHERE `module`           LIKE 'seed_%';

-- Level 3
DELETE FROM `qms_inspection`    WHERE `inspection_no`    LIKE 'seed_%';
DELETE FROM `pro_work_process`  WHERE `operator`         LIKE 'seed_%';
DELETE FROM `andon_alert`       WHERE `alert_no`         LIKE 'seed_%';
DELETE FROM `eqm_maintenance`   WHERE `remark`           LIKE 'seed_%';
DELETE FROM `eqm_repair_order`  WHERE `fault_desc`       LIKE 'seed_%';
DELETE FROM `wms_inventory`     WHERE `batch_no`         LIKE 'seed_%';

-- Level 2
DELETE FROM `wms_stock_doc`     WHERE `doc_no`           LIKE 'seed_%';
DELETE FROM `pro_work_order`    WHERE `work_order_no`    LIKE 'seed_%';
DELETE FROM `erp_sync_log`      WHERE `biz_id`           LIKE 'seed_%';
DELETE FROM `saf_training`      WHERE `training_title`   LIKE 'seed_%';
DELETE FROM `saf_safety_event`  WHERE `title`            LIKE 'seed_%';

-- Level 1
DELETE FROM `base_bom`          WHERE `bom_code`         LIKE 'seed_%';
DELETE FROM `base_route`        WHERE `route_code`       LIKE 'seed_%';
DELETE FROM `base_equipment`    WHERE `equipment_code`   LIKE 'seed_%';
DELETE FROM `qms_inspection_item` WHERE `item_name`      LIKE 'seed_%';

-- Level 0: 无 FK 依赖的基础表
DELETE FROM `base_process`      WHERE `process_code`     LIKE 'seed_%';
DELETE FROM `base_work_unit`    WHERE `unit_code`        LIKE 'seed_%';
DELETE FROM `base_item`         WHERE `item_code`        LIKE 'seed_%';
DELETE FROM `wms_location`      WHERE `location_code`    LIKE 'seed_%';
DELETE FROM `sys_config`        WHERE `config_key`       LIKE 'seed_%';

-- 用户表
DELETE FROM `sys_user`          WHERE `username`         LIKE 'seed_%';


-- ============================================================================
-- 1. 系统配置 — sys_config
-- ============================================================================

INSERT INTO `sys_config` (`config_key`, `config_value`, `config_name`, `config_type`, `status`, `update_time`) VALUES
('seed.assembly.line.speed',        '1.5',          'seed_装配线速度(m/s)',      'production',   '0', NOW()),
('seed.qc.tolerance.wheel_runout',  '0.5',          'seed_轮组偏摆公差(mm)',     'quality',      '0', NOW()),
('seed.qc.tolerance.torque_range',  '±2',           'seed_扭矩公差范围(N·m)',    'quality',      '0', NOW()),
('seed.system.alert.timeout',       '300',          'seed_安灯超时报警(秒)',     'andon',        '0', NOW()),
('seed.erp.sync.interval',          '600',          'seed_ERP同步间隔(秒)',      'integration',  '0', NOW()),
('seed.batch.prefix',               'SEED-BATCH-',  'seed_批次号前缀',           'production',   '0', NOW()),
('seed.safety.audit.interval',      '30',           'seed_安全审计间隔(天)',     'safety',       '0', NOW()),
('seed.maintenance.remind.days',    '7',            'seed_保养提醒提前天数',     'equipment',    '0', NOW()),
('seed.andon.escalation.minutes',   '15',           'seed_安灯升级超时(分钟)',   'andon',        '0', NOW()),
('seed.qc.sample.rate',             '0.1',          'seed_质检抽检比例',         'quality',      '0', NOW())
ON DUPLICATE KEY UPDATE `config_value` = VALUES(`config_value`);


-- ============================================================================
-- 2. 测试用户 — sys_user（覆盖所有角色）
-- ============================================================================
-- 密码统一为: seed123（BCrypt 加密）
-- 明文 seed123 → BCrypt: $2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iAt6Z5Eh
-- 实际使用一个固定的 hash

INSERT INTO `sys_user` (`username`, `password`, `nickname`, `phone`, `role_id`, `openid`, `avatar`, `status`, `create_time`) VALUES
-- 管理员（已有 admin 用户，这里补充测试管理员）
('seed_admin2',        '$2a$10$egz8SQ/GFyZpXTKg2ML3oeLlxA8qT4gLRGKgY2QDhekgFPAPqnvQm', 'seed_副管理员',    '13800000001', 1, NULL, NULL, '0', NOW()),

-- 普通用户
('seed_user1',         '$2a$10$egz8SQ/GFyZpXTKg2ML3oeLlxA8qT4gLRGKgY2QDhekgFPAPqnvQm', 'seed_张三',        '13800000002', 2, NULL, NULL, '0', NOW()),

-- 生产操作员（3人，覆盖不同工位）
('seed_operator1',     '$2a$10$egz8SQ/GFyZpXTKg2ML3oeLlxA8qT4gLRGKgY2QDhekgFPAPqnvQm', 'seed_李工',        '13800000003', 3, 'seed_openid_op1_abc123', 'https://avatar.example.com/op1.png', '0', NOW()),
('seed_operator2',     '$2a$10$egz8SQ/GFyZpXTKg2ML3oeLlxA8qT4gLRGKgY2QDhekgFPAPqnvQm', 'seed_王工',        '13800000004', 3, 'seed_openid_op2_def456', NULL, '0', NOW()),
('seed_operator3',     '$2a$10$egz8SQ/GFyZpXTKg2ML3oeLlxA8qT4gLRGKgY2QDhekgFPAPqnvQm', 'seed_赵工',        '13800000005', 3, NULL, NULL, '0', NOW()),

-- 质量检验员（2人）
('seed_inspector1',    '$2a$10$egz8SQ/GFyZpXTKg2ML3oeLlxA8qT4gLRGKgY2QDhekgFPAPqnvQm', 'seed_陈质检',      '13800000006', 4, NULL, NULL, '0', NOW()),
('seed_inspector2',    '$2a$10$egz8SQ/GFyZpXTKg2ML3oeLlxA8qT4gLRGKgY2QDhekgFPAPqnvQm', 'seed_刘质检',      '13800000007', 4, NULL, NULL, '0', NOW()),

-- 维修人员（2人）
('seed_maintainer1',   '$2a$10$egz8SQ/GFyZpXTKg2ML3oeLlxA8qT4gLRGKgY2QDhekgFPAPqnvQm', 'seed_张维修',      '13800000008', 5, NULL, NULL, '0', NOW()),
('seed_maintainer2',   '$2a$10$egz8SQ/GFyZpXTKg2ML3oeLlxA8qT4gLRGKgY2QDhekgFPAPqnvQm', 'seed_孙维修',      '13800000009', 5, NULL, NULL, '0', NOW()),

-- 班组管理员（2人）
('seed_supervisor1',   '$2a$10$egz8SQ/GFyZpXTKg2ML3oeLlxA8qT4gLRGKgY2QDhekgFPAPqnvQm', 'seed_周班长',      '13800000010', 6, NULL, NULL, '0', NOW()),
('seed_supervisor2',   '$2a$10$egz8SQ/GFyZpXTKg2ML3oeLlxA8qT4gLRGKgY2QDhekgFPAPqnvQm', 'seed_吴班长',      '13800000011', 6, NULL, NULL, '0', NOW()),

-- 仓库人员（2人）
('seed_warehouse1',    '$2a$10$egz8SQ/GFyZpXTKg2ML3oeLlxA8qT4gLRGKgY2QDhekgFPAPqnvQm', 'seed_郑仓管',      '13800000012', 7, NULL, NULL, '0', NOW()),
('seed_warehouse2',    '$2a$10$egz8SQ/GFyZpXTKg2ML3oeLlxA8qT4gLRGKgY2QDhekgFPAPqnvQm', 'seed_冯仓管',      '13800000013', 7, NULL, NULL, '0', NOW()),

-- 停用用户（用于测试状态校验）
('seed_disabled',      '$2a$10$egz8SQ/GFyZpXTKg2ML3oeLlxA8qT4gLRGKgY2QDhekgFPAPqnvQm', 'seed_已停用账号',  '13800000099', 2, NULL, NULL, '1', NOW()),

-- 纯微信用户（通过微信登录自动创建，无用户名密码直接登录）
('seed_wx_only',       '$2a$10$egz8SQ/GFyZpXTKg2ML3oeLlxA8qT4gLRGKgY2QDhekgFPAPqnvQm', 'seed_微信用户小黄', NULL, 3, 'seed_openid_wx_ghi789', 'https://avatar.example.com/wx.png', '0', NOW())
ON DUPLICATE KEY UPDATE `nickname` = VALUES(`nickname`);

-- 获取用户 ID
SET @uid_admin2      = (SELECT `user_id` FROM `sys_user` WHERE `username` = 'seed_admin2');
SET @uid_user1       = (SELECT `user_id` FROM `sys_user` WHERE `username` = 'seed_user1');
SET @uid_op1         = (SELECT `user_id` FROM `sys_user` WHERE `username` = 'seed_operator1');
SET @uid_op2         = (SELECT `user_id` FROM `sys_user` WHERE `username` = 'seed_operator2');
SET @uid_op3         = (SELECT `user_id` FROM `sys_user` WHERE `username` = 'seed_operator3');
SET @uid_insp1       = (SELECT `user_id` FROM `sys_user` WHERE `username` = 'seed_inspector1');
SET @uid_insp2       = (SELECT `user_id` FROM `sys_user` WHERE `username` = 'seed_inspector2');
SET @uid_mnt1        = (SELECT `user_id` FROM `sys_user` WHERE `username` = 'seed_maintainer1');
SET @uid_mnt2        = (SELECT `user_id` FROM `sys_user` WHERE `username` = 'seed_maintainer2');
SET @uid_supv1       = (SELECT `user_id` FROM `sys_user` WHERE `username` = 'seed_supervisor1');
SET @uid_supv2       = (SELECT `user_id` FROM `sys_user` WHERE `username` = 'seed_supervisor2');
SET @uid_wh1         = (SELECT `user_id` FROM `sys_user` WHERE `username` = 'seed_warehouse1');
SET @uid_wh2         = (SELECT `user_id` FROM `sys_user` WHERE `username` = 'seed_warehouse2');


-- ============================================================================
-- 3. 物料/产品 — base_item（覆盖所有 item_type: P/S/M/R）
-- ============================================================================

INSERT INTO `base_item` (`item_code`, `item_name`, `item_type`, `spec_model`, `unit`, `status`, `create_time`) VALUES
-- P = 成品（3款）
('seed_item_mtb_001',       'seed_山地车整车 MTB-X1',       'P', 'MTB-X1-29er',   '辆',   '0', NOW()),
('seed_item_rb_001',        'seed_公路车整车 RB-R1',        'P', 'RB-R1-700C',    '辆',   '0', NOW()),
('seed_item_city_001',      'seed_城市通勤车 CT-C1',        'P', 'CT-C1-26',      '辆',   '0', NOW()),

-- S = 半成品（3款）
('seed_item_frame_mtb_001', 'seed_山地车车架 FR-MTB-A1',   'S', 'FR-MTB-A1-AL',  '个',   '0', NOW()),
('seed_item_frame_rb_001',  'seed_公路车车架 FR-RB-B1',    'S', 'FR-RB-B1-CF',   '个',   '0', NOW()),
('seed_item_wheel_set_001', 'seed_轮组总成 WS-29-PRO',      'S', 'WS-29-PRO',     '套',   '0', NOW()),

-- M = 零部件（15款，覆盖各类组件）
('seed_item_fork_001',      'seed_前叉 气叉 FK-AIR-100',    'M', 'FK-AIR-100',    '个',   '0', NOW()),
('seed_item_brake_kit_001', 'seed_碟刹套装 液压 BR-HD-01',  'M', 'BR-HD-01',      '套',   '0', NOW()),
('seed_item_chain_001',     'seed_链条 11速 CH-11S',        'M', 'CH-11S',        '条',   '0', NOW()),
('seed_item_derailleur_001','seed_后变速器 11速 RD-11S',    'M', 'RD-11S',        '个',   '0', NOW()),
('seed_item_handlebar_001', 'seed_车把 铝合金 HB-AL-720',   'M', 'HB-AL-720',     '个',   '0', NOW()),
('seed_item_saddle_001',    'seed_坐垫 运动型 SD-SPORT',    'M', 'SD-SPORT',      '个',   '0', NOW()),
('seed_item_pedal_001',     'seed_脚踏套装 PD-FLAT',        'M', 'PD-FLAT',       '套',   '0', NOW()),
('seed_item_grip_001',      'seed_把套 硅胶 GP-SI',         'M', 'GP-SI',         '对',   '0', NOW()),
('seed_item_crank_001',     'seed_牙盘 CR-AL-170',          'M', 'CR-AL-170',     '个',   '0', NOW()),
('seed_item_cassette_001',  'seed_飞轮 11速 CS-11-32T',     'M', 'CS-11-32T',     '个',   '0', NOW()),
('seed_item_seatpost_001',  'seed_座管 SP-AL-350',          'M', 'SP-AL-350',     '根',   '0', NOW()),
('seed_item_stem_001',      'seed_把立 ST-AL-90',           'M', 'ST-AL-90',      '个',   '0', NOW()),
('seed_item_headset_001',   'seed_碗组 HS-TAPER',           'M', 'HS-TAPER',      '套',   '0', NOW()),
('seed_item_shifter_001',   'seed_指拨 11速 SL-11S',        'M', 'SL-11S',        '对',   '0', NOW()),
('seed_item_rotor_001',     'seed_碟刹盘片 RT-160',         'M', 'RT-160',        '片',   '0', NOW()),

-- R = 原材料（5款）
('seed_item_aluminum_001',  'seed_铝合金管材 AL-6061',      'R', 'AL-6061-T6',    'kg',   '0', NOW()),
('seed_item_carbon_001',    'seed_碳纤维布 CF-3K',          'R', 'CF-3K-200g',    'm²',  '0', NOW()),
('seed_item_rubber_001',    'seed_橡胶原料 RB-NR',          'R', 'RB-NR-001',     'kg',   '0', NOW()),
('seed_item_steel_001',     'seed_不锈钢管 SS-304',         'R', 'SS-304-25.4',   'm',    '0', NOW()),
('seed_item_paint_001',     'seed_烤漆涂料 PT-MATTE',       'R', 'PT-MATTE-BK',   'L',    '0', NOW()),

-- 停用物料
('seed_item_discontinued',  'seed_已淘汰旧款车架 V1',       'S', 'FR-OLD-V1',     '个',   '1', NOW())
ON DUPLICATE KEY UPDATE `item_name` = VALUES(`item_name`);

SET @item_mtb       = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_mtb_001');
SET @item_rb        = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_rb_001');
SET @item_city      = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_city_001');
SET @item_fr_mtb    = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_frame_mtb_001');
SET @item_fr_rb     = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_frame_rb_001');
SET @item_ws_pro    = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_wheel_set_001');
SET @item_fork      = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_fork_001');
SET @item_brake     = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_brake_kit_001');
SET @item_chain     = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_chain_001');
SET @item_derailleur= (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_derailleur_001');
SET @item_handlebar = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_handlebar_001');
SET @item_saddle    = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_saddle_001');
SET @item_pedal     = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_pedal_001');
SET @item_grip      = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_grip_001');
SET @item_crank     = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_crank_001');
SET @item_cassette  = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_cassette_001');
SET @item_seatpost  = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_seatpost_001');
SET @item_stem      = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_stem_001');
SET @item_headset   = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_headset_001');
SET @item_shifter   = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_shifter_001');
SET @item_rotor     = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_rotor_001');
SET @item_aluminum  = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_aluminum_001');
SET @item_carbon    = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_carbon_001');
SET @item_rubber    = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_rubber_001');
SET @item_steel     = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_steel_001');
SET @item_paint     = (SELECT `item_id` FROM `base_item` WHERE `item_code` = 'seed_item_paint_001');


-- ============================================================================
-- 4. 生产单元 — base_work_unit（覆盖所有 unit_type: D/W/L/S）
-- ============================================================================

INSERT INTO `base_work_unit` (`parent_id`, `unit_code`, `unit_name`, `unit_type`, `leader`, `status`, `create_time`) VALUES
-- D = 部门
(0, 'seed_unit_dept_assy',      'seed_组装部',          'D', 'seed_周班长', '0', NOW()),
(0, 'seed_unit_dept_quality',   'seed_质量部',          'D', 'seed_吴班长', '0', NOW()),

-- W = 车间（挂在部门下）
(1, 'seed_unit_workshop_a',     'seed_一车间',          'W', 'seed_周班长', '0', NOW()),
(1, 'seed_unit_workshop_b',     'seed_二车间',          'W', 'seed_吴班长', '0', NOW()),

-- L = 产线（4条）
(0, 'seed_unit_line_frame',     'seed_车架装配线',      'L', 'seed_李工',   '0', NOW()),
(0, 'seed_unit_line_wheel',     'seed_轮组装配线',      'L', 'seed_王工',   '0', NOW()),
(0, 'seed_unit_line_final',     'seed_总装线',          'L', 'seed_赵工',   '0', NOW()),
(0, 'seed_unit_line_paint',     'seed_涂装线',          'L', 'seed_李工',   '0', NOW()),

-- S = 工位（8个，覆盖不同产线）
(0, 'seed_unit_station_qc',     'seed_终检工位',        'S', 'seed_陈质检', '0', NOW()),
(0, 'seed_unit_station_pack',   'seed_包装工位',        'S', 'seed_王工',   '0', NOW()),
(0, 'seed_unit_station_weld',   'seed_焊接工位',        'S', 'seed_李工',   '0', NOW()),
(0, 'seed_unit_station_assem',  'seed_预装工位',        'S', 'seed_赵工',   '0', NOW()),
(0, 'seed_unit_station_test',   'seed_测试工位',        'S', 'seed_陈质检', '0', NOW()),
(0, 'seed_unit_station_lathe',  'seed_车削工位',        'S', 'seed_李工',   '0', NOW()),
(0, 'seed_unit_station_cnc',    'seed_CNC加工工位',     'S', 'seed_王工',   '0', NOW()),
(0, 'seed_unit_station_repair', 'seed_维修工位',        'S', 'seed_张维修', '0', NOW()),

-- 停用单元
(0, 'seed_unit_legacy',         'seed_旧产线(已停用)',  'L', 'seed_周班长', '1', NOW())
ON DUPLICATE KEY UPDATE `unit_name` = VALUES(`unit_name`);

SET @unit_frame   = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'seed_unit_line_frame');
SET @unit_wheel   = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'seed_unit_line_wheel');
SET @unit_final   = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'seed_unit_line_final');
SET @unit_paint   = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'seed_unit_line_paint');
SET @unit_qc      = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'seed_unit_station_qc');
SET @unit_pack    = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'seed_unit_station_pack');
SET @unit_weld    = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'seed_unit_station_weld');
SET @unit_assem   = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'seed_unit_station_assem');
SET @unit_test    = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'seed_unit_station_test');
SET @unit_lathe   = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'seed_unit_station_lathe');
SET @unit_cnc     = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'seed_unit_station_cnc');
SET @unit_repair  = (SELECT `unit_id` FROM `base_work_unit` WHERE `unit_code` = 'seed_unit_station_repair');


-- ============================================================================
-- 5. 工序 — base_process
-- ============================================================================

INSERT INTO `base_process` (`process_code`, `process_name`, `standard_minutes`, `status`, `create_time`) VALUES
-- 车架线工序
('seed_proc_frame_prep',    'seed_车架预装',           30, '0', NOW()),
('seed_proc_frame_weld',    'seed_车架焊接',           45, '0', NOW()),
('seed_proc_frame_inspect', 'seed_车架探伤检测',       20, '0', NOW()),

-- 前叉/轮组工序
('seed_proc_fork_install',  'seed_前叉安装',           15, '0', NOW()),
('seed_proc_wheel_build',   'seed_轮组编圈',           25, '0', NOW()),
('seed_proc_wheel_tension', 'seed_轮组张力调整',       20, '0', NOW()),

-- 总装线工序
('seed_proc_brake_install', 'seed_刹车系统安装',       25, '0', NOW()),
('seed_proc_transmission',  'seed_传动系统安装',       30, '0', NOW()),
('seed_proc_cockpit',       'seed_操控组件安装',       20, '0', NOW()),
('seed_proc_cable_routing', 'seed_线管内走线',         35, '0', NOW()),

-- 调试/检验工序
('seed_proc_gear_tune',     'seed_变速调试',           15, '0', NOW()),
('seed_proc_brake_bleed',   'seed_刹车排气调试',       20, '0', NOW()),
('seed_proc_elec_check',    'seed_电气功能检查',       10, '0', NOW()),
('seed_proc_final_qc',      'seed_整车终检',           20, '0', NOW()),

-- 涂装工序
('seed_proc_surface_prep',  'seed_表面处理',           40, '0', NOW()),
('seed_proc_paint_prime',   'seed_底漆喷涂',           30, '0', NOW()),
('seed_proc_paint_top',     'seed_面漆喷涂',           25, '0', NOW()),
('seed_proc_paint_cure',    'seed_烤漆固化',           60, '0', NOW()),

-- 包装
('seed_proc_pack',          'seed_包装入库',           15, '0', NOW()),

-- 停用工序
('seed_proc_legacy_step',   'seed_旧工艺步骤(已停用)', 10, '1', NOW())
ON DUPLICATE KEY UPDATE `process_name` = VALUES(`process_name`);

SET @proc_frame_prep    = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'seed_proc_frame_prep');
SET @proc_frame_weld    = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'seed_proc_frame_weld');
SET @proc_frame_inspect = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'seed_proc_frame_inspect');
SET @proc_fork_install  = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'seed_proc_fork_install');
SET @proc_wheel_build   = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'seed_proc_wheel_build');
SET @proc_wheel_tension = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'seed_proc_wheel_tension');
SET @proc_brake_install = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'seed_proc_brake_install');
SET @proc_transmission  = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'seed_proc_transmission');
SET @proc_cockpit       = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'seed_proc_cockpit');
SET @proc_cable_routing = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'seed_proc_cable_routing');
SET @proc_gear_tune     = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'seed_proc_gear_tune');
SET @proc_brake_bleed   = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'seed_proc_brake_bleed');
SET @proc_elec_check    = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'seed_proc_elec_check');
SET @proc_final_qc      = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'seed_proc_final_qc');
SET @proc_surface_prep  = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'seed_proc_surface_prep');
SET @proc_paint_prime   = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'seed_proc_paint_prime');
SET @proc_paint_top     = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'seed_proc_paint_top');
SET @proc_paint_cure    = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'seed_proc_paint_cure');
SET @proc_pack          = (SELECT `process_id` FROM `base_process` WHERE `process_code` = 'seed_proc_pack');


-- ============================================================================
-- 6. 仓储位置 — wms_location（覆盖所有 location_type: W/A/L）
-- ============================================================================

INSERT INTO `wms_location` (`parent_id`, `location_code`, `location_name`, `location_type`, `status`, `create_time`) VALUES
-- W = 仓库
(0, 'seed_loc_wh_raw',      'seed_原材料仓',       'W', '0', NOW()),
(0, 'seed_loc_wh_semi',     'seed_半成品仓',       'W', '0', NOW()),
(0, 'seed_loc_wh_fin',      'seed_成品仓',         'W', '0', NOW()),
(0, 'seed_loc_wh_spare',    'seed_备品备件仓',     'W', '0', NOW()),
(0, 'seed_loc_wh_chem',     'seed_化学品仓',       'W', '0', NOW()),

-- A = 库区
(0, 'seed_loc_area_frame',  'seed_A区-车架物料',   'A', '0', NOW()),
(0, 'seed_loc_area_drive',  'seed_B区-传动配件',   'A', '0', NOW()),
(0, 'seed_loc_area_brake',  'seed_C区-刹车配件',   'A', '0', NOW()),
(0, 'seed_loc_area_ctrl',   'seed_D区-操控配件',   'A', '0', NOW()),
(0, 'seed_loc_area_finish', 'seed_E区-总装辅料',   'A', '0', NOW()),

-- L = 库位（具体货架/货位）
(0, 'seed_loc_slot_a01',    'seed_A01货位-铝合金管','L', '0', NOW()),
(0, 'seed_loc_slot_a02',    'seed_A02货位-碳纤维',  'L', '0', NOW()),
(0, 'seed_loc_slot_b01',    'seed_B01货位-链条',    'L', '0', NOW()),
(0, 'seed_loc_slot_b02',    'seed_B02货位-飞轮',    'L', '0', NOW()),
(0, 'seed_loc_slot_c01',    'seed_C01货位-碟刹',    'L', '0', NOW()),

-- 停用库位
(0, 'seed_loc_legacy',      'seed_废弃库区',       'A', '1', NOW())
ON DUPLICATE KEY UPDATE `location_name` = VALUES(`location_name`);

SET @loc_raw      = (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'seed_loc_wh_raw');
SET @loc_semi     = (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'seed_loc_wh_semi');
SET @loc_fin      = (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'seed_loc_wh_fin');
SET @loc_spare    = (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'seed_loc_wh_spare');
SET @loc_chem     = (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'seed_loc_wh_chem');
SET @loc_area_a   = (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'seed_loc_area_frame');
SET @loc_area_b   = (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'seed_loc_area_drive');
SET @loc_area_c   = (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'seed_loc_area_brake');
SET @loc_slot_a01 = (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'seed_loc_slot_a01');
SET @loc_slot_b01 = (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'seed_loc_slot_b01');
SET @loc_slot_c01 = (SELECT `location_id` FROM `wms_location` WHERE `location_code` = 'seed_loc_slot_c01');


-- ============================================================================
-- 7. 基础资料 — base_bom（4个 BOM）
-- ============================================================================

INSERT INTO `base_bom` (`item_id`, `bom_code`, `version`, `details_json`, `status`, `create_time`) VALUES
-- 山地车 BOM（13个组件）
(@item_mtb, 'seed_bom_mtb_001', 'V1.0',
 JSON_ARRAY(
   JSON_OBJECT('item_code', 'seed_item_frame_mtb_001',  'item_name', 'seed_山地车车架 FR-MTB-A1',   'qty', 1, 'unit', '个'),
   JSON_OBJECT('item_code', 'seed_item_fork_001',       'item_name', 'seed_前叉 气叉 FK-AIR-100',   'qty', 1, 'unit', '个'),
   JSON_OBJECT('item_code', 'seed_item_wheel_set_001',  'item_name', 'seed_轮组总成 WS-29-PRO',     'qty', 1, 'unit', '套'),
   JSON_OBJECT('item_code', 'seed_item_brake_kit_001',  'item_name', 'seed_碟刹套装 液压 BR-HD-01', 'qty', 1, 'unit', '套'),
   JSON_OBJECT('item_code', 'seed_item_chain_001',      'item_name', 'seed_链条 11速 CH-11S',       'qty', 1, 'unit', '条'),
   JSON_OBJECT('item_code', 'seed_item_derailleur_001', 'item_name', 'seed_后变速器 11速 RD-11S',   'qty', 1, 'unit', '个'),
   JSON_OBJECT('item_code', 'seed_item_crank_001',      'item_name', 'seed_牙盘 CR-AL-170',         'qty', 1, 'unit', '个'),
   JSON_OBJECT('item_code', 'seed_item_cassette_001',   'item_name', 'seed_飞轮 11速 CS-11-32T',    'qty', 1, 'unit', '个'),
   JSON_OBJECT('item_code', 'seed_item_handlebar_001',  'item_name', 'seed_车把 铝合金 HB-AL-720',  'qty', 1, 'unit', '个'),
   JSON_OBJECT('item_code', 'seed_item_stem_001',       'item_name', 'seed_把立 ST-AL-90',          'qty', 1, 'unit', '个'),
   JSON_OBJECT('item_code', 'seed_item_seatpost_001',   'item_name', 'seed_座管 SP-AL-350',         'qty', 1, 'unit', '根'),
   JSON_OBJECT('item_code', 'seed_item_saddle_001',     'item_name', 'seed_坐垫 运动型 SD-SPORT',   'qty', 1, 'unit', '个'),
   JSON_OBJECT('item_code', 'seed_item_pedal_001',      'item_name', 'seed_脚踏套装 PD-FLAT',       'qty', 1, 'unit', '套')
 ), '0', NOW()),

-- 公路车 BOM（精简版）
(@item_rb, 'seed_bom_rb_001', 'V1.0',
 JSON_ARRAY(
   JSON_OBJECT('item_code', 'seed_item_frame_rb_001',   'item_name', 'seed_公路车车架 FR-RB-B1',    'qty', 1, 'unit', '个'),
   JSON_OBJECT('item_code', 'seed_item_fork_001',       'item_name', 'seed_前叉 气叉 FK-AIR-100',   'qty', 1, 'unit', '个'),
   JSON_OBJECT('item_code', 'seed_item_wheel_set_001',  'item_name', 'seed_轮组总成 WS-29-PRO',     'qty', 1, 'unit', '套'),
   JSON_OBJECT('item_code', 'seed_item_brake_kit_001',  'item_name', 'seed_碟刹套装 液压 BR-HD-01', 'qty', 1, 'unit', '套'),
   JSON_OBJECT('item_code', 'seed_item_chain_001',      'item_name', 'seed_链条 11速 CH-11S',       'qty', 1, 'unit', '条'),
   JSON_OBJECT('item_code', 'seed_item_derailleur_001', 'item_name', 'seed_后变速器 11速 RD-11S',   'qty', 1, 'unit', '个'),
   JSON_OBJECT('item_code', 'seed_item_crank_001',      'item_name', 'seed_牙盘 CR-AL-170',         'qty', 1, 'unit', '个'),
   JSON_OBJECT('item_code', 'seed_item_saddle_001',     'item_name', 'seed_坐垫 运动型 SD-SPORT',   'qty', 1, 'unit', '个')
 ), '0', NOW()),

-- 城市车 BOM
(@item_city, 'seed_bom_city_001', 'V1.0',
 JSON_ARRAY(
   JSON_OBJECT('item_code', 'seed_item_frame_mtb_001',  'item_name', 'seed_山地车车架 FR-MTB-A1',   'qty', 1, 'unit', '个'),
   JSON_OBJECT('item_code', 'seed_item_fork_001',       'item_name', 'seed_前叉 气叉 FK-AIR-100',   'qty', 1, 'unit', '个'),
   JSON_OBJECT('item_code', 'seed_item_wheel_set_001',  'item_name', 'seed_轮组总成 WS-29-PRO',     'qty', 1, 'unit', '套'),
   JSON_OBJECT('item_code', 'seed_item_brake_kit_001',  'item_name', 'seed_碟刹套装 液压 BR-HD-01', 'qty', 1, 'unit', '套'),
   JSON_OBJECT('item_code', 'seed_item_chain_001',      'item_name', 'seed_链条 11速 CH-11S',       'qty', 1, 'unit', '条')
 ), '0', NOW()),

-- 轮组半成品 BOM
(@item_ws_pro, 'seed_bom_wheelset_001', 'V1.0',
 JSON_ARRAY(
   JSON_OBJECT('item_code', 'seed_item_fork_001',       'item_name', 'seed_前叉 气叉 FK-AIR-100',   'qty', 1, 'unit', '个'),
   JSON_OBJECT('item_code', 'seed_item_rotor_001',      'item_name', 'seed_碟刹盘片 RT-160',        'qty', 2, 'unit', '片'),
   JSON_OBJECT('item_code', 'seed_item_aluminum_001',   'item_name', 'seed_铝合金管材 AL-6061',     'qty', 2, 'unit', 'kg')
 ), '0', NOW()),

-- 停用 BOM
(@item_mtb, 'seed_bom_mtb_v0', 'V0.5',
 JSON_ARRAY(
   JSON_OBJECT('item_code', 'seed_item_frame_mtb_001',  'item_name', 'seed_山地车车架 FR-MTB-A1',   'qty', 1, 'unit', '个')
 ), '1', NOW())
ON DUPLICATE KEY UPDATE `details_json` = VALUES(`details_json`);

SET @bom_mtb   = (SELECT `bom_id` FROM `base_bom` WHERE `bom_code` = 'seed_bom_mtb_001');
SET @bom_rb    = (SELECT `bom_id` FROM `base_bom` WHERE `bom_code` = 'seed_bom_rb_001');
SET @bom_city  = (SELECT `bom_id` FROM `base_bom` WHERE `bom_code` = 'seed_bom_city_001');
SET @bom_ws    = (SELECT `bom_id` FROM `base_bom` WHERE `bom_code` = 'seed_bom_wheelset_001');


-- ============================================================================
-- 8. 工艺路线 — base_route（4条）
-- ============================================================================

INSERT INTO `base_route` (`item_id`, `route_code`, `version`, `steps_json`, `status`, `create_time`) VALUES
-- 山地车工艺路线（8道工序）
(@item_mtb, 'seed_route_mtb_001', 'V1.0',
 JSON_ARRAY(
   JSON_OBJECT('seq',1, 'process_code','seed_proc_frame_prep',    'process_name','seed_车架预装',        'standard_minutes',30),
   JSON_OBJECT('seq',2, 'process_code','seed_proc_fork_install',  'process_name','seed_前叉安装',        'standard_minutes',15),
   JSON_OBJECT('seq',3, 'process_code','seed_proc_wheel_build',   'process_name','seed_轮组编圈',        'standard_minutes',25),
   JSON_OBJECT('seq',4, 'process_code','seed_proc_brake_install', 'process_name','seed_刹车系统安装',    'standard_minutes',25),
   JSON_OBJECT('seq',5, 'process_code','seed_proc_transmission',  'process_name','seed_传动系统安装',    'standard_minutes',30),
   JSON_OBJECT('seq',6, 'process_code','seed_proc_cable_routing', 'process_name','seed_线管内走线',      'standard_minutes',35),
   JSON_OBJECT('seq',7, 'process_code','seed_proc_elec_check',    'process_name','seed_电气功能检查',    'standard_minutes',10),
   JSON_OBJECT('seq',8, 'process_code','seed_proc_final_qc',      'process_name','seed_整车终检',        'standard_minutes',20)
 ), '0', NOW()),

-- 公路车工艺路线（6道工序）
(@item_rb, 'seed_route_rb_001', 'V1.0',
 JSON_ARRAY(
   JSON_OBJECT('seq',1, 'process_code','seed_proc_frame_prep',    'process_name','seed_车架预装',        'standard_minutes',25),
   JSON_OBJECT('seq',2, 'process_code','seed_proc_fork_install',  'process_name','seed_前叉安装',        'standard_minutes',10),
   JSON_OBJECT('seq',3, 'process_code','seed_proc_wheel_build',   'process_name','seed_轮组编圈',        'standard_minutes',20),
   JSON_OBJECT('seq',4, 'process_code','seed_proc_transmission',  'process_name','seed_传动系统安装',    'standard_minutes',25),
   JSON_OBJECT('seq',5, 'process_code','seed_proc_gear_tune',     'process_name','seed_变速调试',        'standard_minutes',15),
   JSON_OBJECT('seq',6, 'process_code','seed_proc_final_qc',      'process_name','seed_整车终检',        'standard_minutes',20)
 ), '0', NOW()),

-- 城市车工艺路线（含涂装）
(@item_city, 'seed_route_city_001', 'V1.0',
 JSON_ARRAY(
   JSON_OBJECT('seq',1, 'process_code','seed_proc_surface_prep',  'process_name','seed_表面处理',        'standard_minutes',40),
   JSON_OBJECT('seq',2, 'process_code','seed_proc_paint_prime',   'process_name','seed_底漆喷涂',        'standard_minutes',30),
   JSON_OBJECT('seq',3, 'process_code','seed_proc_paint_top',     'process_name','seed_面漆喷涂',        'standard_minutes',25),
   JSON_OBJECT('seq',4, 'process_code','seed_proc_paint_cure',    'process_name','seed_烤漆固化',        'standard_minutes',60),
   JSON_OBJECT('seq',5, 'process_code','seed_proc_fork_install',  'process_name','seed_前叉安装',        'standard_minutes',10),
   JSON_OBJECT('seq',6, 'process_code','seed_proc_brake_install', 'process_name','seed_刹车系统安装',    'standard_minutes',20),
   JSON_OBJECT('seq',7, 'process_code','seed_proc_final_qc',      'process_name','seed_整车终检',        'standard_minutes',20),
   JSON_OBJECT('seq',8, 'process_code','seed_proc_pack',          'process_name','seed_包装入库',        'standard_minutes',15)
 ), '0', NOW()),

-- 轮组半成品工艺路线
(@item_ws_pro, 'seed_route_wheelset_001', 'V1.0',
 JSON_ARRAY(
   JSON_OBJECT('seq',1, 'process_code','seed_proc_wheel_build',   'process_name','seed_轮组编圈',        'standard_minutes',25),
   JSON_OBJECT('seq',2, 'process_code','seed_proc_wheel_tension', 'process_name','seed_轮组张力调整',    'standard_minutes',20),
   JSON_OBJECT('seq',3, 'process_code','seed_proc_final_qc',      'process_name','seed_整车终检',        'standard_minutes',15)
 ), '0', NOW())
ON DUPLICATE KEY UPDATE `steps_json` = VALUES(`steps_json`);

SET @route_mtb   = (SELECT `route_id` FROM `base_route` WHERE `route_code` = 'seed_route_mtb_001');
SET @route_rb    = (SELECT `route_id` FROM `base_route` WHERE `route_code` = 'seed_route_rb_001');
SET @route_city  = (SELECT `route_id` FROM `base_route` WHERE `route_code` = 'seed_route_city_001');
SET @route_ws    = (SELECT `route_id` FROM `base_route` WHERE `route_code` = 'seed_route_wheelset_001');


-- ============================================================================
-- 9. 设备台账 — base_equipment（覆盖所有 status: 0/1/2/3）
-- ============================================================================

INSERT INTO `base_equipment` (`equipment_code`, `equipment_name`, `unit_id`, `model`, `status`, `create_time`) VALUES
-- status=0 正常设备
('seed_equip_torque_001',       'seed_扭矩扳手 TQ-200',        @unit_frame,  'TQ-200',        '0', NOW()),
('seed_equip_pneumatic_001',    'seed_气动扳手 PN-500',        @unit_final,  'PN-500',        '0', NOW()),
('seed_equip_wheel_stand_001',  'seed_轮组校正台 WS-TS-100',   @unit_wheel,  'WS-TS-100',     '0', NOW()),
('seed_equip_brake_tester_001', 'seed_制动测试台 BT-200',      @unit_qc,     'BT-200',        '0', NOW()),
('seed_equip_bike_tester_001',  'seed_整车检测台 BI-TEST-01',  @unit_test,   'BI-TEST-01',    '0', NOW()),
('seed_equip_lift_001',         'seed_装配升降台 LIFT-300',    @unit_final,  'LIFT-300',      '0', NOW()),
('seed_equip_packer_001',       'seed_自动包装机 PK-AUTO-01',  @unit_pack,   'PK-AUTO-01',    '0', NOW()),
('seed_equip_alignment_001',    'seed_车架校正工具 AL-TOOL-01',@unit_weld,   'AL-TOOL-01',    '0', NOW()),
('seed_equip_cnc_001',          'seed_CNC加工中心 CNC-5X',     @unit_cnc,    'CNC-5X-200',    '0', NOW()),
('seed_equip_lathe_001',        'seed_数控车床 LT-200',        @unit_lathe,  'LT-200',        '0', NOW()),
('seed_equip_weld_001',         'seed_氩弧焊机 TIG-300',       @unit_weld,   'TIG-300',       '0', NOW()),
('seed_equip_paint_booth_001',  'seed_喷涂房 PT-BOOTH',        @unit_paint,  'PT-BOOTH-01',   '0', NOW()),
('seed_equip_cure_oven_001',    'seed_固化烤箱 CV-OVEN',       @unit_paint,  'CV-OVEN-200',   '0', NOW()),
('seed_equip_cable_guide_001',  'seed_内走线引导器 CG-TOOL',   @unit_assem,  'CG-TOOL-01',    '0', NOW()),

-- status=1 停用设备
('seed_equip_old_press_001',    'seed_旧款压机 OP-100(停用)',  @unit_assem,  'OP-100',        '1', NOW()),

-- status=2 维修中设备
('seed_equip_brake_tester_002', 'seed_制动测试台 BT-200B(维修)', @unit_qc,   'BT-200B',       '2', NOW()),

-- status=3 报废设备
('seed_equip_scrapped_001',     'seed_报废焊接机(已报废)',      @unit_weld,   'TIG-100',       '3', NOW())
ON DUPLICATE KEY UPDATE `equipment_name` = VALUES(`equipment_name`);

SET @equip_torque       = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'seed_equip_torque_001');
SET @equip_pneumatic    = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'seed_equip_pneumatic_001');
SET @equip_wheel_stand  = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'seed_equip_wheel_stand_001');
SET @equip_brake_tester = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'seed_equip_brake_tester_001');
SET @equip_bike_tester  = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'seed_equip_bike_tester_001');
SET @equip_lift         = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'seed_equip_lift_001');
SET @equip_packer       = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'seed_equip_packer_001');
SET @equip_alignment    = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'seed_equip_alignment_001');
SET @equip_cnc          = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'seed_equip_cnc_001');
SET @equip_lathe        = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'seed_equip_lathe_001');
SET @equip_weld         = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'seed_equip_weld_001');
SET @equip_paint_booth  = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'seed_equip_paint_booth_001');
SET @equip_cure_oven    = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'seed_equip_cure_oven_001');
SET @equip_cable_guide  = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'seed_equip_cable_guide_001');
SET @equip_brake_fault  = (SELECT `equipment_id` FROM `base_equipment` WHERE `equipment_code` = 'seed_equip_brake_tester_002');


-- ============================================================================
-- 10. 生产工单 — pro_work_order（覆盖所有 status: 0/1/2/3）
-- ============================================================================

INSERT INTO `pro_work_order` (`work_order_no`, `order_no`, `item_id`, `plan_qty`, `unit`, `plan_start_time`, `plan_end_time`, `work_unit_id`, `route_id`, `assignee_user_id`, `status`, `create_time`) VALUES
-- status=0 待生产（3条）
('seed_wo_20260701_001', 'seed_order_20260701_001', @item_mtb,  10, '辆', DATE_ADD(NOW(), INTERVAL 1 DAY),  DATE_ADD(NOW(), INTERVAL 10 DAY), @unit_final, @route_mtb,  @uid_op1,   '0', NOW()),
('seed_wo_20260702_001', 'seed_order_20260702_001', @item_rb,    5, '辆', DATE_ADD(NOW(), INTERVAL 2 DAY),  DATE_ADD(NOW(), INTERVAL 12 DAY), @unit_final, @route_rb,   @uid_op2,   '0', NOW()),
('seed_wo_20260703_001', 'seed_order_20260703_001', @item_city,  8, '辆', DATE_ADD(NOW(), INTERVAL 3 DAY),  DATE_ADD(NOW(), INTERVAL 15 DAY), @unit_paint, @route_city, NULL,       '0', NOW()),

-- status=1 生产中（3条）
('seed_wo_20260704_001', 'seed_order_20260704_001', @item_mtb,  12, '辆', DATE_SUB(NOW(), INTERVAL 5 DAY),  DATE_ADD(NOW(), INTERVAL 5 DAY),  @unit_final, @route_mtb,  @uid_op1,   '1', DATE_SUB(NOW(), INTERVAL 5 DAY)),
('seed_wo_20260705_001', 'seed_order_20260705_001', @item_rb,    3, '辆', DATE_SUB(NOW(), INTERVAL 3 DAY),  DATE_ADD(NOW(), INTERVAL 7 DAY),  @unit_final, @route_rb,   @uid_op2,   '1', DATE_SUB(NOW(), INTERVAL 3 DAY)),
('seed_wo_20260706_001', 'seed_order_20260706_001', @item_city,  6, '辆', DATE_SUB(NOW(), INTERVAL 1 DAY),  DATE_ADD(NOW(), INTERVAL 9 DAY),  @unit_paint, @route_city, @uid_op3,   '1', DATE_SUB(NOW(), INTERVAL 1 DAY)),

-- status=2 已完成（3条）
('seed_wo_20260707_001', 'seed_order_20260707_001', @item_mtb,   8, '辆', DATE_SUB(NOW(), INTERVAL 15 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY), @unit_final, @route_mtb,  @uid_op1,   '2', DATE_SUB(NOW(), INTERVAL 15 DAY)),
('seed_wo_20260708_001', 'seed_order_20260708_001', @item_rb,    4, '辆', DATE_SUB(NOW(), INTERVAL 12 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY), @unit_final, @route_rb,   @uid_op2,   '2', DATE_SUB(NOW(), INTERVAL 12 DAY)),
('seed_wo_20260709_001', 'seed_order_20260709_001', @item_mtb,  15, '辆', DATE_SUB(NOW(), INTERVAL 20 DAY), DATE_SUB(NOW(), INTERVAL 8 DAY), @unit_final, @route_mtb,  @uid_op3,   '2', DATE_SUB(NOW(), INTERVAL 20 DAY)),

-- status=3 已关闭（2条）
('seed_wo_20260710_001', 'seed_order_20260710_001', @item_city,  2, '辆', DATE_SUB(NOW(), INTERVAL 30 DAY), DATE_SUB(NOW(), INTERVAL 20 DAY),@unit_paint, @route_city, @uid_op1,   '3', DATE_SUB(NOW(), INTERVAL 30 DAY)),
('seed_wo_20260711_001', 'seed_order_20260711_001', @item_rb,    1, '辆', DATE_SUB(NOW(), INTERVAL 25 DAY), DATE_SUB(NOW(), INTERVAL 18 DAY),@unit_final, @route_rb,   @uid_op2,   '3', DATE_SUB(NOW(), INTERVAL 25 DAY))
ON DUPLICATE KEY UPDATE `work_order_no` = VALUES(`work_order_no`);

SET @wo_001 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'seed_wo_20260701_001');
SET @wo_002 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'seed_wo_20260702_001');
SET @wo_003 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'seed_wo_20260703_001');
SET @wo_004 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'seed_wo_20260704_001');
SET @wo_005 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'seed_wo_20260705_001');
SET @wo_006 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'seed_wo_20260706_001');
SET @wo_007 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'seed_wo_20260707_001');
SET @wo_008 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'seed_wo_20260708_001');
SET @wo_009 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'seed_wo_20260709_001');
SET @wo_010 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'seed_wo_20260710_001');
SET @wo_011 = (SELECT `work_order_id` FROM `pro_work_order` WHERE `work_order_no` = 'seed_wo_20260711_001');


-- ============================================================================
-- 11. 工序流转 — pro_work_process（覆盖所有 status: 0/1/2 + qc_result: P/F/N）
-- ============================================================================

INSERT INTO `pro_work_process` (`work_order_id`, `process_id`, `equipment_id`, `operator`, `operator_user_id`, `start_time`, `end_time`, `report_qty`, `qc_result`, `status`, `create_time`) VALUES
-- ===== 工单7(已完成): 完整8道工序流转 =====
-- status=2 qc_result=P
(@wo_007, @proc_frame_prep,    @equip_alignment,   'seed_李工', @uid_op1, DATE_SUB(NOW(), INTERVAL 14 DAY), DATE_SUB(NOW(), INTERVAL 14 DAY), 8, 'P', '2', DATE_SUB(NOW(), INTERVAL 14 DAY)),
(@wo_007, @proc_fork_install,  @equip_torque,      'seed_李工', @uid_op1, DATE_SUB(NOW(), INTERVAL 13 DAY), DATE_SUB(NOW(), INTERVAL 13 DAY), 8, 'P', '2', DATE_SUB(NOW(), INTERVAL 13 DAY)),
(@wo_007, @proc_wheel_build,   @equip_wheel_stand, 'seed_王工', @uid_op2, DATE_SUB(NOW(), INTERVAL 12 DAY), DATE_SUB(NOW(), INTERVAL 12 DAY), 8, 'P', '2', DATE_SUB(NOW(), INTERVAL 12 DAY)),
(@wo_007, @proc_brake_install, @equip_brake_tester,'seed_王工', @uid_op2, DATE_SUB(NOW(), INTERVAL 11 DAY), DATE_SUB(NOW(), INTERVAL 11 DAY), 8, 'P', '2', DATE_SUB(NOW(), INTERVAL 11 DAY)),
(@wo_007, @proc_transmission,  @equip_torque,      'seed_赵工', @uid_op3, DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY), 8, 'P', '2', DATE_SUB(NOW(), INTERVAL 10 DAY)),
(@wo_007, @proc_cable_routing, @equip_cable_guide, 'seed_赵工', @uid_op3, DATE_SUB(NOW(), INTERVAL 9 DAY),  DATE_SUB(NOW(), INTERVAL 9 DAY),  8, 'P', '2', DATE_SUB(NOW(), INTERVAL 9 DAY)),
(@wo_007, @proc_elec_check,    @equip_bike_tester, 'seed_赵工', @uid_op3, DATE_SUB(NOW(), INTERVAL 8 DAY),  DATE_SUB(NOW(), INTERVAL 8 DAY),  8, 'P', '2', DATE_SUB(NOW(), INTERVAL 8 DAY)),
(@wo_007, @proc_final_qc,      @equip_bike_tester, 'seed_赵工', @uid_op3, DATE_SUB(NOW(), INTERVAL 7 DAY),  DATE_SUB(NOW(), INTERVAL 7 DAY),  8, 'P', '2', DATE_SUB(NOW(), INTERVAL 7 DAY)),

-- ===== 工单4(生产中): 部分完成，部分进行中，部分待加工 =====
-- status=2 已完成
(@wo_004, @proc_frame_prep,    @equip_alignment,   'seed_李工', @uid_op1, DATE_SUB(NOW(), INTERVAL 4 DAY),  DATE_SUB(NOW(), INTERVAL 4 DAY),  12, 'P', '2', DATE_SUB(NOW(), INTERVAL 4 DAY)),
(@wo_004, @proc_fork_install,  @equip_torque,      'seed_李工', @uid_op1, DATE_SUB(NOW(), INTERVAL 3 DAY),  DATE_SUB(NOW(), INTERVAL 3 DAY),  12, 'P', '2', DATE_SUB(NOW(), INTERVAL 3 DAY)),
-- status=1 进行中
(@wo_004, @proc_wheel_build,   @equip_wheel_stand, 'seed_王工', @uid_op2, DATE_SUB(NOW(), INTERVAL 2 DAY),  NULL,                             8,  'N', '1', DATE_SUB(NOW(), INTERVAL 2 DAY)),
-- status=0 待加工
(@wo_004, @proc_brake_install, NULL,                NULL,       NULL,     NULL,                               NULL,                             0,  'N', '0', DATE_SUB(NOW(), INTERVAL 2 DAY)),
(@wo_004, @proc_transmission,  NULL,                NULL,       NULL,     NULL,                               NULL,                             0,  'N', '0', DATE_SUB(NOW(), INTERVAL 2 DAY)),

-- ===== 工单5(生产中): 含不合格质检 =====
(@wo_005, @proc_frame_prep,    @equip_alignment,   'seed_王工', @uid_op2, DATE_SUB(NOW(), INTERVAL 2 DAY),  DATE_SUB(NOW(), INTERVAL 2 DAY),  3, 'F', '2', DATE_SUB(NOW(), INTERVAL 2 DAY)),
(@wo_005, @proc_fork_install,  @equip_torque,      'seed_王工', @uid_op2, DATE_SUB(NOW(), INTERVAL 1 DAY),  NULL,                             2,  'N', '1', DATE_SUB(NOW(), INTERVAL 1 DAY)),

-- ===== 工单6(生产中): 刚开工 =====
(@wo_006, @proc_surface_prep,  @equip_paint_booth, 'seed_赵工', @uid_op3, NOW(),                             NULL,                             0,  'N', '1', NOW()),

-- ===== 工单9(已完成): 已报工 =====
(@wo_009, @proc_frame_prep,    @equip_alignment,   'seed_赵工', @uid_op3, DATE_SUB(NOW(), INTERVAL 19 DAY), DATE_SUB(NOW(), INTERVAL 19 DAY), 15, 'P', '2', DATE_SUB(NOW(), INTERVAL 19 DAY)),
(@wo_009, @proc_fork_install,  @equip_torque,      'seed_赵工', @uid_op3, DATE_SUB(NOW(), INTERVAL 18 DAY), DATE_SUB(NOW(), INTERVAL 18 DAY), 15, 'P', '2', DATE_SUB(NOW(), INTERVAL 18 DAY))
ON DUPLICATE KEY UPDATE `operator` = VALUES(`operator`);


-- ============================================================================
-- 12. 仓储库存 — wms_inventory
-- ============================================================================

INSERT INTO `wms_inventory` (`item_id`, `location_id`, `qty`, `locked_qty`, `batch_no`, `update_time`) VALUES
-- 原材料库存
(@item_aluminum,  @loc_raw,      200.0,  0,     'SEED-BATCH-20260701', NOW()),
(@item_carbon,    @loc_raw,      150.0,  0,     'SEED-BATCH-20260701', NOW()),
(@item_rubber,    @loc_raw,      500.0,  0,     'SEED-BATCH-20260702', NOW()),
(@item_steel,     @loc_raw,      300.0,  50.0,  'SEED-BATCH-20260702', NOW()),
(@item_paint,     @loc_chem,     80.0,   0,     'SEED-BATCH-20260703', NOW()),

-- 半成品库存
(@item_fr_mtb,    @loc_semi,     25,     5,     'SEED-BATCH-20260704', NOW()),
(@item_fr_rb,     @loc_semi,     15,     0,     'SEED-BATCH-20260704', NOW()),
(@item_ws_pro,    @loc_semi,     30,     10,    'SEED-BATCH-20260705', NOW()),

-- 零部件库存（库区）
(@item_fork,      @loc_area_a,   40,     0,     'SEED-BATCH-20260706', NOW()),
(@item_brake,     @loc_area_c,   35,     0,     'SEED-BATCH-20260706', NOW()),
(@item_chain,     @loc_area_b,   60,     0,     'SEED-BATCH-20260707', NOW()),
(@item_derailleur,@loc_area_b,   25,     5,     'SEED-BATCH-20260707', NOW()),
(@item_crank,     @loc_area_b,   20,     0,     'SEED-BATCH-20260708', NOW()),
(@item_cassette,  @loc_area_b,   30,     0,     'SEED-BATCH-20260708', NOW()),
(@item_handlebar, @loc_area_a,   45,     0,     'SEED-BATCH-20260709', NOW()),
(@item_saddle,    @loc_area_a,   50,     0,     'SEED-BATCH-20260709', NOW()),
(@item_pedal,     @loc_area_a,   55,     0,     'SEED-BATCH-20260710', NOW()),
(@item_grip,      @loc_area_a,   100,    0,     'SEED-BATCH-20260710', NOW()),
(@item_rotor,     @loc_area_c,   40,     0,     'SEED-BATCH-20260711', NOW()),
(@item_shifter,   @loc_area_b,   15,     0,     'SEED-BATCH-20260711', NOW()),

-- 成品库存
(@item_mtb,       @loc_fin,      5,      0,     'SEED-BATCH-20260712', NOW()),
(@item_rb,        @loc_fin,      3,      0,     'SEED-BATCH-20260712', NOW()),
(@item_city,      @loc_fin,      2,      0,     'SEED-BATCH-20260713', NOW()),

-- 零库存预警物料
(@item_seatpost,  @loc_area_a,   0,      0,     'SEED-BATCH-20260701', NOW()),
(@item_headset,   @loc_area_a,   2,      0,     'SEED-BATCH-20260701', NOW())
ON DUPLICATE KEY UPDATE `qty` = VALUES(`qty`);


-- ============================================================================
-- 13. 库存单据 — wms_stock_doc（覆盖 doc_type: I/O/T + status: 0/1/2）
-- ============================================================================

INSERT INTO `wms_stock_doc` (`doc_no`, `doc_type`, `related_order_no`, `status`, `details_json`, `create_time`) VALUES
-- I=入库 已完成
('seed_doc_in_20260701_001', 'I', 'seed_po_20260701_001', '2',
 JSON_ARRAY(
   JSON_OBJECT('item_code','seed_item_aluminum_001','item_name','seed_铝合金管材 AL-6061',  'qty',100,'location_code','seed_loc_wh_raw'),
   JSON_OBJECT('item_code','seed_item_steel_001',   'item_name','seed_不锈钢管 SS-304',     'qty',200,'location_code','seed_loc_wh_raw')
 ), DATE_SUB(NOW(), INTERVAL 10 DAY)),

-- I=入库 进行中
('seed_doc_in_20260702_001', 'I', 'seed_po_20260702_001', '1',
 JSON_ARRAY(
   JSON_OBJECT('item_code','seed_item_carbon_001','item_name','seed_碳纤维布 CF-3K',       'qty',50, 'location_code','seed_loc_wh_raw')
 ), DATE_SUB(NOW(), INTERVAL 2 DAY)),

-- I=入库 待审核
('seed_doc_in_20260703_001', 'I', 'seed_po_20260703_001', '0',
 JSON_ARRAY(
   JSON_OBJECT('item_code','seed_item_rubber_001','item_name','seed_橡胶原料 RB-NR',       'qty',300,'location_code','seed_loc_wh_raw')
 ), NOW()),

-- O=出库（工单领料）已完成
('seed_doc_out_20260701_001','O', 'seed_wo_20260704_001', '2',
 JSON_ARRAY(
   JSON_OBJECT('item_code','seed_item_frame_mtb_001','item_name','seed_山地车车架 FR-MTB-A1', 'qty',12,'location_code','seed_loc_wh_semi'),
   JSON_OBJECT('item_code','seed_item_fork_001',     'item_name','seed_前叉 气叉 FK-AIR-100', 'qty',12,'location_code','seed_loc_area_frame')
 ), DATE_SUB(NOW(), INTERVAL 5 DAY)),

-- O=出库 进行中
('seed_doc_out_20260702_001','O', 'seed_wo_20260705_001', '1',
 JSON_ARRAY(
   JSON_OBJECT('item_code','seed_item_chain_001','item_name','seed_链条 11速 CH-11S', 'qty',3,'location_code','seed_loc_area_drive')
 ), DATE_SUB(NOW(), INTERVAL 1 DAY)),

-- T=移库 已完成
('seed_doc_trans_20260701_001','T', NULL, '2',
 JSON_ARRAY(
   JSON_OBJECT('item_code','seed_item_aluminum_001','item_name','seed_铝合金管材 AL-6061','qty',50,'location_code_from','seed_loc_wh_raw','location_code_to','seed_loc_slot_a01')
 ), DATE_SUB(NOW(), INTERVAL 7 DAY)),

-- T=移库 待审核
('seed_doc_trans_20260702_001','T', NULL, '0',
 JSON_ARRAY(
   JSON_OBJECT('item_code','seed_item_brake_kit_001','item_name','seed_碟刹套装 液压 BR-HD-01','qty',10,'location_code_from','seed_loc_wh_spare','location_code_to','seed_loc_slot_c01')
 ), NOW())
ON DUPLICATE KEY UPDATE `doc_no` = VALUES(`doc_no`);


-- ============================================================================
-- 14. 质检项标准 — qms_inspection_item
-- ============================================================================

INSERT INTO `qms_inspection_item` (`process_id`, `item_name`, `standard`, `check_method`, `status`, `create_time`) VALUES
-- 各工序质检标准
(@proc_frame_prep,    'seed_车架尺寸检查',     'seed_头管角度 67±0.5°，轴距 1200±2mm',              '卡尺+角度仪',    '0', NOW()),
(@proc_frame_prep,    'seed_车架焊接外观',     'seed_焊缝均匀、无气孔、无裂纹',                      '目视',           '0', NOW()),
(@proc_frame_weld,    'seed_焊接强度测试',     'seed_抗拉强度 ≥300MPa',                              '拉伸试验机',     '0', NOW()),
(@proc_frame_inspect, 'seed_焊缝探伤',         'seed_X光探伤无内部缺陷',                             'X光探伤仪',      '0', NOW()),
(@proc_fork_install,  'seed_前叉安装扭矩',     'seed_扭矩 25±2 N·m',                                '扭矩扳手',       '0', NOW()),
(@proc_wheel_build,   'seed_轮组偏摆检查',     'seed_径向跳动 ≤0.5mm，轴向跳动 ≤0.5mm',             '偏摆仪',         '0', NOW()),
(@proc_wheel_tension, 'seed_辐条张力检查',     'seed_张力 100±10 kgf，各辐条偏差 ≤5%',               '张力计',         '0', NOW()),
(@proc_brake_install, 'seed_刹车制动力测试',   'seed_前后制动力均 ≥200N',                           '制动测试台',     '0', NOW()),
(@proc_transmission,  'seed_变速准确性检查',   'seed_各档位变速顺畅、无异响',                        '手动测试',       '0', NOW()),
(@proc_cable_routing, 'seed_线管走线检查',     'seed_线管无折弯、无挤压、转向灵活',                   '目视+手动',      '0', NOW()),
(@proc_gear_tune,     'seed_变速限位检查',     'seed_H/L限位螺丝位置正确，链条不蹭前拨',              '手动测试',       '0', NOW()),
(@proc_brake_bleed,   'seed_刹车手感检查',     'seed_刹车手柄行程 15-20mm，回弹迅速无空行程',         '手动测试',       '0', NOW()),
(@proc_elec_check,    'seed_电气功能检查',     'seed_灯光、喇叭、仪表功能正常',                      '功能测试',       '0', NOW()),
(@proc_final_qc,      'seed_整车路试检查',     'seed_骑乘无异响、刹车灵敏、变速精准、转向灵活',       '路试',           '0', NOW()),
(@proc_paint_top,     'seed_漆面外观检查',     'seed_漆面平整光滑、无色差、无橘皮、无流挂',           '目视',           '0', NOW()),
(@proc_pack,          'seed_包装完整性检查',   'seed_附件齐全、标签正确、包装完好、无破损',           '目视',           '0', NOW()),

-- 停用质检项
(@proc_brake_install, 'seed_旧版刹车测试(已停用)','seed_制动力 ≥150N',                               '旧测试台',       '1', NOW())
ON DUPLICATE KEY UPDATE `item_name` = VALUES(`item_name`);


-- ============================================================================
-- 15. 质检单 — qms_inspection（覆盖 result: P/F + status: 0/1 + 不同检验人）
-- ============================================================================

INSERT INTO `qms_inspection` (`inspection_no`, `work_order_id`, `process_id`, `result`, `details_json`, `inspector`, `inspector_user_id`, `inspection_time`, `status`) VALUES
-- result=P 合格 ×5
('seed_qc_20260701_001', @wo_007, @proc_frame_prep, 'P',
 JSON_ARRAY(
   JSON_OBJECT('item_name','seed_车架尺寸检查','standard','seed_头管角度 67±0.5°','result','P','actual','seed_头管67.2°，轴距1200mm'),
   JSON_OBJECT('item_name','seed_车架焊接外观','standard','seed_焊缝均匀无气孔',  'result','P','actual','seed_外观完好，焊接均匀')
 ), 'seed_陈质检', @uid_insp1, DATE_SUB(NOW(), INTERVAL 14 DAY), '1'),

('seed_qc_20260701_002', @wo_007, @proc_fork_install, 'P',
 JSON_ARRAY(
   JSON_OBJECT('item_name','seed_前叉安装扭矩','standard','seed_扭矩 25±2 N·m','result','P','actual','seed_25.8 N·m')
 ), 'seed_陈质检', @uid_insp1, DATE_SUB(NOW(), INTERVAL 13 DAY), '1'),

('seed_qc_20260702_001', @wo_008, @proc_frame_prep, 'P',
 JSON_ARRAY(
   JSON_OBJECT('item_name','seed_车架尺寸检查','standard','seed_头管角度 67±0.5°','result','P','actual','seed_头管67.0°，轴距1199mm')
 ), 'seed_刘质检', @uid_insp2, DATE_SUB(NOW(), INTERVAL 11 DAY), '1'),

('seed_qc_20260703_001', @wo_009, @proc_frame_prep, 'P',
 JSON_ARRAY(
   JSON_OBJECT('item_name','seed_车架尺寸检查','standard','seed_头管角度 67±0.5°','result','P','actual','seed_头管67.1°，轴距1201mm')
 ), 'seed_陈质检', @uid_insp1, DATE_SUB(NOW(), INTERVAL 19 DAY), '1'),

('seed_qc_20260704_001', @wo_004, @proc_frame_prep, 'P',
 JSON_ARRAY(
   JSON_OBJECT('item_name','seed_车架尺寸检查','standard','seed_头管角度 67±0.5°','result','P','actual','seed_头管67.3°')
 ), 'seed_刘质检', @uid_insp2, DATE_SUB(NOW(), INTERVAL 4 DAY), '1'),

-- result=F 不合格 ×3
('seed_qc_20260705_001', @wo_007, @proc_wheel_build, 'F',
 JSON_ARRAY(
   JSON_OBJECT('item_name','seed_轮组偏摆检查','standard','seed_径向跳动 ≤0.5mm','result','F','actual','seed_前轮径向跳动 0.8mm，超差')
 ), 'seed_陈质检', @uid_insp1, DATE_SUB(NOW(), INTERVAL 12 DAY), '1'),

('seed_qc_20260706_001', @wo_004, @proc_fork_install, 'F',
 JSON_ARRAY(
   JSON_OBJECT('item_name','seed_前叉安装扭矩','standard','seed_扭矩 25±2 N·m','result','F','actual','seed_扭矩 19.5 N·m，不足')
 ), 'seed_刘质检', @uid_insp2, DATE_SUB(NOW(), INTERVAL 3 DAY), '1'),

('seed_qc_20260707_001', @wo_005, @proc_frame_prep, 'F',
 JSON_ARRAY(
   JSON_OBJECT('item_name','seed_车架焊接外观','standard','seed_焊缝均匀无气孔','result','F','actual','seed_焊缝存在气孔缺陷')
 ), 'seed_陈质检', @uid_insp1, DATE_SUB(NOW(), INTERVAL 2 DAY), '1'),

-- status=0 作废质检单
('seed_qc_20260708_001', @wo_009, @proc_fork_install, 'P',
 JSON_ARRAY(
   JSON_OBJECT('item_name','seed_前叉安装扭矩','standard','seed_扭矩 25±2 N·m','result','P','actual','seed_旧数据')
 ), 'seed_陈质检', @uid_insp1, DATE_SUB(NOW(), INTERVAL 18 DAY), '0')
ON DUPLICATE KEY UPDATE `inspection_no` = VALUES(`inspection_no`);

SET @qc_05 = (SELECT `inspection_id` FROM `qms_inspection` WHERE `inspection_no` = 'seed_qc_20260705_001');
SET @qc_06 = (SELECT `inspection_id` FROM `qms_inspection` WHERE `inspection_no` = 'seed_qc_20260706_001');
SET @qc_07 = (SELECT `inspection_id` FROM `qms_inspection` WHERE `inspection_no` = 'seed_qc_20260707_001');


-- ============================================================================
-- 16. 不合格品 — qms_defect（覆盖不同缺陷类型、处理状态）
-- ============================================================================

INSERT INTO `qms_defect` (`inspection_id`, `work_order_id`, `process_id`, `defect_type`, `qty`, `handle_result`, `status`, `create_time`) VALUES
-- 关联质检单的缺陷
(@qc_05, @wo_007, @proc_wheel_build,  'seed_轮组偏摆超差',   1, 'seed_返工重新调校后复检合格',    '2', DATE_SUB(NOW(), INTERVAL 12 DAY)),
(@qc_06, @wo_004, @proc_fork_install, 'seed_前叉扭矩不足',   1, 'seed_重新拧紧至标定扭矩后合格',  '2', DATE_SUB(NOW(), INTERVAL 3 DAY)),
(@qc_07, @wo_005, @proc_frame_prep,   'seed_焊缝气孔',       1, 'seed_补焊后探伤复检合格',        '2', DATE_SUB(NOW(), INTERVAL 2 DAY)),

-- 独立缺陷（不关联质检单）
(NULL,   @wo_004, @proc_brake_install, 'seed_刹车片异响',    1, 'seed_更换刹车片后异响消除',      '2', DATE_SUB(NOW(), INTERVAL 1 DAY)),
(NULL,   @wo_009, @proc_transmission,  'seed_变速跳档',      1, 'seed_调整限位螺丝后正常',        '2', DATE_SUB(NOW(), INTERVAL 16 DAY)),
(NULL,   @wo_005, @proc_fork_install,  'seed_前叉漏油',      1, NULL,                              '0', DATE_SUB(NOW(), INTERVAL 1 DAY)),
(NULL,   @wo_006, @proc_surface_prep,  'seed_表面处理划痕',  1, NULL,                              '1', NOW())
ON DUPLICATE KEY UPDATE `defect_type` = VALUES(`defect_type`);


-- ============================================================================
-- 17. 安灯告警 — andon_alert（覆盖 alert_level: 1/2/3 + status: 0/1/2）
-- ============================================================================

INSERT INTO `andon_alert` (`alert_no`, `work_order_id`, `unit_id`, `equipment_id`, `alert_type`, `alert_level`, `reporter_user_id`, `handler_user_id`, `status`, `create_time`, `handle_time`) VALUES
-- level=1 一般 + status=2 已处理
('seed_andon_20260701_001', @wo_007, @unit_wheel, @equip_wheel_stand, 'seed_设备异常',     '1', @uid_op2,   @uid_mnt1,  '2', DATE_SUB(NOW(), INTERVAL 12 DAY), DATE_SUB(NOW(), INTERVAL 12 DAY)),
-- level=1 一般 + status=2 已处理
('seed_andon_20260702_001', @wo_004, @unit_final, @equip_pneumatic,  'seed_工具故障',     '1', @uid_op1,   @uid_mnt1,  '2', DATE_SUB(NOW(), INTERVAL 4 DAY),  DATE_SUB(NOW(), INTERVAL 4 DAY)),

-- level=2 紧急 + status=2 已处理
('seed_andon_20260703_001', @wo_008, @unit_weld,  @equip_weld,       'seed_焊接异常',     '2', @uid_op3,   @uid_mnt2,  '2', DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY)),
-- level=2 紧急 + status=1 处理中
('seed_andon_20260704_001', @wo_004, @unit_final, @equip_lift,       'seed_设备停机',     '2', @uid_op1,   @uid_mnt1,  '1', DATE_SUB(NOW(), INTERVAL 1 DAY),  NULL),
-- level=2 紧急 + status=0 待处理
('seed_andon_20260705_001', NULL,    @unit_cnc,   @equip_cnc,        'seed_CNC撞刀',      '2', @uid_op2,   NULL,       '0', DATE_SUB(NOW(), INTERVAL 1 HOUR), NULL),

-- level=3 严重 + status=2 已处理
('seed_andon_20260706_001', @wo_005, @unit_paint, @equip_cure_oven,  'seed_烤箱超温',     '3', @uid_op3,   @uid_supv1, '2', DATE_SUB(NOW(), INTERVAL 2 DAY),  DATE_SUB(NOW(), INTERVAL 2 DAY)),
-- level=3 严重 + status=1 处理中
('seed_andon_20260707_001', @wo_006, @unit_paint, @equip_paint_booth,'seed_喷涂房起火预警','3', @uid_op3,   @uid_supv2, '1', NOW(),                              NULL),
-- level=3 严重 + status=0 待处理
('seed_andon_20260708_001', NULL,    @unit_assem, NULL,              'seed_人员受伤',     '3', @uid_op1,   NULL,       '0', NOW(),                              NULL),

-- 物料短缺（一般）
('seed_andon_20260709_001', @wo_004, @unit_final, NULL,              'seed_物料短缺',     '1', @uid_op2,   @uid_wh1,   '2', DATE_SUB(NOW(), INTERVAL 3 DAY),  NOW()),
('seed_andon_20260710_001', @wo_006, @unit_frame, NULL,              'seed_缺料报警',     '1', @uid_op3,   NULL,       '0', DATE_SUB(NOW(), INTERVAL 2 HOUR), NULL)
ON DUPLICATE KEY UPDATE `alert_no` = VALUES(`alert_no`);


-- ============================================================================
-- 18. 设备保养 — eqm_maintenance（覆盖 maintenance_type: P/R/E + status）
-- ============================================================================

INSERT INTO `eqm_maintenance` (`equipment_id`, `maintenance_type`, `plan_time`, `finish_time`, `responsible_user`, `status`, `remark`) VALUES
-- R=定期保养 已完成
(@equip_torque,       'R', DATE_SUB(NOW(), INTERVAL 14 DAY), DATE_SUB(NOW(), INTERVAL 14 DAY), 'seed_张维修', '2', 'seed_月度扭矩校准'),
(@equip_wheel_stand,  'R', DATE_SUB(NOW(), INTERVAL 7 DAY),  DATE_SUB(NOW(), INTERVAL 7 DAY),  'seed_孙维修', '2', 'seed_季度轮组校正台保养'),
(@equip_cnc,          'R', DATE_SUB(NOW(), INTERVAL 3 DAY),  DATE_SUB(NOW(), INTERVAL 3 DAY),  'seed_张维修', '2', 'seed_CNC周保养'),

-- P=计划维护 未完成
(@equip_weld,         'P', DATE_ADD(NOW(), INTERVAL 3 DAY),  NULL,                             'seed_孙维修', '0', 'seed_焊机半年大修'),
(@equip_lift,         'P', DATE_ADD(NOW(), INTERVAL 7 DAY),  NULL,                             'seed_张维修', '0', 'seed_升降台年度检测'),
(@equip_paint_booth,  'P', DATE_SUB(NOW(), INTERVAL 1 DAY),  NULL,                             'seed_孙维修', '1', 'seed_喷涂房滤网更换(进行中)'),

-- E=紧急维护
(@equip_brake_tester, 'E', DATE_SUB(NOW(), INTERVAL 6 DAY),  DATE_SUB(NOW(), INTERVAL 6 DAY),  'seed_张维修', '2', 'seed_制动测试台传感器故障紧急修复'),
(@equip_cable_guide,  'E', DATE_SUB(NOW(), INTERVAL 1 HOUR), NULL,                             'seed_孙维修', '1', 'seed_内走线引导器卡线紧急维修')
ON DUPLICATE KEY UPDATE `remark` = VALUES(`remark`);


-- ============================================================================
-- 19. 设备维修工单 — eqm_repair_order（覆盖 status: 0/1/2）
-- ============================================================================

INSERT INTO `eqm_repair_order` (`equipment_id`, `fault_desc`, `report_user`, `reporter_user_id`, `report_time`, `repair_user`, `handler_user_id`, `finish_time`, `status`, `result_desc`) VALUES
-- status=2 已完成
(@equip_torque,       'seed_扭矩扳手显示异常、数值漂移',       'seed_李工', @uid_op1,  DATE_SUB(NOW(), INTERVAL 14 DAY), 'seed_张维修', @uid_mnt1, DATE_SUB(NOW(), INTERVAL 14 DAY), '2', 'seed_更换电池并重新校准后恢复正常'),
(@equip_wheel_stand,  'seed_轮组校正台读数偏差超过0.3mm',      'seed_王工', @uid_op2,  DATE_SUB(NOW(), INTERVAL 7 DAY),  'seed_孙维修', @uid_mnt2, DATE_SUB(NOW(), INTERVAL 7 DAY),  '2', 'seed_重新校准传感器参数后精度恢复'),
(@equip_brake_tester, 'seed_制动测试台无法正常启动',            'seed_陈质检',@uid_insp1, DATE_SUB(NOW(), INTERVAL 6 DAY),  'seed_张维修', @uid_mnt1, DATE_SUB(NOW(), INTERVAL 6 DAY),  '2', 'seed_更换电源模块后正常'),

-- status=1 维修中
(@equip_pneumatic,    'seed_气动扳手输出压力不稳定',           'seed_赵工', @uid_op3,  DATE_SUB(NOW(), INTERVAL 1 DAY),  'seed_孙维修', @uid_mnt2, NULL,                             '1', NULL),
(@equip_cnc,          'seed_CNC主轴异响、加工精度超差',        'seed_王工', @uid_op2,  DATE_SUB(NOW(), INTERVAL 12 HOUR),'seed_张维修', @uid_mnt1, NULL,                             '1', NULL),

-- status=0 待维修（2条）
(@equip_lathe,        'seed_数控车床刀塔卡死无法换刀',         'seed_李工', @uid_op1,  NOW(),                             NULL,         NULL,       NULL,                             '0', NULL),
(@equip_weld,         'seed_氩弧焊机起弧困难、焊接不稳定',     'seed_李工', @uid_op1,  DATE_SUB(NOW(), INTERVAL 2 HOUR),  NULL,         NULL,       NULL,                             '0', NULL)
ON DUPLICATE KEY UPDATE `fault_desc` = VALUES(`fault_desc`);


-- ============================================================================
-- 20. 安全培训 — saf_training（覆盖 status: 0/1/2 + 不同培训类型）
-- ============================================================================

INSERT INTO `saf_training` (`training_title`, `training_type`, `trainer`, `start_time`, `end_time`, `users_json`, `status`) VALUES
-- status=2 已完成
('seed_新员工安全入职培训',           'seed_入职培训', 'seed_安全主管-赵工',
 DATE_SUB(NOW(), INTERVAL 30 DAY), DATE_SUB(NOW(), INTERVAL 30 DAY),
 JSON_ARRAY('seed_李工','seed_王工','seed_赵工','seed_陈质检'),
 '2'),

('seed_装配线机械安全操作规范',       'seed_操作培训', 'seed_安全主管-赵工',
 DATE_SUB(NOW(), INTERVAL 20 DAY), DATE_SUB(NOW(), INTERVAL 20 DAY),
 JSON_ARRAY('seed_李工','seed_王工','seed_赵工'),
 '2'),

('seed_化学品安全使用与应急处置',     'seed_专项培训', 'seed_化学品专员-孙工',
 DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY),
 JSON_ARRAY('seed_赵工','seed_张维修'),
 '2'),

('seed_高空作业安全培训',             'seed_专项培训', 'seed_安全主管-赵工',
 DATE_SUB(NOW(), INTERVAL 5 DAY),  DATE_SUB(NOW(), INTERVAL 5 DAY),
 JSON_ARRAY('seed_张维修','seed_孙维修'),
 '2'),

-- status=1 进行中
('seed_电气安全操作复训',             'seed_复训',     'seed_电气工程师-钱工',
 DATE_SUB(NOW(), INTERVAL 1 DAY),  DATE_ADD(NOW(), INTERVAL 1 DAY),
 JSON_ARRAY('seed_李工','seed_王工','seed_赵工','seed_张维修','seed_孙维修'),
 '1'),

-- status=0 计划中
('seed_月度安全演练-消防疏散',        'seed_应急演练', 'seed_安全主管-赵工',
 DATE_ADD(NOW(), INTERVAL 5 DAY),  DATE_ADD(NOW(), INTERVAL 5 DAY),
 JSON_ARRAY('seed_李工','seed_王工','seed_赵工','seed_陈质检','seed_刘质检','seed_张维修','seed_孙维修','seed_郑仓管','seed_冯仓管'),
 '0'),

('seed_紧急救护与心肺复苏培训',       'seed_技能培训', 'seed_医护室-周医生',
 DATE_ADD(NOW(), INTERVAL 10 DAY), DATE_ADD(NOW(), INTERVAL 10 DAY),
 JSON_ARRAY('seed_周班长','seed_吴班长','seed_李工','seed_王工','seed_赵工'),
 '0')
ON DUPLICATE KEY UPDATE `training_title` = VALUES(`training_title`);


-- ============================================================================
-- 21. 安全事件 — saf_safety_event（覆盖 event_type: I/H/A + level: L/M/H + status: 0/1/2）
-- ============================================================================

INSERT INTO `saf_safety_event` (`parent_id`, `event_type`, `title`, `level`, `responsible_user`, `status`, `event_time`, `close_time`) VALUES
-- I=检查 + L=低风险 + status=2 已关闭
(0, 'I', 'seed_月度安全检查-车架装配线',     'L', 'seed_周班长', '2', DATE_SUB(NOW(), INTERVAL 15 DAY), DATE_SUB(NOW(), INTERVAL 15 DAY)),
(0, 'I', 'seed_周安全检查-涂装线',           'L', 'seed_吴班长', '2', DATE_SUB(NOW(), INTERVAL 7 DAY),  DATE_SUB(NOW(), INTERVAL 7 DAY)),
(0, 'I', 'seed_季度安全审计-全厂区',         'L', 'seed_周班长', '1', DATE_SUB(NOW(), INTERVAL 1 DAY),  NULL),

-- H=隐患 + M=中风险
(0, 'H', 'seed_气动工具气管老化隐患',        'M', 'seed_张维修', '1', DATE_SUB(NOW(), INTERVAL 7 DAY),  NULL),
(0, 'H', 'seed_轮组校正台安全防护罩缺失',    'H', 'seed_孙维修', '0', DATE_SUB(NOW(), INTERVAL 2 DAY),  NULL),
(0, 'H', 'seed_化学品存放区通风不足',        'M', 'seed_郑仓管', '0', DATE_SUB(NOW(), INTERVAL 1 DAY),  NULL),
(0, 'H', 'seed_CNC操作区防护门互锁失效',    'H', 'seed_张维修', '0', NOW(),                              NULL),

-- A=事故 + H=高风险
(0, 'A', 'seed_操作工手指夹伤事件',          'H', 'seed_周班长', '2', DATE_SUB(NOW(), INTERVAL 20 DAY), DATE_SUB(NOW(), INTERVAL 18 DAY)),
(0, 'A', 'seed_叉车碰撞货架轻微事故',        'M', 'seed_吴班长', '2', DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_SUB(NOW(), INTERVAL 9 DAY)),
(0, 'A', 'seed_化学品轻微泄漏事件',          'H', 'seed_郑仓管', '1', DATE_SUB(NOW(), INTERVAL 3 DAY),  NULL)
ON DUPLICATE KEY UPDATE `title` = VALUES(`title`);


-- ============================================================================
-- 22. ERP同步日志 — erp_sync_log（覆盖 sync_direction: I/O + sync_status: 0/1）
-- ============================================================================

INSERT INTO `erp_sync_log` (`biz_type`, `biz_id`, `sync_direction`, `sync_status`, `request_data`, `response_data`, `sync_time`) VALUES
-- 成功同步
('ITEM',       'seed_item_mtb_001',       'I', '0',
 JSON_OBJECT('item_code','seed_item_mtb_001','item_name','seed_山地车整车 MTB-X1'),
 JSON_OBJECT('code','200','message','同步成功'),
 DATE_SUB(NOW(), INTERVAL 10 DAY)),

('ITEM',       'seed_item_rb_001',        'I', '0',
 JSON_OBJECT('item_code','seed_item_rb_001','item_name','seed_公路车整车 RB-R1'),
 JSON_OBJECT('code','200','message','同步成功'),
 DATE_SUB(NOW(), INTERVAL 10 DAY)),

('ORDER',      'seed_order_20260701_001', 'I', '0',
 JSON_OBJECT('order_no','seed_order_20260701_001','item_code','seed_item_mtb_001','qty',10),
 JSON_OBJECT('code','200','message','同步成功'),
 DATE_SUB(NOW(), INTERVAL 8 DAY)),

('WORK_ORDER', 'seed_wo_20260707_001',    'O', '0',
 JSON_OBJECT('work_order_no','seed_wo_20260707_001','status','2','completed_qty',8),
 JSON_OBJECT('code','200','message','同步成功'),
 DATE_SUB(NOW(), INTERVAL 6 DAY)),

('INVENTORY',  'SEED-BATCH-20260701',     'O', '0',
 JSON_OBJECT('batch_no','SEED-BATCH-20260701','total_qty',350),
 JSON_OBJECT('code','200','message','同步成功'),
 DATE_SUB(NOW(), INTERVAL 5 DAY)),

-- 失败同步
('ORDER',      'seed_order_20260703_001', 'I', '1',
 JSON_OBJECT('order_no','seed_order_20260703_001','item_code','seed_item_city_001','qty',8),
 JSON_OBJECT('code','500','message','seed_ERP接口超时'),
 DATE_SUB(NOW(), INTERVAL 3 DAY)),

('WORK_ORDER', 'seed_wo_20260709_001',    'O', '1',
 JSON_OBJECT('work_order_no','seed_wo_20260709_001','status','2','completed_qty',15),
 JSON_OBJECT('code','500','message','seed_网络连接失败'),
 DATE_SUB(NOW(), INTERVAL 7 DAY)),

('INVENTORY',  'SEED-BATCH-20260705',     'O', '1',
 JSON_OBJECT('batch_no','SEED-BATCH-20260705','total_qty',30),
 JSON_OBJECT('code','400','message','seed_数据格式不匹配'),
 DATE_SUB(NOW(), INTERVAL 2 DAY)),

('ITEM',       'seed_item_city_001',      'I', '0',
 JSON_OBJECT('item_code','seed_item_city_001','item_name','seed_城市通勤车 CT-C1'),
 JSON_OBJECT('code','200','message','同步成功'),
 DATE_SUB(NOW(), INTERVAL 8 DAY))
ON DUPLICATE KEY UPDATE `biz_id` = VALUES(`biz_id`);


-- ============================================================================
-- 23. 操作日志 — sys_oper_log（覆盖各种操作类型 + status: 0/1）
-- ============================================================================

INSERT INTO `sys_oper_log` (`module`, `oper_type`, `oper_user`, `oper_user_id`, `oper_ip`, `request_method`, `status`, `oper_time`, `error_msg`, `change_summary`) VALUES
-- 成功操作
('seed_基础数据', 'INSERT', 'seed_副管理员', @uid_admin2, '192.168.1.100', 'POST',   '0', DATE_SUB(NOW(), INTERVAL 30 DAY), NULL, 'seed_新增物料: seed_item_mtb_001'),
('seed_生产工单', 'INSERT', 'seed_副管理员', @uid_admin2, '192.168.1.100', 'POST',   '0', DATE_SUB(NOW(), INTERVAL 20 DAY), NULL, 'seed_创建工单: seed_wo_20260707_001'),
('seed_质检管理', 'UPDATE', 'seed_陈质检',   @uid_insp1,  '192.168.1.101', 'PUT',    '0', DATE_SUB(NOW(), INTERVAL 14 DAY), NULL, 'seed_质检合格: seed_qc_20260701_001'),
('seed_设备管理', 'UPDATE', 'seed_张维修',   @uid_mnt1,   '192.168.1.102', 'PUT',    '0', DATE_SUB(NOW(), INTERVAL 14 DAY), NULL, 'seed_维修完成: 扭矩扳手校准'),
('seed_仓储管理', 'INSERT', 'seed_郑仓管',   @uid_wh1,    '192.168.1.103', 'POST',   '0', DATE_SUB(NOW(), INTERVAL 10 DAY), NULL, 'seed_入库: seed_doc_in_20260701_001'),
('seed_安全事件', 'INSERT', 'seed_周班长',   @uid_supv1,  '192.168.1.104', 'POST',   '0', DATE_SUB(NOW(), INTERVAL 7 DAY),  NULL, 'seed_上报隐患: 气管老化'),
('seed_安灯管理', 'UPDATE', 'seed_王工',     @uid_op2,    '192.168.1.105', 'PUT',    '0', DATE_SUB(NOW(), INTERVAL 12 DAY), NULL, 'seed_告警处理完成: seed_andon_20260701_001'),
('seed_用户管理', 'UPDATE', 'seed_副管理员', @uid_admin2, '192.168.1.100', 'PUT',    '0', DATE_SUB(NOW(), INTERVAL 5 DAY),  NULL, 'seed_修改角色权限: operator'),

-- 失败操作
('seed_仓储管理', 'INSERT', 'seed_冯仓管',   @uid_wh2,    '192.168.1.103', 'POST',   '1', DATE_SUB(NOW(), INTERVAL 3 DAY),  'seed_库存数量校验失败',   'seed_出库失败: 库存不足'),
('seed_基础数据', 'DELETE', 'seed_周班长',   @uid_supv1,  '192.168.1.104', 'DELETE', '1', DATE_SUB(NOW(), INTERVAL 1 DAY),  'seed_存在关联工单无法删除','seed_删除物料失败: 有关联数据')
ON DUPLICATE KEY UPDATE `module` = VALUES(`module`);


-- ============================================================================
-- 全部插入完毕
-- ============================================================================

COMMIT;

-- ============================================================================
-- 验证摘要
-- ============================================================================
SELECT '==================== 数据插入完成 ====================' AS '';
SELECT 'base_item',         COUNT(*) AS cnt FROM `base_item`         WHERE `item_code`        LIKE 'seed_%'
UNION ALL SELECT 'base_work_unit',    COUNT(*) FROM `base_work_unit`    WHERE `unit_code`        LIKE 'seed_%'
UNION ALL SELECT 'base_process',      COUNT(*) FROM `base_process`      WHERE `process_code`     LIKE 'seed_%'
UNION ALL SELECT 'base_bom',          COUNT(*) FROM `base_bom`          WHERE `bom_code`         LIKE 'seed_%'
UNION ALL SELECT 'base_route',        COUNT(*) FROM `base_route`        WHERE `route_code`       LIKE 'seed_%'
UNION ALL SELECT 'base_equipment',    COUNT(*) FROM `base_equipment`    WHERE `equipment_code`   LIKE 'seed_%'
UNION ALL SELECT 'pro_work_order',    COUNT(*) FROM `pro_work_order`    WHERE `work_order_no`    LIKE 'seed_%'
UNION ALL SELECT 'pro_work_process',  COUNT(*) FROM `pro_work_process`  WHERE `operator`         LIKE 'seed_%'
UNION ALL SELECT 'wms_location',      COUNT(*) FROM `wms_location`      WHERE `location_code`    LIKE 'seed_%'
UNION ALL SELECT 'wms_inventory',     COUNT(*) FROM `wms_inventory`     WHERE `batch_no`         LIKE 'seed_%'
UNION ALL SELECT 'wms_stock_doc',     COUNT(*) FROM `wms_stock_doc`     WHERE `doc_no`           LIKE 'seed_%'
UNION ALL SELECT 'qms_inspection_item',COUNT(*) FROM `qms_inspection_item` WHERE `item_name`      LIKE 'seed_%'
UNION ALL SELECT 'qms_inspection',    COUNT(*) FROM `qms_inspection`    WHERE `inspection_no`    LIKE 'seed_%'
UNION ALL SELECT 'qms_defect',        COUNT(*) FROM `qms_defect`        WHERE `defect_type`      LIKE 'seed_%'
UNION ALL SELECT 'andon_alert',       COUNT(*) FROM `andon_alert`       WHERE `alert_no`         LIKE 'seed_%'
UNION ALL SELECT 'eqm_maintenance',   COUNT(*) FROM `eqm_maintenance`   WHERE `remark`           LIKE 'seed_%'
UNION ALL SELECT 'eqm_repair_order',  COUNT(*) FROM `eqm_repair_order`  WHERE `fault_desc`       LIKE 'seed_%'
UNION ALL SELECT 'saf_training',      COUNT(*) FROM `saf_training`      WHERE `training_title`   LIKE 'seed_%'
UNION ALL SELECT 'saf_safety_event',  COUNT(*) FROM `saf_safety_event`  WHERE `title`            LIKE 'seed_%'
UNION ALL SELECT 'erp_sync_log',      COUNT(*) FROM `erp_sync_log`      WHERE `biz_id`           LIKE 'seed_%'
UNION ALL SELECT 'sys_oper_log',      COUNT(*) FROM `sys_oper_log`      WHERE `module`           LIKE 'seed_%'
UNION ALL SELECT 'sys_config',        COUNT(*) FROM `sys_config`        WHERE `config_key`       LIKE 'seed_%'
UNION ALL SELECT 'sys_user',          COUNT(*) FROM `sys_user`          WHERE `username`         LIKE 'seed_%';

SELECT '==================== 完成 ====================' AS '';

-- ============================================================================
-- END
-- ============================================================================
