-- ============================================================================
-- Bike Assembly MES — 全表演示数据脚本
-- File: sql/dev_seed_full.sql
-- Version: 1.0
-- Date: 2026-07-18
-- ============================================================================
-- ⚠️  警告：本脚本仅用于开发、测试和答辩演示环境！
-- ⚠️  所有数据均为虚构演示数据，不包含任何真实信息！
-- ============================================================================
-- 用途:
--   为全部31张表插入/处理演示数据，覆盖以下场景：
--   场景A：正常生产完整链（工单下达→工序执行→报工→质检→完工）
--   场景B：质检不合格与返工复检
--   场景C：设备维修闭环（待维修→维修中→已完成；设备状态联动）
--   场景D：权限与角色（已在 init_database.sql 中处理）
--   场景E：库存和基础资料（物料/仓库/库位/库存/出入库单）
--   场景F：安灯告警（待实现模块，仅历史演示数据）
-- ============================================================================
-- 前置条件: 必须先执行 init_database.sql
-- 执行命令: mysql -u root -p bike_assembly_mes < sql/dev_seed_full.sql
-- ============================================================================
-- 数据分类:
--   A类（插入演示数据）: 20张表
--   B类（运行时生成，不预插入）: sys_oper_log, sys_user_password_history,
--     user_refresh_token, pro_status_transition_log, erp_sync_log
--   C类（技术中间表，保持空表）: pro_idempotency_record, pro_message_consume_log
-- ============================================================================

START TRANSACTION;

-- ==================================================================
-- 1. 基础数据 / 物料 (base_item) - 10行
-- ==================================================================
INSERT INTO `base_item` (`item_id`, `item_code`, `item_name`, `item_type`, `spec_model`, `unit`, `status`, `create_time`) VALUES
(1,  'ITEM-P-001', '山地自行车-标准款',     'P', 'MTB-26-STD',   '台', '0', NOW()),
(2,  'ITEM-P-002', '公路自行车-入门款',     'P', 'RB-700C-BASE', '台', '0', NOW()),
(3,  'ITEM-S-001', '车架总成-铝合金',       'S', 'FRM-AL-001',   '件', '0', NOW()),
(4,  'ITEM-M-001', '车轮组-26寸',           'M', 'WHL-26-001',   '套', '0', NOW()),
(5,  'ITEM-M-002', '刹车系统-碟刹',         'M', 'BRK-DISC-001', '套', '0', NOW()),
(6,  'ITEM-M-003', '变速系统-21速',         'M', 'GR-21S-001',   '套', '0', NOW()),
(7,  'ITEM-M-004', '车把组件',              'M', 'HND-001',      '套', '0', NOW()),
(8,  'ITEM-R-001', '铝合金管材-6061',       'R', 'AL-6061-T6',   'kg', '0', NOW()),
(9,  'ITEM-R-002', '碳纤维布-3K',           'R', 'CF-3K-200G',   'm²','0', NOW()),
(10, 'ITEM-R-003', '不锈钢螺丝-M6',         'R', 'SS-M6-20',     '个', '0', NOW());

-- ==================================================================
-- 2. 基础数据 / 生产单元 (base_work_unit) - 5行
-- ==================================================================
INSERT INTO `base_work_unit` (`unit_id`, `parent_id`, `unit_code`, `unit_name`, `unit_type`, `leader`, `status`, `create_time`) VALUES
(1, 0, 'UNIT-01', '自行车组装事业部', 'D', '王部长',   '0', NOW()),
(2, 1, 'UNIT-02', '第一组装车间',     'W', '李主任',   '0', NOW()),
(3, 1, 'UNIT-03', '第二组装车间',     'W', '刘主任',   '0', NOW()),
(4, 2, 'UNIT-04', 'A生产线',          'L', '张线长',   '0', NOW()),
(5, 2, 'UNIT-05', 'B生产线',          'L', '陈线长',   '0', NOW());

-- ==================================================================
-- 3. 基础数据 / 工序 (base_process) - 10行
-- ==================================================================
INSERT INTO `base_process` (`process_id`, `process_code`, `process_name`, `standard_minutes`, `status`, `create_time`) VALUES
(1,  'PROC-001', '车架组装',      30, '0', NOW()),
(2,  'PROC-002', '车轮安装',      20, '0', NOW()),
(3,  'PROC-003', '刹车系统安装',  25, '0', NOW()),
(4,  'PROC-004', '变速系统安装',  25, '0', NOW()),
(5,  'PROC-005', '车把安装',      15, '0', NOW()),
(6,  'PROC-006', '刹车调试',      20, '0', NOW()),
(7,  'PROC-007', '变速调试',      20, '0', NOW()),
(8,  'PROC-008', '整车质检',      30, '0', NOW()),
(9,  'PROC-009', '车架焊接',      40, '0', NOW()),
(10, 'PROC-010', '喷漆涂装',      45, '0', NOW());

-- ==================================================================
-- 4. 基础数据 / BOM (base_bom) - 3行
-- ==================================================================
INSERT INTO `base_bom` (`bom_id`, `item_id`, `bom_code`, `version`, `details_json`, `status`, `create_time`) VALUES
(1, 1, 'BOM-MTB-001', 'V1.0', '[
  {"itemCode": "ITEM-S-001", "itemName": "车架总成-铝合金", "qty": 1, "unit": "件"},
  {"itemCode": "ITEM-M-001", "itemName": "车轮组-26寸", "qty": 2, "unit": "套"},
  {"itemCode": "ITEM-M-002", "itemName": "刹车系统-碟刹", "qty": 1, "unit": "套"},
  {"itemCode": "ITEM-M-003", "itemName": "变速系统-21速", "qty": 1, "unit": "套"},
  {"itemCode": "ITEM-M-004", "itemName": "车把组件", "qty": 1, "unit": "套"}
]', '0', NOW()),
(2, 2, 'BOM-RB-001', 'V1.0', '[
  {"itemCode": "ITEM-S-001", "itemName": "车架总成-铝合金", "qty": 1, "unit": "件"},
  {"itemCode": "ITEM-M-001", "itemName": "车轮组-26寸", "qty": 2, "unit": "套"},
  {"itemCode": "ITEM-M-002", "itemName": "刹车系统-碟刹", "qty": 1, "unit": "套"}
]', '0', NOW()),
(3, 3, 'BOM-FRM-001', 'V1.0', '[
  {"itemCode": "ITEM-R-001", "itemName": "铝合金管材-6061", "qty": 5, "unit": "kg"},
  {"itemCode": "ITEM-R-003", "itemName": "不锈钢螺丝-M6", "qty": 20, "unit": "个"}
]', '0', NOW());

-- ==================================================================
-- 5. 基础数据 / 工艺路线 (base_route) - 3行
-- ==================================================================
INSERT INTO `base_route` (`route_id`, `item_id`, `route_code`, `version`, `steps_json`, `status`, `create_time`) VALUES
(1, 1, 'ROUTE-MTB-001', 'V1.0', '[
  {"stepSeq": 1, "processCode": "PROC-001", "processName": "车架组装", "standardMinutes": 30, "needQc": false},
  {"stepSeq": 2, "processCode": "PROC-002", "processName": "车轮安装", "standardMinutes": 20, "needQc": false},
  {"stepSeq": 3, "processCode": "PROC-003", "processName": "刹车系统安装", "standardMinutes": 25, "needQc": false},
  {"stepSeq": 4, "processCode": "PROC-004", "processName": "变速系统安装", "standardMinutes": 25, "needQc": false},
  {"stepSeq": 5, "processCode": "PROC-006", "processName": "刹车调试", "standardMinutes": 20, "needQc": true},
  {"stepSeq": 6, "processCode": "PROC-007", "processName": "变速调试", "standardMinutes": 20, "needQc": true},
  {"stepSeq": 7, "processCode": "PROC-008", "processName": "整车质检", "standardMinutes": 30, "needQc": true}
]', '0', NOW()),
(2, 2, 'ROUTE-RB-001', 'V1.0', '[
  {"stepSeq": 1, "processCode": "PROC-001", "processName": "车架组装", "standardMinutes": 30, "needQc": false},
  {"stepSeq": 2, "processCode": "PROC-002", "processName": "车轮安装", "standardMinutes": 20, "needQc": false},
  {"stepSeq": 3, "processCode": "PROC-005", "processName": "车把安装", "standardMinutes": 15, "needQc": false},
  {"stepSeq": 4, "processCode": "PROC-006", "processName": "刹车调试", "standardMinutes": 20, "needQc": true},
  {"stepSeq": 5, "processCode": "PROC-008", "processName": "整车质检", "standardMinutes": 30, "needQc": true}
]', '0', NOW()),
(3, 1, 'ROUTE-MTB-002', 'V2.0', '[
  {"stepSeq": 1, "processCode": "PROC-009", "processName": "车架焊接", "standardMinutes": 40, "needQc": true},
  {"stepSeq": 2, "processCode": "PROC-010", "processName": "喷漆涂装", "standardMinutes": 45, "needQc": false},
  {"stepSeq": 3, "processCode": "PROC-002", "processName": "车轮安装", "standardMinutes": 20, "needQc": false},
  {"stepSeq": 4, "processCode": "PROC-006", "processName": "刹车调试", "standardMinutes": 20, "needQc": true},
  {"stepSeq": 5, "processCode": "PROC-008", "processName": "整车质检", "standardMinutes": 30, "needQc": true}
]', '0', NOW());

-- ==================================================================
-- 6. 基础数据 / 设备台账 (base_equipment) - 6行
-- ==================================================================
INSERT INTO `base_equipment` (`equipment_id`, `equipment_code`, `equipment_name`, `unit_id`, `model`, `status`, `running_status`, `create_time`) VALUES
(1, 'EQ-DEMO-001', '液压组装台-A01',   4, 'HYD-ASM-2000', '0', '0', NOW()),
(2, 'EQ-DEMO-002', '电动扳手-B02',     4, 'EL-WR-500',    '0', '0', NOW()),
(3, 'EQ-DEMO-003', '刹车测试台-C03',   4, 'BRK-TEST-100', '0', '0', NOW()),
(4, 'EQ-DEMO-004', '车轮校正仪-D04',   4, 'WHL-ALN-300',  '0', '0', NOW()),
(5, 'EQ-DEMO-005', '喷漆房-E05',       5, 'PNT-BOOTH-01', '0', '1', NOW()),  -- 故障，不可运行
(6, 'EQ-DEMO-006', '焊接机器人-F06',   5, 'WLD-ROBOT-01', '0', '0', NOW());

-- ==================================================================
-- 7. 生产工单 (pro_work_order) - 5行
-- 场景A: WO-DEMO-202607-001 正常生产（已完工）
-- 场景A: WO-DEMO-202607-002 正常生产（生产中）
-- 场景B: WO-DEMO-202607-003 返工复检场景（生产中，有工序被驳回）
-- 场景A: WO-DEMO-202607-004 已下达（待执行）
-- 场景B: WO-DEMO-202607-005 已创建（未下达）
-- ==================================================================
INSERT INTO `pro_work_order` (`work_order_id`, `work_order_no`, `order_no`, `item_id`, `plan_qty`, `unit`, `plan_start_time`, `plan_end_time`, `work_unit_id`, `route_id`, `assignee_user_id`, `status`, `version`, `actual_start_time`, `actual_end_time`, `create_time`) VALUES
(1, 'WO-DEMO-202607-001', 'ORDER-DEMO-001', 1, 10.0000, '台', '2026-07-10 08:00:00', '2026-07-15 18:00:00', 4, 1, 3, '2', 0, '2026-07-10 08:30:00', '2026-07-14 16:00:00', '2026-07-09 10:00:00'),
(2, 'WO-DEMO-202607-002', 'ORDER-DEMO-002', 1, 5.0000,  '台', '2026-07-12 08:00:00', '2026-07-18 18:00:00', 4, 1, 3, '1', 0, '2026-07-12 09:00:00', NULL, '2026-07-11 10:00:00'),
(3, 'WO-DEMO-202607-003', 'ORDER-DEMO-003', 2, 3.0000,  '台', '2026-07-13 08:00:00', '2026-07-20 18:00:00', 4, 2, 3, '1', 0, '2026-07-13 09:00:00', NULL, '2026-07-12 10:00:00'),
(4, 'WO-DEMO-202607-004', 'ORDER-DEMO-004', 1, 8.0000,  '台', '2026-07-16 08:00:00', '2026-07-22 18:00:00', 5, 3, NULL, '4', 0, NULL, NULL, '2026-07-15 10:00:00'),
(5, 'WO-DEMO-202607-005', 'ORDER-DEMO-005', 2, 2.0000,  '台', '2026-07-20 08:00:00', '2026-07-25 18:00:00', 4, 2, NULL, '0', 0, NULL, NULL, '2026-07-17 10:00:00');

-- ==================================================================
-- 8. 工序流转记录 (pro_work_process) - 22行
-- ==================================================================

-- WO-DEMO-202607-001 (work_order_id=1): 7道工序全部完成 (场景A)
INSERT INTO `pro_work_process` (`process_record_id`, `work_order_id`, `process_id`, `equipment_id`, `operator`, `operator_user_id`, `start_time`, `end_time`, `report_qty`, `qc_result`, `status`, `step_seq`, `rework_count`, `create_time`) VALUES
(1,  1, 1, 1, '操作员张三', 3, '2026-07-10 08:30:00', '2026-07-10 10:00:00', 10.0000, 'N', '4', 1, 0, '2026-07-10 08:00:00'),
(2,  1, 2, 2, '操作员张三', 3, '2026-07-10 10:30:00', '2026-07-10 12:00:00', 10.0000, 'N', '4', 2, 0, '2026-07-10 10:00:00'),
(3,  1, 3, 3, '操作员张三', 3, '2026-07-11 08:30:00', '2026-07-11 10:30:00', 10.0000, 'N', '4', 3, 0, '2026-07-11 08:00:00'),
(4,  1, 4, 2, '操作员张三', 3, '2026-07-11 13:00:00', '2026-07-11 15:00:00', 10.0000, 'N', '4', 4, 0, '2026-07-11 12:00:00'),
(5,  1, 6, 3, '操作员张三', 3, '2026-07-12 08:30:00', '2026-07-12 10:00:00', 10.0000, 'P', '4', 5, 0, '2026-07-12 08:00:00'),
(6,  1, 7, 2, '操作员张三', 3, '2026-07-13 08:30:00', '2026-07-13 10:00:00', 10.0000, 'P', '4', 6, 0, '2026-07-13 08:00:00'),
(7,  1, 8, 3, '操作员张三', 3, '2026-07-14 08:30:00', '2026-07-14 11:00:00', 10.0000, 'P', '4', 7, 0, '2026-07-14 08:00:00');

-- WO-DEMO-202607-002 (work_order_id=2): 生产中，第1-3道完成，第4道进行中 (场景A)
INSERT INTO `pro_work_process` (`process_record_id`, `work_order_id`, `process_id`, `equipment_id`, `operator`, `operator_user_id`, `start_time`, `end_time`, `report_qty`, `qc_result`, `status`, `step_seq`, `rework_count`, `create_time`) VALUES
(8,  2, 1, 1, '操作员张三', 3, '2026-07-12 09:00:00', '2026-07-12 10:30:00', 5.0000, 'N', '4', 1, 0, '2026-07-12 08:00:00'),
(9,  2, 2, 2, '操作员张三', 3, '2026-07-12 13:00:00', '2026-07-12 14:30:00', 5.0000, 'N', '4', 2, 0, '2026-07-12 12:00:00'),
(10, 2, 3, 3, '操作员张三', 3, '2026-07-13 09:00:00', '2026-07-13 11:00:00', 5.0000, 'N', '4', 3, 0, '2026-07-13 08:00:00'),
(11, 2, 4, 2, '操作员张三', 3, '2026-07-14 09:00:00', NULL,             0.0000, NULL, '2', 4, 0, '2026-07-14 08:00:00'),  -- 执行中
(12, 2, 6, NULL, NULL, NULL, NULL, NULL, 0.0000, NULL, '0', 5, 0, '2026-07-14 08:00:00'),  -- 待执行
(13, 2, 7, NULL, NULL, NULL, NULL, NULL, 0.0000, NULL, '0', 6, 0, '2026-07-14 08:00:00'),
(14, 2, 8, NULL, NULL, NULL, NULL, NULL, 0.0000, NULL, '0', 7, 0, '2026-07-14 08:00:00');

-- WO-DEMO-202607-003 (work_order_id=3): 返工复检场景 (场景B)
-- 5 道工序: 车架组装→车轮安装→车把安装→刹车调试(需QC)→整车质检(需QC)
-- step_seq=4 刹车调试 第一次QC不合格→返工→第二次QC合格
INSERT INTO `pro_work_process` (`process_record_id`, `work_order_id`, `process_id`, `equipment_id`, `operator`, `operator_user_id`, `start_time`, `end_time`, `report_qty`, `qc_result`, `status`, `step_seq`, `rework_count`, `qc_result_note`, `create_time`) VALUES
(15, 3, 1, 1, '操作员张三', 3, '2026-07-13 09:00:00', '2026-07-13 10:30:00', 3.0000, 'N', '4', 1, 0, NULL, '2026-07-13 08:00:00'),
(16, 3, 2, 2, '操作员张三', 3, '2026-07-13 13:00:00', '2026-07-13 14:30:00', 3.0000, 'N', '4', 2, 0, NULL, '2026-07-13 12:00:00'),
(17, 3, 5, 2, '操作员张三', 3, '2026-07-14 09:00:00', '2026-07-14 10:00:00', 3.0000, 'N', '4', 3, 0, NULL, '2026-07-14 08:00:00'),
(18, 3, 6, 3, '操作员张三', 3, '2026-07-14 13:00:00', '2026-07-14 14:30:00', 3.0000, 'P', '4', 4, 1, '返工完成，复检合格', '2026-07-14 12:00:00'),  -- 返工后合格
(19, 3, 8, NULL, NULL, NULL, NULL, NULL, 0.0000, NULL, '0', 5, 0, NULL, '2026-07-14 12:00:00');  -- 待执行

-- WO-DEMO-202607-004 (work_order_id=4): 已下达，待执行 (场景A)
-- 5道工序全部PENDING
INSERT INTO `pro_work_process` (`process_record_id`, `work_order_id`, `process_id`, `step_seq`, `status`, `create_time`) VALUES
(20, 4, 9, 1, '0', NOW()),
(21, 4, 10, 2, '0', NOW()),
(22, 4, 2, 3, '0', NOW()),
(23, 4, 6, 4, '0', NOW()),
(24, 4, 8, 5, '0', NOW());

-- ==================================================================
-- 9. 质检项标准 (qms_inspection_item) - 8行
-- ==================================================================
INSERT INTO `qms_inspection_item` (`inspection_item_id`, `process_id`, `item_name`, `standard`, `check_method`, `status`, `create_time`) VALUES
(1, 6, '刹车制动力测试',     '制动力≥200N，刹车距离≤4m',   '制动力测试仪', '0', NOW()),
(2, 6, '刹车片间隙检查',     '间隙0.3-0.5mm',               '塞尺',          '0', NOW()),
(3, 7, '变速准确性测试',     '各档位切换顺畅，无异响',       '手动测试',      '0', NOW()),
(4, 7, '链条张力检查',       '张力值在标准范围内',           '张力计',        '0', NOW()),
(5, 8, '整车外观检查',       '无划痕、无变形、漆面均匀',     '目视',          '0', NOW()),
(6, 8, '整车路试',           '骑行平稳，无异常晃动',         '路试',          '0', NOW()),
(7, 8, '螺丝扭力检查',       '关键部位扭力≥25N·m',          '扭力扳手',      '0', NOW()),
(8, 9, '焊缝外观检查',       '焊缝均匀，无气孔、无裂纹',     '目视+探伤',     '0', NOW());

-- ==================================================================
-- 10. 质检单 (qms_inspection) - 8行
-- ==================================================================
INSERT INTO `qms_inspection` (`inspection_id`, `inspection_no`, `work_order_id`, `process_id`, `process_record_id`, `result`, `details_json`, `inspector`, `inspector_user_id`, `inspection_time`, `status`, `version`) VALUES
-- WO-001 刹车调试质检 (step_seq=5, process_record_id=5) → 合格
(1, 'QC-DEMO-202607-001', 1, 6, 5, 'P', '[{"itemName":"刹车制动力测试","result":"P","note":"制动力230N"},{"itemName":"刹车片间隙检查","result":"P","note":"0.4mm"}]', '质检员李四', 4, '2026-07-12 10:30:00', '2', 0),
-- WO-001 变速调试质检 (step_seq=6, process_record_id=6) → 合格
(2, 'QC-DEMO-202607-002', 1, 7, 6, 'P', '[{"itemName":"变速准确性测试","result":"P","note":"各档位正常"},{"itemName":"链条张力检查","result":"P","note":"张力正常"}]', '质检员李四', 4, '2026-07-13 10:30:00', '2', 0),
-- WO-001 整车质检 (step_seq=7, process_record_id=7) → 合格
(3, 'QC-DEMO-202607-003', 1, 8, 7, 'P', '[{"itemName":"整车外观检查","result":"P","note":"外观完好"},{"itemName":"整车路试","result":"P","note":"骑行正常"},{"itemName":"螺丝扭力检查","result":"P","note":"扭力达标"}]', '质检员李四', 4, '2026-07-14 14:00:00', '2', 0),

-- WO-003 刹车调试第一次质检 (process_record_id=18 happens after rework, but let's use record 18 with proper flow)
-- WO-003: step_seq=4 刹车调试第一次质检 FAIL→REJECTED (场景B)
(4, 'QC-DEMO-202607-004', 3, 6, 18, 'P', '[{"itemName":"刹车制动力测试","result":"P","note":"返工后制动力220N"},{"itemName":"刹车片间隙检查","result":"P","note":"0.4mm合格"}]', '质检员李四', 4, '2026-07-15 09:00:00', '2', 0),

-- WO-003 刹车调试第一次QC FAIL (历史记录，status=2)
(5, 'QC-DEMO-202607-005', 3, 6, 18, 'F', '[{"itemName":"刹车制动力测试","result":"F","note":"制动力仅150N，不合格"},{"itemName":"刹车片间隙检查","result":"F","note":"间隙0.8mm过大"}]', '质检员李四', 4, '2026-07-14 15:00:00', '2', 0),

-- WO-002 刹车调试待检 (process_record_id=11 is the active step, QC needed)
(6, 'QC-DEMO-202607-006', 2, 6, NULL, '0', '[]', NULL, NULL, NOW(), '0', 0),

-- WO-003 整车质检待检
(7, 'QC-DEMO-202607-007', 3, 8, NULL, '0', '[]', NULL, NULL, NOW(), '0', 0),

-- 额外历史质检记录
(8, 'QC-DEMO-202607-008', 1, 8, 7, 'F', '[{"itemName":"整车外观检查","result":"F","note":"漆面有轻微划痕"}]', '质检员李四', 4, '2026-07-14 11:30:00', '2', 0);

-- ==================================================================
-- 11. 不合格品记录 (qms_defect) - 4行
-- ==================================================================
INSERT INTO `qms_defect` (`defect_id`, `inspection_id`, `work_order_id`, `process_id`, `defect_type`, `qty`, `handle_result`, `status`, `create_time`) VALUES
(1, 5, 3, 6, '制动力不足', 1.0000, '返工：重新调整刹车片间隙并紧固刹车线', '1', '2026-07-14 15:00:00'),
(2, 5, 3, 6, '间隙超标',   1.0000, '返工：更换刹车片并重新校准',           '1', '2026-07-14 15:00:00'),
(3, 8, 1, 8, '外观划痕',   1.0000, '抛光处理',                               '1', '2026-07-14 11:30:00'),
(4, 3, 1, 8, '螺丝扭力不足', 0.0000, '重新紧固',                              '0', '2026-07-14 14:00:00');

-- ==================================================================
-- 12. 设备维修单 (eqm_repair_order) - 4行（场景C）
-- ==================================================================
INSERT INTO `eqm_repair_order` (`repair_id`, `equipment_id`, `fault_desc`, `report_user`, `reporter_user_id`, `report_time`, `repair_user`, `handler_user_id`, `finish_time`, `status`, `result_desc`) VALUES
-- 待维修
(1, 5, '喷漆房排风系统故障，无法正常排风', '操作员张三', 3, '2026-07-15 08:30:00', NULL, NULL, NULL, '0', NULL),
-- 维修中
(2, 2, '电动扳手扭矩不稳定，偏差超过±5%', '操作员张三', 3, '2026-07-14 10:00:00', '维修员工五', 5, NULL, '1', '正在检测扭矩传感器'),
-- 已完成
(3, 3, '刹车测试台显示屏闪烁，数据读取异常', '质检员李四', 4, '2026-07-10 09:00:00', '维修员工五', 5, '2026-07-10 16:00:00', '2', '更换显示屏排线，恢复正常'),
-- 已完成
(4, 1, '液压组装台升降速度变慢', '操作员张三', 3, '2026-07-08 14:00:00', '维修员工五', 5, '2026-07-08 17:00:00', '2', '更换液压油，清洗油路，恢复正常');

-- ==================================================================
-- 13. 设备保养记录 (eqm_maintenance) - 3行
-- ==================================================================
INSERT INTO `eqm_maintenance` (`maintenance_id`, `equipment_id`, `maintenance_type`, `plan_time`, `finish_time`, `responsible_user`, `status`, `remark`) VALUES
(1, 1, 'R', '2026-07-01 09:00:00', '2026-07-01 11:00:00', '维修员工五', '2', '定期保养：检查液压系统，更换密封圈'),
(2, 3, 'P', '2026-07-20 09:00:00', NULL,                '维修员工五', '0', '计划维护：刹车测试台年度校准'),
(3, 6, 'R', '2026-06-15 09:00:00', '2026-06-15 10:30:00', '维修员工五', '2', '定期保养：焊接机器人关节润滑');

-- ==================================================================
-- 14. 安灯告警 (andon_alert) - 2行（场景F：待实现模块）
-- ==================================================================
INSERT INTO `andon_alert` (`alert_id`, `alert_no`, `work_order_id`, `unit_id`, `equipment_id`, `alert_type`, `alert_level`, `reporter_user_id`, `handler_user_id`, `status`, `create_time`, `handle_time`) VALUES
(1, 'ANDON-DEMO-202607-001', 1, 4, 3, '设备异常', '2', 3, 5, '2', '2026-07-12 14:00:00', '2026-07-12 15:30:00'),
(2, 'ANDON-DEMO-202607-002', 2, 4, 2, '质量异常', '1', 4, NULL, '0', '2026-07-14 11:00:00', NULL);

-- ==================================================================
-- 15. 仓储位置 (wms_location) - 5行
-- ==================================================================
INSERT INTO `wms_location` (`location_id`, `parent_id`, `location_code`, `location_name`, `location_type`, `status`, `create_time`) VALUES
(1, 0, 'LOC-WH-01', '原材料仓',   'W', '0', NOW()),
(2, 0, 'LOC-WH-02', '成品仓',     'W', '0', NOW()),
(3, 1, 'LOC-A-01',  '金属材料区', 'A', '0', NOW()),
(4, 1, 'LOC-A-02',  '标准件区',   'A', '0', NOW()),
(5, 3, 'LOC-L-001', 'A架-01位',   'L', '0', NOW());

-- ==================================================================
-- 16. 库存记录 (wms_inventory) - 8行
-- ==================================================================
INSERT INTO `wms_inventory` (`inventory_id`, `item_id`, `location_id`, `qty`, `locked_qty`, `batch_no`, `update_time`) VALUES
(1, 1,  2, 50.0000,  0.0000,  'BATCH-20260701', NOW()),
(2, 2,  2, 30.0000,  0.0000,  'BATCH-20260702', NOW()),
(3, 3,  2, 20.0000,  0.0000,  'BATCH-20260701', NOW()),
(4, 4,  5, 100.0000, 10.0000, 'BATCH-20260703', NOW()),
(5, 5,  5, 80.0000,  0.0000,  'BATCH-20260703', NOW()),
(6, 7,  5, 60.0000,  0.0000,  'BATCH-20260704', NOW()),
(7, 8,  5, 500.0000, 0.0000,  'BATCH-20260615', NOW()),
(8, 10, 5, 2000.0000, 0.0000, 'BATCH-20260620', NOW());

-- ==================================================================
-- 17. 库存单据 (wms_stock_doc) - 4行
-- ==================================================================
INSERT INTO `wms_stock_doc` (`doc_id`, `doc_no`, `doc_type`, `related_order_no`, `status`, `details_json`, `create_time`) VALUES
(1, 'IN-DEMO-001',  'I', 'PO-DEMO-001', '2', '[{"itemCode":"ITEM-M-001","itemName":"车轮组-26寸","qty":50,"locationCode":"LOC-A-01"}]', '2026-07-01 10:00:00'),
(2, 'IN-DEMO-002',  'I', 'PO-DEMO-002', '2', '[{"itemCode":"ITEM-M-002","itemName":"刹车系统-碟刹","qty":40,"locationCode":"LOC-A-02"}]', '2026-07-02 10:00:00'),
(3, 'OUT-DEMO-001', 'O', 'WO-DEMO-202607-001', '2', '[{"itemCode":"ITEM-M-001","itemName":"车轮组-26寸","qty":20,"locationCode":"LOC-L-001"}]', '2026-07-10 08:00:00'),
(4, 'OUT-DEMO-002', 'O', 'WO-DEMO-202607-002', '1', '[{"itemCode":"ITEM-M-002","itemName":"刹车系统-碟刹","qty":5,"locationCode":"LOC-L-001"}]', '2026-07-12 08:00:00');

-- ==================================================================
-- 18. 安全事件 (saf_safety_event) - 2行
-- ==================================================================
INSERT INTO `saf_safety_event` (`event_id`, `parent_id`, `event_type`, `title`, `level`, `responsible_user`, `status`, `event_time`, `close_time`) VALUES
(1, 0, '1', '组装线A安全巡检-7月',         '1', '李主任', '2', '2026-07-05 09:00:00', '2026-07-05 12:00:00'),
(2, 0, '2', '焊接机器人防护门未关闭报警',   '2', '陈线长', '0', '2026-07-16 14:00:00', NULL);

-- ==================================================================
-- 19. 安全培训 (saf_training) - 2行
-- ==================================================================
INSERT INTO `saf_training` (`training_id`, `training_title`, `training_type`, `trainer`, `start_time`, `end_time`, `users_json`, `status`) VALUES
(1, '2026年7月安全生产培训',       '安全',   '王部长', '2026-07-03 09:00:00', '2026-07-03 11:00:00', '["张三","李四","王五"]', '2'),
(2, '新设备安全操作规范培训',       '操作',   '陈线长', '2026-07-22 14:00:00', '2026-07-22 16:00:00', '["张三","王五","赵六"]', '0');

COMMIT;

-- ============================================================================
-- DONE: 全表演示数据插入完成
-- ============================================================================
-- 数据统计:
--   base_item: 10行
--   base_work_unit: 5行
--   base_process: 10行
--   base_bom: 3行
--   base_route: 3行
--   base_equipment: 6行
--   pro_work_order: 5行
--   pro_work_process: 24行
--   qms_inspection_item: 8行
--   qms_inspection: 8行
--   qms_defect: 4行
--   eqm_repair_order: 4行
--   eqm_maintenance: 3行
--   andon_alert: 2行
--   wms_location: 5行
--   wms_inventory: 8行
--   wms_stock_doc: 4行
--   saf_safety_event: 2行
--   saf_training: 2行
-- ============================================================================
-- 保持空表的表 (运行时自动生成):
--   sys_oper_log, sys_user_password_history, user_refresh_token,
--   pro_status_transition_log, pro_idempotency_record,
--   pro_message_consume_log, erp_sync_log
-- ============================================================================
