# SQL 脚本迁移顺序说明

> 更新日期：2026-07-18

---

## 脚本用途分类

### 1. 全量初始化（新环境从零创建）✅ 推荐方式

| 脚本 | 用途 | 前置条件 |
|------|------|---------|
| `sql/init_database.sql` | 创建全部31张表（DDL）+ 系统种子数据（角色/菜单/用户/配置） | 数据库已创建 |
| `sql/dev_seed_full.sql` | 插入全量开发和答辩演示数据（20张表） | `init_database.sql` 已执行 |
| `sql/verify_database.sql` | 验证数据库结构和数据完整性 | 以上两个脚本已执行 |

**新环境一键执行：**
```bash
# 1. 创建数据库
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS bike_assembly_mes DEFAULT CHARACTER SET utf8mb4 DEFAULT COLLATE utf8mb4_unicode_ci;"

# 2. 初始化表结构 + 系统种子数据
mysql -u root -p bike_assembly_mes < sql/init_database.sql

# 3. 插入演示数据
mysql -u root -p bike_assembly_mes < sql/dev_seed_full.sql

# 4. 验证
mysql -u root -p bike_assembly_mes < sql/verify_database.sql
```

### 2. Migration（旧库逐步升级）

以下 migration 仅用于从旧数据库版本逐步升级，**不用于全新环境初始化**。

执行 `init_database.sql` 后，所有 migration 中的 DDL 变更已合并进最新表结构，**不应再重复执行**。

## Migration 清单

### 基线

- `init.sql` / `init_database.sql`（旧版 v2.1）— 空库初始化
- `migration_rbac.sql` — RBAC基础权限

### V3.4

| 文件 | 前置 | 说明 | 修改数据 | 可重复 |
|------|------|------|---------|--------|
| `migration_v3.4_workflow_state_machine.sql` | init | 添加version/step_seq/rework_count/qc_result_note列；创建pro_idempotency_record、pro_status_transition_log、pro_message_consume_log表 | 否（仅DDL） | ✅ |

⚠️ 旧版本V3.4的DELETE已被注释。如果旧环境已执行旧V3.4导致数据丢失，migration_v3.6.3可检测重复但无法恢复。

### V3.5

| 文件 | 前置 | 说明 | 修改数据 | 可重复 |
|------|------|------|---------|--------|
| `migration_v3.5_state_machine_fix.sql` | V3.4 | 添加uk_wp_wo_step唯一索引；创建qms_inspection生成列（旧版：`CONCAT(work_order_id, ':', process_id)`） | 否 | ✅ |
| `migration_v3.5_permission_backfill.sql` | rbac | 回填权限 | 是（INSERT） | ✅ |

### V3.6

| # | 文件 | 前置 | 说明 | 修改数据 | 可重复 |
|---|------|------|------|---------|--------|
| 1 | `migration_v3.6.1_qms_status_default.sql` | init | 修改qms_inspection.status默认值0→1 | 否 | ✅ |
| 2 | `migration_v3.6.2_rbac_admin_crud_permissions.sql` | rbac | 补充管理端CRUD权限节点和角色授权 | 是（INSERT） | ✅ |
| 3 | `migration_v3.6.3_unique_constraint_safe.sql` | V3.4 | 安全创建uk_wp_wo_step（预检重复→SIGNAL） | 否 | ✅ |

### V3.7

| # | 文件 | 前置 | 说明 | 修改数据 | 可重复 |
|---|------|------|------|---------|--------|
| 1 | `migration_v3.7.1_qms_process_record_id.sql` | init | 增加process_record_id列+索引+历史回填 | 是（UPDATE回填） | ✅ |
| 2 | `migration_v3.7.2_qms_active_unique_constraint.sql` | V3.7.1 | **重建**活动质检唯一约束（以process_record_id为粒度，替换v3.5旧版`CONCAT(work_order_id, ':', process_id)`设计） | 否 | ✅ |
| 3 | `migration_v3.7.3_equipment_running_status.sql` | init | base_equipment增加running_status列+历史数据回填 | 是（UPDATE回填） | ✅ |

### 独立 Migration

这些与上述版本线独立，通常可单独执行：

| 文件 | 用途 |
|------|------|
| `migration_state_machine.sql` | 与v3.4重复的独立状态机migration |
| `migration_add_menu_fields.sql` | 菜单表增加字段 |
| `migration_add_wechat_fields.sql` | 用户表增加微信字段 |
| `migration_jimureport.sql` | JimuReport集成 |
| `migration_password_policy.sql` | 密码复杂度策略 |
| `migration_rbac.sql` | RBAC权限体系 |
| `migration_rbac_backfill.sql` | RBAC回填 |
| `migration_rbac_test_accounts.sql` | RBAC测试账号 |
| `migration_refresh_token.sql` | Refresh Token |

### V3.7.1 历史数据回填规则

- 唯一匹配（同一work_order_id+process_id只对应一条process_record）→ 自动回填
- 多条匹配（重复基础工序路线）→ SIGNAL中止，输出清单 → 需人工确定
- 无匹配 → 保留NULL，输出报告
- process_record_id为NULL的历史已确认(status=2)记录允许保留

### V3.7.2 前置条件与设计说明

- process_record_id列已存在（V3.7.1）
- 所有status 0/1的记录process_record_id不为NULL
- 同一process_record_id不存在多条status 0/1记录
- **v3.5旧设计**：`active_task_key = CONCAT(work_order_id, ':', process_id)`，索引名 `uk_qc_active_task`
- **v3.7.2最终设计**：`active_task_key = CASE WHEN status IN ('0','1') THEN process_record_id ELSE NULL END`（BIGINT生成列），索引名 `uk_qms_active_by_record`

---

## 旧版种子数据脚本（已废弃）

以下文件已被 `dev_seed_full.sql` 取代，不再使用：

- `sql/init.sql`
- `sql/init_demo_data.sql`
- `sql/seed-complete-data.sql`
- `sql/dev-seed-demo-data.sql`
- `sql/dev-clean-demo-data.sql`

## 测试脚本

| 文件 | 用途 |
|------|------|
| `sql/test/reset_test_database.sql` | 测试数据库重置 |
| `sql/test/reset_test_database.sh` | 测试数据库重置（Shell版） |
| `sql/test/seed_production_flow.sql` | 生产流程测试种子数据 |

---

## 待MySQL验证事项

- 所有migration的存储过程语法
- 生成列（GENERATED ALWAYS AS）语法（需MySQL 5.7+）
- 历史数据回填在真实数据上的行为
- SIGNAL SQLSTATE在目标MySQL版本的兼容性

## 重要说明

1. **migration 之间可能存在依赖关系**。例如 `migration_v3.7.2` 依赖 `migration_v3.7.1`。
2. **v3.5 和 v3.7.2 冲突**：v3.5 的 `uk_qc_active_task` 索引和生成列设计与 v3.7.2 不同，v3.7.2 会先删除旧索引再创建新的。
3. 所有 migration 脚本设计为**幂等**（可重复执行），使用存储过程检查结构是否存在。
4. **不要删除旧 migration 文件**，保留用于未来参考和旧库升级。
5. `init_database.sql` 用于新环境从零创建最终数据库。
6. `dev_seed_full.sql` 用于插入全量开发和答辩假数据。
7. 新环境执行 `init_database.sql` 后，不应再重复执行已合并进DDL的migration。
