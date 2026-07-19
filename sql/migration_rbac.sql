-- ============================================================
-- Migration: RBAC 权限体系 + 数据范围 + 用户归属字段
-- 可重复执行（使用存储过程安全 ALTER + ON DUPLICATE KEY UPDATE）
-- 不执行 DROP TABLE / TRUNCATE TABLE
-- 兼容 MySQL 5.7+ / 8.0+
-- ============================================================

-- ==================== 安全 ALTER 辅助存储过程 ====================
-- 用于安全添加列（列不存在时才添加）

DROP PROCEDURE IF EXISTS `rbac_add_column_if_missing`;
DROP PROCEDURE IF EXISTS `rbac_add_index_if_missing`;

DELIMITER //

CREATE PROCEDURE `rbac_add_column_if_missing`(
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

CREATE PROCEDURE `rbac_add_index_if_missing`(
    IN tbl_name   VARCHAR(128),
    IN idx_name   VARCHAR(128),
    IN idx_cols   VARCHAR(512)
)
BEGIN
    DECLARE cnt INT DEFAULT 0;
    SELECT COUNT(*) INTO cnt
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = tbl_name
      AND INDEX_NAME = idx_name;

    IF cnt = 0 THEN
        SET @dyn_sql = CONCAT('CREATE INDEX `', idx_name, '` ON `', tbl_name, '` (', idx_cols, ')');
        PREPARE stmt FROM @dyn_sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END //

DELIMITER ;

-- ==================== Section A: sys_role 添加 data_scope ====================
CALL rbac_add_column_if_missing('sys_role', 'data_scope', "VARCHAR(16) NOT NULL DEFAULT 'SELF' COMMENT '数据范围: ALL=全部 SELF=本人'");
UPDATE sys_role SET data_scope = 'ALL' WHERE role_key = 'admin';

-- ==================== Section B: 创建 sys_role_menu 关联表 ====================
CREATE TABLE IF NOT EXISTS sys_role_menu (
    role_menu_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    role_id      BIGINT NOT NULL COMMENT '角色ID',
    menu_id      BIGINT NOT NULL COMMENT '菜单/权限ID',
    PRIMARY KEY (role_menu_id),
    UNIQUE KEY uk_role_menu (role_id, menu_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='角色-菜单/权限关联表';

-- 如果 table 是新建的，添加 FK；如果已存在且没有 FK，也添加
-- (init.sql 通过 ALTER TABLE 单独添加 FK，所以这里做一次安全的尝试)
SET @fk_cnt = 0;
SELECT COUNT(*) INTO @fk_cnt
FROM information_schema.KEY_COLUMN_USAGE
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'sys_role_menu'
  AND CONSTRAINT_NAME = 'fk_srm_role_id';

SET @dyn_fk1 = NULL;
IF @fk_cnt = 0 THEN
    SET @dyn_fk1 = 'ALTER TABLE sys_role_menu ADD CONSTRAINT fk_srm_role_id FOREIGN KEY (role_id) REFERENCES sys_role(role_id)';
    PREPARE stmt FROM @dyn_fk1;
    EXECUTE stmt;
    DEALLOCATE PREPARE stmt;
END IF;

SET @fk_cnt2 = 0;
SELECT COUNT(*) INTO @fk_cnt2
FROM information_schema.KEY_COLUMN_USAGE
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'sys_role_menu'
  AND CONSTRAINT_NAME = 'fk_srm_menu_id';

IF @fk_cnt2 = 0 THEN
    SET @dyn_fk2 = 'ALTER TABLE sys_role_menu ADD CONSTRAINT fk_srm_menu_id FOREIGN KEY (menu_id) REFERENCES sys_menu(menu_id)';
    PREPARE stmt FROM @dyn_fk2;
    EXECUTE stmt;
    DEALLOCATE PREPARE stmt;
END IF;

-- ==================== Section C: 业务表 user_id 字段 ====================
CALL rbac_add_column_if_missing('pro_work_order', 'assignee_user_id', 'BIGINT NULL COMMENT \'指派执行人ID\'');
CALL rbac_add_column_if_missing('pro_work_process', 'operator_user_id', 'BIGINT NULL COMMENT \'操作人ID\'');
CALL rbac_add_column_if_missing('qms_inspection', 'inspector_user_id', 'BIGINT NULL COMMENT \'检验人ID\'');
CALL rbac_add_column_if_missing('andon_alert', 'reporter_user_id', 'BIGINT NULL COMMENT \'上报人ID\'');
CALL rbac_add_column_if_missing('andon_alert', 'handler_user_id', 'BIGINT NULL COMMENT \'处理人ID\'');
CALL rbac_add_column_if_missing('eqm_repair_order', 'reporter_user_id', 'BIGINT NULL COMMENT \'报修人ID\'');
CALL rbac_add_column_if_missing('eqm_repair_order', 'handler_user_id', 'BIGINT NULL COMMENT \'维修人ID\'');

-- ==================== Section D: 索引 ====================
CALL rbac_add_index_if_missing('pro_work_order', 'idx_pwo_assignee', 'assignee_user_id');
CALL rbac_add_index_if_missing('pro_work_process', 'idx_pwp_operator', 'operator_user_id');
CALL rbac_add_index_if_missing('qms_inspection', 'idx_qi_inspector', 'inspector_user_id');
CALL rbac_add_index_if_missing('andon_alert', 'idx_aa_reporter', 'reporter_user_id');
CALL rbac_add_index_if_missing('andon_alert', 'idx_aa_handler', 'handler_user_id');
CALL rbac_add_index_if_missing('eqm_repair_order', 'idx_ero_reporter', 'reporter_user_id');
CALL rbac_add_index_if_missing('eqm_repair_order', 'idx_ero_handler', 'handler_user_id');
CALL rbac_add_index_if_missing('sys_menu', 'idx_sm_perms', 'perms');

-- ==================== Section E: sys_oper_log 扩展字段 ====================
CALL rbac_add_column_if_missing('sys_oper_log', 'oper_user_id', 'BIGINT NULL COMMENT \'操作用户ID\' AFTER `oper_user`');
CALL rbac_add_column_if_missing('sys_oper_log', 'change_summary', "VARCHAR(500) NULL COMMENT '变更摘要' AFTER `error_msg`");

-- ==================== 清理存储过程 ====================
DROP PROCEDURE IF EXISTS `rbac_add_column_if_missing`;
DROP PROCEDURE IF EXISTS `rbac_add_index_if_missing`;

-- ==================== Section F: 种子权限节点 ====================
-- menu_type: F = 按钮/操作权限, C = 页面, M = 目录

-- 首页
INSERT INTO sys_menu (menu_id, parent_id, menu_name, path, perms, menu_type, order_num, status) VALUES
(100, 0, '首页', NULL, NULL, 'M', 1, '0'),
(101, 100, '查看首页', NULL, 'app:home:view', 'F', 1, '0')
ON DUPLICATE KEY UPDATE menu_name=VALUES(menu_name), perms=VALUES(perms), menu_type=VALUES(menu_type);

-- 工单
INSERT INTO sys_menu (menu_id, parent_id, menu_name, path, perms, menu_type, order_num, status) VALUES
(200, 0, '工单', NULL, NULL, 'M', 2, '0'),
(201, 200, '查看本人', NULL, 'app:work-order:view', 'F', 1, '0'),
(202, 200, '查看全部', NULL, 'app:work-order:view-all', 'F', 2, '0')
ON DUPLICATE KEY UPDATE menu_name=VALUES(menu_name), perms=VALUES(perms), menu_type=VALUES(menu_type);

-- 工序报工
INSERT INTO sys_menu (menu_id, parent_id, menu_name, path, perms, menu_type, order_num, status) VALUES
(300, 0, '工序报工', NULL, NULL, 'M', 3, '0'),
(301, 300, '查看本人', NULL, 'app:work-process:view', 'F', 1, '0'),
(302, 300, '查看全部', NULL, 'app:work-process:view-all', 'F', 2, '0'),
(303, 300, '新建报工', NULL, 'app:work-process:create', 'F', 3, '0'),
(304, 300, '开始工序', NULL, 'app:work-process:start', 'F', 4, '0'),
(305, 300, '完成工序', NULL, 'app:work-process:complete', 'F', 5, '0')
ON DUPLICATE KEY UPDATE menu_name=VALUES(menu_name), perms=VALUES(perms), menu_type=VALUES(menu_type);

-- 质量检验
INSERT INTO sys_menu (menu_id, parent_id, menu_name, path, perms, menu_type, order_num, status) VALUES
(400, 0, '质量检验', NULL, NULL, 'M', 4, '0'),
(401, 400, '查看本人', NULL, 'app:inspection:view', 'F', 1, '0'),
(402, 400, '查看全部', NULL, 'app:inspection:view-all', 'F', 2, '0'),
(403, 400, '录入检验', NULL, 'app:inspection:create', 'F', 3, '0'),
(404, 400, '确认结果', NULL, 'app:inspection:confirm', 'F', 4, '0')
ON DUPLICATE KEY UPDATE menu_name=VALUES(menu_name), perms=VALUES(perms), menu_type=VALUES(menu_type);

-- 安灯告警（含新增的 view-pending）
INSERT INTO sys_menu (menu_id, parent_id, menu_name, path, perms, menu_type, order_num, status) VALUES
(500, 0, '安灯告警', NULL, NULL, 'M', 5, '0'),
(501, 500, '查看本人', NULL, 'app:andon:view', 'F', 1, '0'),
(502, 500, '查看全部', NULL, 'app:andon:view-all', 'F', 2, '0'),
(503, 500, '上报告警', NULL, 'app:andon:create', 'F', 3, '0'),
(504, 500, '处理告警', NULL, 'app:andon:handle', 'F', 4, '0'),
(505, 500, '关闭告警', NULL, 'app:andon:close', 'F', 5, '0'),
(506, 500, '查看待处理', NULL, 'app:andon:view-pending', 'F', 6, '0')
ON DUPLICATE KEY UPDATE menu_name=VALUES(menu_name), perms=VALUES(perms), menu_type=VALUES(menu_type);

-- 设备报修（含新增的 view-pending）
INSERT INTO sys_menu (menu_id, parent_id, menu_name, path, perms, menu_type, order_num, status) VALUES
(600, 0, '设备报修', NULL, NULL, 'M', 6, '0'),
(601, 600, '查看本人', NULL, 'app:repair:view', 'F', 1, '0'),
(602, 600, '查看全部', NULL, 'app:repair:view-all', 'F', 2, '0'),
(603, 600, '提交报修', NULL, 'app:repair:create', 'F', 3, '0'),
(604, 600, '受理维修', NULL, 'app:repair:accept', 'F', 4, '0'),
(605, 600, '完成维修', NULL, 'app:repair:complete', 'F', 5, '0'),
(606, 600, '查看待处理', NULL, 'app:repair:view-pending', 'F', 6, '0')
ON DUPLICATE KEY UPDATE menu_name=VALUES(menu_name), perms=VALUES(perms), menu_type=VALUES(menu_type);

-- 库存查询
INSERT INTO sys_menu (menu_id, parent_id, menu_name, path, perms, menu_type, order_num, status) VALUES
(700, 0, '库存查询', NULL, NULL, 'M', 7, '0'),
(701, 700, '查看库存', NULL, 'app:inventory:view', 'F', 1, '0')
ON DUPLICATE KEY UPDATE menu_name=VALUES(menu_name), perms=VALUES(perms), menu_type=VALUES(menu_type);

-- 管理端权限（新增工单指派）
INSERT INTO sys_menu (menu_id, parent_id, menu_name, path, perms, menu_type, order_num, status) VALUES
(900, 0, '系统管理', NULL, NULL, 'M', 9, '0'),
(901, 900, '查看用户', NULL, 'admin:user:view', 'F', 1, '0'),
(902, 900, '管理用户', NULL, 'admin:user:manage', 'F', 2, '0'),
(903, 900, '查看角色', NULL, 'admin:role:view', 'F', 3, '0'),
(904, 900, '管理角色', NULL, 'admin:role:manage', 'F', 4, '0'),
(905, 900, '权限配置', NULL, 'admin:permission:manage', 'F', 5, '0'),
(910, 0, '工单管理', NULL, NULL, 'M', 10, '0'),
(911, 910, '指派执行人', NULL, 'admin:work-order:assign', 'F', 1, '0')
ON DUPLICATE KEY UPDATE menu_name=VALUES(menu_name), perms=VALUES(perms), menu_type=VALUES(menu_type);

-- ==================== Section G: 种子角色 ====================
-- role_key UNIQUE, ON DUPLICATE KEY UPDATE 保证可重复执行
-- 规则: 请求 scope=all 必须同时满足 role.data_scope=ALL 且拥有模块 view-all 权限
INSERT INTO sys_role (role_id, role_key, role_name, data_scope, status, create_time) VALUES
(1, 'admin',      '系统管理员',   'ALL',  '0', NOW()),
(2, 'user',       '普通用户',     'SELF', '0', NOW()),
(3, 'operator',   '生产操作员',   'SELF', '0', NOW()),
(4, 'inspector',  '质量检验员',   'ALL',  '0', NOW()),
(5, 'maintainer', '维修人员',     'SELF', '0', NOW()),
(6, 'supervisor', '班组管理员',   'ALL',  '0', NOW()),
(7, 'warehouse',  '仓库人员',     'SELF', '0', NOW())
ON DUPLICATE KEY UPDATE role_name=VALUES(role_name), data_scope=VALUES(data_scope);

-- ==================== Section H: 管理员绑定全部权限 ====================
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

-- ==================== Section I: 操作员权限 ====================
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id FROM sys_role r, sys_menu m
WHERE r.role_key = 'operator' AND m.perms IN (
    'app:home:view', 'app:work-order:view',
    'app:work-process:view', 'app:work-process:create',
    'app:work-process:start', 'app:work-process:complete',
    'app:andon:view', 'app:andon:create',
    'app:repair:view', 'app:repair:create',
    'app:inventory:view'
) AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id);

-- ==================== Section J: 质检员权限 ====================
-- inspector data_scope=ALL，需要 view-all 查看关联工单和工序
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id FROM sys_role r, sys_menu m
WHERE r.role_key = 'inspector' AND m.perms IN (
    'app:home:view',
    'app:work-order:view', 'app:work-order:view-all',
    'app:work-process:view', 'app:work-process:view-all',
    'app:inspection:view', 'app:inspection:view-all',
    'app:inspection:create', 'app:inspection:confirm',
    'app:inventory:view'
) AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id);

-- ==================== Section K: 维修人员权限 ====================
-- maintainer data_scope=SELF，不可有 view-all
-- 先清理之前可能残留的 view-all 分配（MySQL 需要 derived table 避免 1093 错误）
DELETE rm FROM sys_role_menu rm
INNER JOIN sys_role r ON rm.role_id = r.role_id AND r.role_key = 'maintainer'
INNER JOIN sys_menu m ON rm.menu_id = m.menu_id AND m.perms = 'app:repair:view-all';

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id FROM sys_role r, sys_menu m
WHERE r.role_key = 'maintainer' AND m.perms IN (
    'app:home:view', 'app:repair:view',
    'app:repair:accept', 'app:repair:complete',
    'app:repair:view-pending',
    'app:inventory:view'
) AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id);

-- ==================== Section L: 班组管理员权限 ====================
-- supervisor data_scope=ALL
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id FROM sys_role r, sys_menu m
WHERE r.role_key = 'supervisor' AND m.perms IN (
    'app:home:view',
    'app:work-order:view', 'app:work-order:view-all',
    'app:work-process:view', 'app:work-process:view-all',
    'app:inspection:view', 'app:inspection:view-all',
    'app:andon:view', 'app:andon:view-all',
    'app:andon:view-pending',
    'app:andon:handle', 'app:andon:close',
    'app:repair:view', 'app:repair:view-all',
    'app:inventory:view'
) AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id);

-- ==================== Section M: 仓库人员权限 ====================
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id FROM sys_role r, sys_menu m
WHERE r.role_key = 'warehouse' AND m.perms IN (
    'app:home:view', 'app:inventory:view'
) AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id);

-- ==================== Section N: 普通用户基础权限（微信小程序默认） ====================
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id FROM sys_role r, sys_menu m
WHERE r.role_key = 'user' AND m.perms IN (
    'app:home:view', 'app:work-order:view',
    'app:work-process:view',
    'app:andon:view',
    'app:repair:view',
    'app:inventory:view'
) AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id);

-- ==================== DONE ====================
