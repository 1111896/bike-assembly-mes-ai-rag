# 数据库脚本说明

> 更新日期：2026-08-03

本目录只保留**新环境一键初始化**所需的脚本，旧的增量迁移脚本（migration_*.sql）与废弃初始化脚本已删除：
本项目当前没有存量生产数据，不需要"旧库升级"路径；如需从旧版本数据库升级，请从 Git 历史中恢复当时的 migration 脚本。

## 脚本清单

| 文件 | 用途 | 前置条件 |
|---|---|---|
| `init_database.sql` | 创建全部 31 张表（DDL）+ 系统种子数据（角色/菜单/权限/演示账号，密码统一 `Demo@123456`） | 数据库已创建 |
| `dev_seed_full.sql` | 插入全量开发/答辩演示业务数据 | `init_database.sql` 已执行 |
| `verify_database.sql` | 验证数据库结构和数据完整性 | 以上两个脚本已执行 |
| `test/reset_test_database.sql` | 重置测试库数据（保留结构） | 测试环境 |
| `test/reset_test_database.sh` | 重置测试库（Shell 版） | Linux + mysql 客户端 |
| `test/seed_production_flow.sql` | 插入最小化生产流程测试数据（集成测试用） | `reset_test_database.sh` 已执行 |

## 新环境一键初始化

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

## 演示账号

`init_database.sql` 已内置 6 个账号（密码均为 `Demo@123456`）：

| 用户名 | 角色 | 说明 |
|---|---|---|
| admin | admin | 系统管理员（全部权限） |
| planner | planner | 生产计划员 |
| operator01 | operator | 车间操作员（小程序） |
| inspector01 | inspector | 质检员（小程序） |
| maintainer01 | maintainer | 设备维修员 |
| viewer01 | viewer | 只读用户 |

## 重要说明

1. `init_database.sql` 是唯一权威 schema；新增字段时先修改该文件，并在 `verify_database.sql` 增加字段校验。
2. `dev_seed_full.sql` 依赖 `init_database.sql` 中已存在的角色/菜单/用户 ID，二者必须成对升级。
3. 集成测试（Testcontainers）直接加载 `sql/init_database.sql`，不再执行任何 migration。
4. 修改任何表结构后，请先本地验证：初始化 → 种子 → `verify_database.sql` 全部 exists_flag=1。
