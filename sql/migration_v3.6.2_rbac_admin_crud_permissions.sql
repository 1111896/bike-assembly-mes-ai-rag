-- ============================================================================
-- migration_v3.6_rbac_admin_crud_permissions.sql
-- 为管理端 CRUD 接口补充权限节点和角色授权
-- 可重复执行（按 perms 查找，不依赖固定 menu_id）
-- ============================================================================

-- ============================================================================
-- Section A: 插入权限节点（按 perms 唯一性判断，避免重复插入）
-- ============================================================================

-- A.1 工单管理 CRUD
INSERT INTO sys_menu (menu_name, perms, menu_type, order_num, status, visible)
SELECT '查看工单', 'admin:work-order:view', 'F', 1, '0', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'admin:work-order:view');

INSERT INTO sys_menu (menu_name, perms, menu_type, order_num, status, visible)
SELECT '管理工单', 'admin:work-order:manage', 'F', 2, '0', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'admin:work-order:manage');

-- A.2 工序管理 CRUD
INSERT INTO sys_menu (menu_name, perms, menu_type, order_num, status, visible)
SELECT '查看工序', 'admin:work-process:view', 'F', 1, '0', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'admin:work-process:view');

INSERT INTO sys_menu (menu_name, perms, menu_type, order_num, status, visible)
SELECT '管理工序', 'admin:work-process:manage', 'F', 2, '0', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'admin:work-process:manage');

-- A.3 质检管理 CRUD
INSERT INTO sys_menu (menu_name, perms, menu_type, order_num, status, visible)
SELECT '查看质检', 'admin:inspection:view', 'F', 1, '0', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'admin:inspection:view');

INSERT INTO sys_menu (menu_name, perms, menu_type, order_num, status, visible)
SELECT '管理质检', 'admin:inspection:manage', 'F', 2, '0', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'admin:inspection:manage');

-- A.4 维修管理 CRUD
INSERT INTO sys_menu (menu_name, perms, menu_type, order_num, status, visible)
SELECT '查看维修', 'admin:repair:view', 'F', 1, '0', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'admin:repair:view');

INSERT INTO sys_menu (menu_name, perms, menu_type, order_num, status, visible)
SELECT '管理维修', 'admin:repair:manage', 'F', 2, '0', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'admin:repair:manage');

-- A.5 保养管理 CRUD
INSERT INTO sys_menu (menu_name, perms, menu_type, order_num, status, visible)
SELECT '查看保养', 'admin:maintenance:view', 'F', 1, '0', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'admin:maintenance:view');

INSERT INTO sys_menu (menu_name, perms, menu_type, order_num, status, visible)
SELECT '管理保养', 'admin:maintenance:manage', 'F', 2, '0', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'admin:maintenance:manage');

-- A.6 设备管理 CRUD
INSERT INTO sys_menu (menu_name, perms, menu_type, order_num, status, visible)
SELECT '查看设备', 'admin:equipment:view', 'F', 1, '0', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'admin:equipment:view');

INSERT INTO sys_menu (menu_name, perms, menu_type, order_num, status, visible)
SELECT '管理设备', 'admin:equipment:manage', 'F', 2, '0', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'admin:equipment:manage');

-- A.7 安灯管理 CRUD
INSERT INTO sys_menu (menu_name, perms, menu_type, order_num, status, visible)
SELECT '查看安灯', 'admin:andon:view', 'F', 1, '0', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'admin:andon:view');

INSERT INTO sys_menu (menu_name, perms, menu_type, order_num, status, visible)
SELECT '管理安灯', 'admin:andon:manage', 'F', 2, '0', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'admin:andon:manage');

-- A.8 消息测试（仅开发环境）
INSERT INTO sys_menu (menu_name, perms, menu_type, order_num, status, visible)
SELECT '消息测试', 'admin:message-test', 'F', 1, '0', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'admin:message-test');

-- ============================================================================
-- Section B: 角色授权
-- 使用 sys_user.role_key 查找角色，按 perms 查找权限，避免固定 ID
-- ============================================================================

-- B.1 管理员（role_key = 'admin'）授予全部新增权限
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
CROSS JOIN sys_menu m
WHERE r.role_key = 'admin'
  AND m.perms IN (
    'admin:work-order:view', 'admin:work-order:manage',
    'admin:work-process:view', 'admin:work-process:manage',
    'admin:inspection:view', 'admin:inspection:manage',
    'admin:repair:view', 'admin:repair:manage',
    'admin:maintenance:view', 'admin:maintenance:manage',
    'admin:equipment:view', 'admin:equipment:manage',
    'admin:andon:view', 'admin:andon:manage',
    'admin:message-test'
  )
  AND NOT EXISTS (
    SELECT 1 FROM sys_role_menu rm
    WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id
  );

-- B.2 计划员/班组长（role_key = 'supervisor'）授予查看权限
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
CROSS JOIN sys_menu m
WHERE r.role_key = 'supervisor'
  AND m.perms IN (
    'admin:work-order:view', 'admin:work-order:manage',
    'admin:work-process:view', 'admin:work-process:manage',
    'admin:inspection:view',
    'admin:repair:view',
    'admin:maintenance:view',
    'admin:equipment:view',
    'admin:andon:view'
  )
  AND NOT EXISTS (
    SELECT 1 FROM sys_role_menu rm
    WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id
  );

-- B.3 质检管理员（role_key = 'inspector' 如有管理角色）授予质检管理权限
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
CROSS JOIN sys_menu m
WHERE r.role_key IN ('inspector', 'quality_manager')
  AND m.perms IN (
    'admin:inspection:view', 'admin:inspection:manage',
    'admin:work-order:view', 'admin:work-process:view'
  )
  AND NOT EXISTS (
    SELECT 1 FROM sys_role_menu rm
    WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id
  );

-- B.4 maintainer 是现场维修人员角色（data_scope=SELF），使用小程序 App 接口
-- 不需要管理端 admin:* 权限。如需设备管理后台角色，应创建独立角色（如 equipment_manager）。
-- 此处不授予 maintainer 任何 admin 权限，遵循最小权限原则。

-- ============================================================================
-- Section C: 验证查询
-- ============================================================================

-- C.1 列出所有新增权限节点
SELECT menu_id, menu_name, perms FROM sys_menu
WHERE perms LIKE 'admin:%' AND perms IN (
    'admin:work-order:view', 'admin:work-order:manage',
    'admin:work-process:view', 'admin:work-process:manage',
    'admin:inspection:view', 'admin:inspection:manage',
    'admin:repair:view', 'admin:repair:manage',
    'admin:maintenance:view', 'admin:maintenance:manage',
    'admin:equipment:view', 'admin:equipment:manage',
    'admin:andon:view', 'admin:andon:manage',
    'admin:message-test'
)
ORDER BY perms;

-- C.2 列出角色授权结果
SELECT r.role_key, r.role_name, GROUP_CONCAT(m.perms ORDER BY m.perms SEPARATOR ', ') AS granted_perms
FROM sys_role_menu rm
INNER JOIN sys_role r ON rm.role_id = r.role_id
INNER JOIN sys_menu m ON rm.menu_id = m.menu_id
WHERE m.perms LIKE 'admin:%' AND m.perms IN (
    'admin:work-order:view', 'admin:work-order:manage',
    'admin:work-process:view', 'admin:work-process:manage',
    'admin:inspection:view', 'admin:inspection:manage',
    'admin:repair:view', 'admin:repair:manage',
    'admin:maintenance:view', 'admin:maintenance:manage',
    'admin:equipment:view', 'admin:equipment:manage',
    'admin:andon:view', 'admin:andon:manage',
    'admin:message-test'
)
GROUP BY r.role_id, r.role_key, r.role_name
ORDER BY r.role_key;
