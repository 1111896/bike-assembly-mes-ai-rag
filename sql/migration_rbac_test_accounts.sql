-- ============================================================
-- Migration: RBAC 测试账号创建
-- 密码需由管理员通过管理端或直接 UPDATE sys_user SET password=... 设置
-- 不输出真实密码到最终报告
-- 可重复执行
-- ============================================================

-- rbac_admin → admin 角色
INSERT INTO sys_user (username, password, nickname, role_id, status, create_time)
SELECT 'rbac_admin', '', 'RBAC管理员', r.role_id, '0', NOW()
FROM sys_role r WHERE r.role_key = 'admin'
AND NOT EXISTS (SELECT 1 FROM sys_user WHERE username = 'rbac_admin');

-- rbac_operator_a → operator 角色
INSERT INTO sys_user (username, password, nickname, role_id, status, create_time)
SELECT 'rbac_operator_a', '', '操作员A', r.role_id, '0', NOW()
FROM sys_role r WHERE r.role_key = 'operator'
AND NOT EXISTS (SELECT 1 FROM sys_user WHERE username = 'rbac_operator_a');

-- rbac_operator_b → operator 角色
INSERT INTO sys_user (username, password, nickname, role_id, status, create_time)
SELECT 'rbac_operator_b', '', '操作员B', r.role_id, '0', NOW()
FROM sys_role r WHERE r.role_key = 'operator'
AND NOT EXISTS (SELECT 1 FROM sys_user WHERE username = 'rbac_operator_b');

-- rbac_inspector → inspector 角色
INSERT INTO sys_user (username, password, nickname, role_id, status, create_time)
SELECT 'rbac_inspector', '', 'RBAC质检员', r.role_id, '0', NOW()
FROM sys_role r WHERE r.role_key = 'inspector'
AND NOT EXISTS (SELECT 1 FROM sys_user WHERE username = 'rbac_inspector');

-- rbac_maintainer → maintainer 角色
INSERT INTO sys_user (username, password, nickname, role_id, status, create_time)
SELECT 'rbac_maintainer', '', 'RBAC维修员', r.role_id, '0', NOW()
FROM sys_role r WHERE r.role_key = 'maintainer'
AND NOT EXISTS (SELECT 1 FROM sys_user WHERE username = 'rbac_maintainer');

-- rbac_supervisor → supervisor 角色
INSERT INTO sys_user (username, password, nickname, role_id, status, create_time)
SELECT 'rbac_supervisor', '', 'RBAC班组长', r.role_id, '0', NOW()
FROM sys_role r WHERE r.role_key = 'supervisor'
AND NOT EXISTS (SELECT 1 FROM sys_user WHERE username = 'rbac_supervisor');

-- rbac_warehouse → warehouse 角色
INSERT INTO sys_user (username, password, nickname, role_id, status, create_time)
SELECT 'rbac_warehouse', '', 'RBAC仓库员', r.role_id, '0', NOW()
FROM sys_role r WHERE r.role_key = 'warehouse'
AND NOT EXISTS (SELECT 1 FROM sys_user WHERE username = 'rbac_warehouse');

-- rbac_no_permission → user 角色（默认无业务权限）
INSERT INTO sys_user (username, password, nickname, role_id, status, create_time)
SELECT 'rbac_no_perm', '', '无权限用户', r.role_id, '0', NOW()
FROM sys_role r WHERE r.role_key = 'user'
AND NOT EXISTS (SELECT 1 FROM sys_user WHERE username = 'rbac_no_perm');

-- ==================== 验证 ====================
SELECT u.user_id, u.username, u.nickname, r.role_name, r.role_key, r.data_scope
FROM sys_user u
LEFT JOIN sys_role r ON u.role_id = r.role_id
WHERE u.username LIKE 'rbac_%'
ORDER BY u.username;

-- 为 operator_a 和 operator_b 创建不同归属数据的指引：
-- 管理员登录后创建分配给不同操作员的工作单：
--   工单 A → assignee_user_id = rbac_operator_a 的 user_id
--   工单 B → assignee_user_id = rbac_operator_b 的 user_id
-- 然后分别创建对应的工序报工记录。
