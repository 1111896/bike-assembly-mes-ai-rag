-- ============================================================
-- Migration: 为 sys_menu 添加管理端动态路由所需字段
-- 可重复执行（使用存储过程安全 ALTER + ON DUPLICATE KEY UPDATE）
-- 不执行 DROP TABLE / TRUNCATE TABLE
-- 兼容 MySQL 5.7+ / 8.0+
-- ============================================================

DROP PROCEDURE IF EXISTS `menu_add_column_if_missing`;

DELIMITER //

CREATE PROCEDURE `menu_add_column_if_missing`(
    IN tbl_name VARCHAR(128),
    IN col_name VARCHAR(128),
    IN col_def  VARCHAR(512)
)
BEGIN
    DECLARE cnt INT DEFAULT 0;
    SELECT COUNT(*) INTO cnt
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = tbl_name
      AND COLUMN_NAME = col_name;

    IF cnt = 0 THEN
        SET @dyn_sql = CONCAT('ALTER TABLE `', tbl_name, '` ADD COLUMN `', col_name, '` ', col_def);
        PREPARE stmt FROM @dyn_sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END //

DELIMITER ;

-- ==================== 添加管理端动态路由字段 ====================
CALL menu_add_column_if_missing('sys_menu', 'component',  "VARCHAR(255) NULL COMMENT '前端组件路径，如 production/workOrder'");
CALL menu_add_column_if_missing('sys_menu', 'icon',       "VARCHAR(64)  NULL COMMENT '菜单图标（Element Plus Icons 名称）'");
CALL menu_add_column_if_missing('sys_menu', 'visible',    "CHAR(1)      NOT NULL DEFAULT '1' COMMENT '是否在侧边栏显示：0=隐藏 1=显示'");
CALL menu_add_column_if_missing('sys_menu', 'keep_alive', "CHAR(1)      NOT NULL DEFAULT '0' COMMENT '是否缓存页面：0=否 1=是'");
CALL menu_add_column_if_missing('sys_menu', 'redirect',   "VARCHAR(255) NULL COMMENT '目录默认跳转路径'");

DROP PROCEDURE IF EXISTS `menu_add_column_if_missing`;

-- ==================== 修改 init.sql 中 sys_menu 表结构以保持同步 ====================
-- (init.sql 是全新安装用的，这里只做字段迁移，不改 init.sql)
-- 如果全新安装，请确保先执行此迁移再导入种子数据。

-- ==================== Section A: 管理端菜单种子数据（目录节点） ====================
-- menu_type: D=目录, C=菜单页, F=按钮/权限
-- 使用 ON DUPLICATE KEY UPDATE 保证可重复执行

-- 系统管理（目录）
INSERT INTO sys_menu (menu_id, parent_id, menu_name, path, component, icon, visible, keep_alive, redirect, perms, menu_type, order_num, status) VALUES
(1000, 0, '系统管理', '/system', 'Layout', 'Setting', '1', '0', '/system/user', NULL, 'D', 1, '0'),
(1001, 1000, '用户管理', 'user', 'system/user', 'User', '1', '0', NULL, 'admin:user:view', 'C', 1, '0'),
(1002, 1000, '角色管理', 'role', 'system/role', 'UserFilled', '1', '1', NULL, 'admin:role:view', 'C', 2, '0'),
(1003, 1000, '菜单管理', 'menu', 'system/menu', 'Menu', '1', '1', NULL, 'admin:permission:manage', 'C', 3, '0'),
(1004, 1000, '参数配置', 'config', 'system/config', 'Tools', '1', '0', NULL, NULL, 'C', 4, '0'),
(1005, 1000, '操作日志', 'oper-log', 'system/operLog', 'Notebook', '1', '0', NULL, NULL, 'C', 5, '0'),
(1006, 1000, 'ERP同步日志', 'erp-sync-log', 'system/erpSyncLog', 'Refresh', '1', '0', NULL, NULL, 'C', 6, '0')
ON DUPLICATE KEY UPDATE menu_name=VALUES(menu_name), path=VALUES(path), component=VALUES(component), icon=VALUES(icon), visible=VALUES(visible), keep_alive=VALUES(keep_alive), redirect=VALUES(redirect), perms=VALUES(perms), menu_type=VALUES(menu_type), order_num=VALUES(order_num), status=VALUES(status);

-- 基础数据（目录）
INSERT INTO sys_menu (menu_id, parent_id, menu_name, path, component, icon, visible, keep_alive, redirect, perms, menu_type, order_num, status) VALUES
(1100, 0, '基础数据', '/base', 'Layout', 'Collection', '1', '0', '/base/item', NULL, 'D', 2, '0'),
(1101, 1100, '物料管理', 'item', 'base/item', 'Box', '1', '1', NULL, NULL, 'C', 1, '0'),
(1102, 1100, '设备台账', 'equipment', 'base/equipment', 'Monitor', '1', '1', NULL, NULL, 'C', 2, '0'),
(1103, 1100, '工序管理', 'process', 'base/process', 'SetUp', '1', '1', NULL, NULL, 'C', 3, '0'),
(1104, 1100, '工作单元', 'work-unit', 'base/workUnit', 'Grid', '1', '0', NULL, NULL, 'C', 4, '0'),
(1105, 1100, 'BOM管理', 'bom', 'base/bom', 'Files', '1', '0', NULL, NULL, 'C', 5, '0'),
(1106, 1100, '工艺路线', 'route', 'base/route', 'Share', '1', '0', NULL, NULL, 'C', 6, '0')
ON DUPLICATE KEY UPDATE menu_name=VALUES(menu_name), path=VALUES(path), component=VALUES(component), icon=VALUES(icon), visible=VALUES(visible), keep_alive=VALUES(keep_alive), redirect=VALUES(redirect), perms=VALUES(perms), menu_type=VALUES(menu_type), order_num=VALUES(order_num), status=VALUES(status);

-- 生产执行（目录）
INSERT INTO sys_menu (menu_id, parent_id, menu_name, path, component, icon, visible, keep_alive, redirect, perms, menu_type, order_num, status) VALUES
(1200, 0, '生产执行', '/production', 'Layout', 'Operation', '1', '0', '/production/work-order', NULL, 'D', 3, '0'),
(1201, 1200, '工单管理', 'work-order', 'production/workOrder', 'Document', '1', '1', NULL, NULL, 'C', 1, '0'),
(1202, 1200, '生产工序', 'work-process', 'production/workProcess', 'Connection', '1', '1', NULL, NULL, 'C', 2, '0'),
(1203, 1200, '安灯告警管理', 'andon-alert', 'production/andonAlert', 'Bell', '1', '1', NULL, NULL, 'C', 3, '0'),
(1204, 1200, '设备保养', 'maintenance', 'production/maintenance', 'Tool', '1', '0', NULL, NULL, 'C', 4, '0'),
(1205, 1200, '设备维修工单', 'repair-order', 'production/repairOrder', 'Wrench', '1', '1', NULL, NULL, 'C', 5, '0'),
(1206, 1200, '安全事件', 'safety-event', 'production/safetyEvent', 'WarningFilled', '1', '0', NULL, NULL, 'C', 6, '0'),
(1207, 1200, '安全培训', 'safety-training', 'production/safetyTraining', 'School', '1', '0', NULL, NULL, 'C', 7, '0')
ON DUPLICATE KEY UPDATE menu_name=VALUES(menu_name), path=VALUES(path), component=VALUES(component), icon=VALUES(icon), visible=VALUES(visible), keep_alive=VALUES(keep_alive), redirect=VALUES(redirect), perms=VALUES(perms), menu_type=VALUES(menu_type), order_num=VALUES(order_num), status=VALUES(status);

-- 仓储管理（目录）
INSERT INTO sys_menu (menu_id, parent_id, menu_name, path, component, icon, visible, keep_alive, redirect, perms, menu_type, order_num, status) VALUES
(1300, 0, '仓储管理', '/warehouse', 'Layout', 'Goods', '1', '0', '/warehouse/location', NULL, 'D', 4, '0'),
(1301, 1300, '库位管理', 'location', 'warehouse/location', 'Location', '1', '0', NULL, NULL, 'C', 1, '0'),
(1302, 1300, '库存台账', 'inventory', 'warehouse/inventory', 'List', '1', '1', NULL, NULL, 'C', 2, '0'),
(1303, 1300, '出入库单', 'stock-doc', 'warehouse/stockDoc', 'Tickets', '1', '0', NULL, NULL, 'C', 3, '0')
ON DUPLICATE KEY UPDATE menu_name=VALUES(menu_name), path=VALUES(path), component=VALUES(component), icon=VALUES(icon), visible=VALUES(visible), keep_alive=VALUES(keep_alive), redirect=VALUES(redirect), perms=VALUES(perms), menu_type=VALUES(menu_type), order_num=VALUES(order_num), status=VALUES(status);

-- 质量管理（目录）
INSERT INTO sys_menu (menu_id, parent_id, menu_name, path, component, icon, visible, keep_alive, redirect, perms, menu_type, order_num, status) VALUES
(1400, 0, '质量管理', '/quality', 'Layout', 'Checked', '1', '0', '/quality/inspection', NULL, 'D', 5, '0'),
(1401, 1400, '质检单', 'inspection', 'quality/inspection', 'Search', '1', '1', NULL, NULL, 'C', 1, '0'),
(1402, 1400, '缺陷管理', 'defect', 'quality/defect', 'Warning', '1', '1', NULL, NULL, 'C', 2, '0'),
(1403, 1400, '质检项管理', 'inspection-item', 'quality/inspectionItem', 'List', '1', '1', NULL, NULL, 'C', 3, '0')
ON DUPLICATE KEY UPDATE menu_name=VALUES(menu_name), path=VALUES(path), component=VALUES(component), icon=VALUES(icon), visible=VALUES(visible), keep_alive=VALUES(keep_alive), redirect=VALUES(redirect), perms=VALUES(perms), menu_type=VALUES(menu_type), order_num=VALUES(order_num), status=VALUES(status);

-- 报表中心（目录）
INSERT INTO sys_menu (menu_id, parent_id, menu_name, path, component, icon, visible, keep_alive, redirect, perms, menu_type, order_num, status) VALUES
(1500, 0, '报表中心', '/report', 'Layout', 'DataAnalysis', '1', '0', '/report/work-order', NULL, 'D', 6, '0'),
(1501, 1500, '生产工单报表', 'work-order', 'report/workOrder', 'Document', '1', '0', NULL, NULL, 'C', 1, '0'),
(1502, 1500, '库存报表', 'inventory', 'report/inventory', 'Goods', '1', '0', NULL, NULL, 'C', 2, '0'),
(1503, 1500, '质量检验报表', 'quality', 'report/quality', 'Checked', '1', '0', NULL, NULL, 'C', 3, '0'),
(1504, 1500, '设备维修报表', 'equipment-repair', 'report/equipmentRepair', 'Monitor', '1', '0', NULL, NULL, 'C', 4, '0'),
(1505, 1500, '安灯告警报表', 'andon', 'report/andon', 'Warning', '1', '0', NULL, NULL, 'C', 5, '0')
ON DUPLICATE KEY UPDATE menu_name=VALUES(menu_name), path=VALUES(path), component=VALUES(component), icon=VALUES(icon), visible=VALUES(visible), keep_alive=VALUES(keep_alive), redirect=VALUES(redirect), perms=VALUES(perms), menu_type=VALUES(menu_type), order_num=VALUES(order_num), status=VALUES(status);

-- 首页
INSERT INTO sys_menu (menu_id, parent_id, menu_name, path, component, icon, visible, keep_alive, redirect, perms, menu_type, order_num, status) VALUES
(1600, 0, '首页', '/dashboard', 'dashboard/index', 'HomeFilled', '1', '0', NULL, NULL, 'C', 0, '0')
ON DUPLICATE KEY UPDATE menu_name=VALUES(menu_name), path=VALUES(path), component=VALUES(component), icon=VALUES(icon), visible=VALUES(visible), keep_alive=VALUES(keep_alive), redirect=VALUES(redirect), perms=VALUES(perms), menu_type=VALUES(menu_type), order_num=VALUES(order_num), status=VALUES(status);

-- ==================== Section B: 管理端按钮权限（F类型） ====================
-- 每个页面至少提供基础的 CRUD 权限码
INSERT INTO sys_menu (menu_id, parent_id, menu_name, path, component, icon, visible, keep_alive, redirect, perms, menu_type, order_num, status) VALUES

-- 用户管理按钮
(10011, 1001, '新增用户', NULL, NULL, NULL, '0', '0', NULL, 'admin:user:manage', 'F', 1, '0'),
(10012, 1001, '修改用户', NULL, NULL, NULL, '0', '0', NULL, 'admin:user:manage', 'F', 2, '0'),
(10013, 1001, '删除用户', NULL, NULL, NULL, '0', '0', NULL, 'admin:user:manage', 'F', 3, '0'),

-- 角色管理按钮
(10021, 1002, '新增角色', NULL, NULL, NULL, '0', '0', NULL, 'admin:role:manage', 'F', 1, '0'),
(10022, 1002, '修改角色', NULL, NULL, NULL, '0', '0', NULL, 'admin:role:manage', 'F', 2, '0'),
(10023, 1002, '删除角色', NULL, NULL, NULL, '0', '0', NULL, 'admin:role:manage', 'F', 3, '0'),
(10024, 1002, '角色授权', NULL, NULL, NULL, '0', '0', NULL, 'admin:role:manage', 'F', 4, '0'),

-- 菜单管理按钮
(10031, 1003, '新增菜单', NULL, NULL, NULL, '0', '0', NULL, 'admin:permission:manage', 'F', 1, '0'),
(10032, 1003, '修改菜单', NULL, NULL, NULL, '0', '0', NULL, 'admin:permission:manage', 'F', 2, '0'),
(10033, 1003, '删除菜单', NULL, NULL, NULL, '0', '0', NULL, 'admin:permission:manage', 'F', 3, '0'),

-- 生产工单按钮
(12011, 1201, '新增工单', NULL, NULL, NULL, '0', '0', NULL, 'admin:work-order:add', 'F', 1, '0'),
(12012, 1201, '修改工单', NULL, NULL, NULL, '0', '0', NULL, 'admin:work-order:edit', 'F', 2, '0'),
(12013, 1201, '删除工单', NULL, NULL, NULL, '0', '0', NULL, 'admin:work-order:delete', 'F', 3, '0'),
(12014, 1201, '指派执行人', NULL, NULL, NULL, '0', '0', NULL, 'admin:work-order:assign', 'F', 4, '0'),

-- 生产工序按钮
(12021, 1202, '新增工序记录', NULL, NULL, NULL, '0', '0', NULL, 'admin:work-process:add', 'F', 1, '0'),
(12022, 1202, '修改工序记录', NULL, NULL, NULL, '0', '0', NULL, 'admin:work-process:edit', 'F', 2, '0'),
(12023, 1202, '删除工序记录', NULL, NULL, NULL, '0', '0', NULL, 'admin:work-process:delete', 'F', 3, '0'),

-- 安灯告警按钮
(12031, 1203, '处理告警', NULL, NULL, NULL, '0', '0', NULL, 'admin:andon:handle', 'F', 1, '0'),
(12032, 1203, '关闭告警', NULL, NULL, NULL, '0', '0', NULL, 'admin:andon:close', 'F', 2, '0'),

-- 设备维修按钮
(12051, 1205, '新增维修单', NULL, NULL, NULL, '0', '0', NULL, 'admin:repair:add', 'F', 1, '0'),
(12052, 1205, '受理维修', NULL, NULL, NULL, '0', '0', NULL, 'admin:repair:accept', 'F', 2, '0'),
(12053, 1205, '完成维修', NULL, NULL, NULL, '0', '0', NULL, 'admin:repair:complete', 'F', 3, '0'),

-- 质检单按钮
(14011, 1401, '新增质检单', NULL, NULL, NULL, '0', '0', NULL, 'admin:inspection:add', 'F', 1, '0'),
(14012, 1401, '修改质检单', NULL, NULL, NULL, '0', '0', NULL, 'admin:inspection:edit', 'F', 2, '0'),
(14013, 1401, '删除质检单', NULL, NULL, NULL, '0', '0', NULL, 'admin:inspection:delete', 'F', 3, '0'),

-- 缺陷管理按钮
(14021, 1402, '新增缺陷', NULL, NULL, NULL, '0', '0', NULL, 'admin:defect:add', 'F', 1, '0'),
(14022, 1402, '修改缺陷', NULL, NULL, NULL, '0', '0', NULL, 'admin:defect:edit', 'F', 2, '0'),
(14023, 1402, '删除缺陷', NULL, NULL, NULL, '0', '0', NULL, 'admin:defect:delete', 'F', 3, '0'),

-- 物料管理按钮
(11011, 1101, '新增物料', NULL, NULL, NULL, '0', '0', NULL, 'admin:item:add', 'F', 1, '0'),
(11012, 1101, '修改物料', NULL, NULL, NULL, '0', '0', NULL, 'admin:item:edit', 'F', 2, '0'),
(11013, 1101, '删除物料', NULL, NULL, NULL, '0', '0', NULL, 'admin:item:delete', 'F', 3, '0'),

-- 设备台账按钮
(11021, 1102, '新增设备', NULL, NULL, NULL, '0', '0', NULL, 'admin:equipment:add', 'F', 1, '0'),
(11022, 1102, '修改设备', NULL, NULL, NULL, '0', '0', NULL, 'admin:equipment:edit', 'F', 2, '0'),
(11023, 1102, '删除设备', NULL, NULL, NULL, '0', '0', NULL, 'admin:equipment:delete', 'F', 3, '0'),

-- 库存台账按钮
(13021, 1302, '修改库存', NULL, NULL, NULL, '0', '0', NULL, 'admin:inventory:edit', 'F', 1, '0'),

-- 报表导出按钮
(15011, 1501, '导出工单报表', NULL, NULL, NULL, '0', '0', NULL, 'admin:report:export', 'F', 1, '0'),
(15021, 1502, '导出库存报表', NULL, NULL, NULL, '0', '0', NULL, 'admin:report:export', 'F', 1, '0'),
(15031, 1503, '导出质量报表', NULL, NULL, NULL, '0', '0', NULL, 'admin:report:export', 'F', 1, '0'),
(15041, 1504, '导出维修报表', NULL, NULL, NULL, '0', '0', NULL, 'admin:report:export', 'F', 1, '0'),
(15051, 1505, '导出安灯报表', NULL, NULL, NULL, '0', '0', NULL, 'admin:report:export', 'F', 1, '0')

ON DUPLICATE KEY UPDATE menu_name=VALUES(menu_name), path=VALUES(path), component=VALUES(component), icon=VALUES(icon), visible=VALUES(visible), keep_alive=VALUES(keep_alive), redirect=VALUES(redirect), perms=VALUES(perms), menu_type=VALUES(menu_type), order_num=VALUES(order_num), status=VALUES(status);

-- ==================== Section C: 更新 init.sql 中已存在的 admin:permission:manage 节点 ====================
-- 将 init.sql 中已有的系统管理权限节点 (menu_id 900-911) 保留，不冲突
-- admin web 菜单使用从 1000+ 开始的 ID 范围，与 mini-app (100-900) 保持隔离

-- ==================== Section D: 管理员自动获得所有管理端菜单权限 ====================
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
CROSS JOIN sys_menu m
WHERE r.role_key = 'admin'
  AND m.menu_type IN ('D', 'C', 'F')
  AND m.status = '0'
  AND m.menu_id >= 1000
  AND NOT EXISTS (
    SELECT 1 FROM sys_role_menu rm
    WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id
  );

-- ==================== DONE ====================
