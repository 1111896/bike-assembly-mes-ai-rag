-- ============================================================
-- Migration v3.5: 权限节点 + 角色授权补全
-- 用途：补全状态机新增权限节点 + 质检员缺少的 view-all 权限
-- 可重复执行（ON DUPLICATE KEY UPDATE + NOT EXISTS）
-- 日期：2026-07-17
-- ============================================================

-- ==================== Section A: 新增权限节点 ====================

-- 小程序状态机权限（工序报工模块下）
INSERT INTO sys_menu (menu_id, parent_id, menu_name, path, perms, menu_type, order_num, status) VALUES
(306, 300, '报工',       NULL, 'app:work-process:report',         'F', 6, '0'),
(307, 300, '开始返工',   NULL, 'app:work-process:rework-start',    'F', 7, '0'),
(308, 300, '完成返工',   NULL, 'app:work-process:rework-complete', 'F', 8, '0')
ON DUPLICATE KEY UPDATE menu_name=VALUES(menu_name), perms=VALUES(perms), menu_type=VALUES(menu_type);

-- 管理端状态机权限
INSERT INTO sys_menu (menu_id, parent_id, menu_name, path, perms, menu_type, order_num, status) VALUES
(912, 910, '下达工单', NULL, 'admin:work-order:release', 'F', 2, '0'),
(913, 910, '暂停工单', NULL, 'admin:work-order:pause',   'F', 3, '0'),
(914, 910, '恢复工单', NULL, 'admin:work-order:resume',  'F', 4, '0'),
(915, 910, '取消工单', NULL, 'admin:work-order:cancel',  'F', 5, '0'),
(916, 910, '关闭工单', NULL, 'admin:work-order:close',   'F', 6, '0')
ON DUPLICATE KEY UPDATE menu_name=VALUES(menu_name), perms=VALUES(perms), menu_type=VALUES(menu_type);

INSERT INTO sys_menu (menu_id, parent_id, menu_name, path, perms, menu_type, order_num, status) VALUES
(920, 0, '工序管理', NULL, NULL, 'M', 11, '0'),
(921, 920, '跳过工序',   NULL, 'admin:work-process:skip',     'F', 1, '0'),
(922, 920, '取消工序',   NULL, 'admin:work-process:cancel',   'F', 2, '0'),
(923, 920, '质检通过',   NULL, 'admin:work-process:qc-pass',  'F', 3, '0'),
(924, 920, '质检不通过', NULL, 'admin:work-process:qc-fail',  'F', 4, '0'),
(925, 920, '发起返工',   NULL, 'admin:work-process:rework',   'F', 5, '0')
ON DUPLICATE KEY UPDATE menu_name=VALUES(menu_name), perms=VALUES(perms), menu_type=VALUES(menu_type);

-- ==================== Section B: 管理员自动获得新权限 ====================
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
CROSS JOIN sys_menu m
WHERE r.role_key = 'admin'
  AND m.menu_type = 'F'
  AND m.status = '0'
  AND NOT EXISTS (
    SELECT 1 FROM sys_role_menu rm
    WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id
  );

-- ==================== Section C: 操作员补全权限 ====================
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id FROM sys_role r, sys_menu m
WHERE r.role_key = 'operator' AND m.perms IN (
    'app:work-process:report',
    'app:work-process:rework-start',
    'app:work-process:rework-complete'
) AND NOT EXISTS (
    SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id
);

-- ==================== Section D: 质检员补全权限 ====================
-- 质检员需要 view-all 权限查看工单和工序（用于关联质检任务）
-- 质检员需要 inspection 完整权限链
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id FROM sys_role r, sys_menu m
WHERE r.role_key = 'inspector' AND m.perms IN (
    'app:work-order:view-all',
    'app:work-process:view-all'
) AND NOT EXISTS (
    SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id
);

-- ==================== Section E: 班组长补全新权限 ====================
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id FROM sys_role r, sys_menu m
WHERE r.role_key = 'supervisor' AND m.perms IN (
    'app:work-process:report',
    'app:work-process:rework-start',
    'app:work-process:rework-complete',
    'app:inspection:create',
    'app:inspection:confirm'
) AND NOT EXISTS (
    SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id
);

-- ==================== Section F: 验证 ====================
SELECT '=== 质检员权限清单 ===' AS info;
SELECT m.perms, m.menu_name
FROM sys_menu m
JOIN sys_role_menu rm ON m.menu_id = rm.menu_id
JOIN sys_role r ON rm.role_id = r.role_id AND r.role_key = 'inspector'
ORDER BY m.perms;

SELECT '=== 操作员权限清单 ===' AS info;
SELECT m.perms, m.menu_name
FROM sys_menu m
JOIN sys_role_menu rm ON m.menu_id = rm.menu_id
JOIN sys_role r ON rm.role_id = r.role_id AND r.role_key = 'operator'
ORDER BY m.perms;

-- ==================== DONE ====================
