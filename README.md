# 自行车组装 MES 系统

## 1. 项目简介

**自行车组装 MES**（Manufacturing Execution System）是一个面向自行车装配车间的制造执行管理系统，覆盖从基础数据管理、生产工单下发、工序流转、质量检验、仓储库存、设备维护到安全安灯的全链路业务场景。

系统采用前后端分离 + 微信小程序的多端架构：

| 端 | 技术栈 | 用户 |
|---|--------|------|
| 管理端 Web | Vue 3 + TypeScript + Element Plus + Vite | 管理员、计划员 |
| 微信小程序 | uni-app (Vue 3) + TypeScript + Pinia | 车间一线操作工人 |
| 后端 API | Spring Boot 3.3.5 + MyBatis-Plus 3.5.7 | — |

---

## 2. 当前功能状态

### ✅ 已实现且测试通过

| 模块 | 功能 | Web端 | 小程序 |
|------|------|:--:|:--:|
| 生产工单 | 工单CRUD、下达、暂停、恢复、取消、关闭、指派 | ✅ | ✅ |
| 工序执行 | 开工、报工、自动流转、最后一步自动完工 | ✅ | ✅ |
| 统一报工 | 报工数量原子累加 | ✅ | ✅ |
| 质量检验 | 待检列表、录入检验、合格/不合格确认 | ✅ | ✅ |
| 返工复检 | 不合格→发起返工→返工完成→重新质检→合格 | ✅ | ✅ |
| 设备维修 | 报修→受理→完成→填写结果，设备状态联动 | ✅ | ✅ |
| 设备运行状态 | running_status 与维修单联动 | ✅ | ✅ |
| 基础权限 | RBAC角色/菜单/权限、动态路由、按钮级权限 | ✅ | — |
| 资源归属 | 数据范围 ALL/SELF | ✅ | ✅ |

### ⬜ 已实现但待MySQL集成验证

- 并发条件下乐观锁行为（@Version）
- SELECT ... FOR UPDATE 真实事务行为
- 生成列（active_task_key）自动计算
- 唯一约束并发正确性
- 真实事务回滚

### ❌ 待实现

| 模块 | 说明 |
|------|------|
| 安灯完整闭环 | 表结构已就绪，前端页面展示"待实现"。当前有2条演示数据 |
| RabbitMQ 真实业务消费 | 架构已预留（pro_message_consume_log表），MQ接口已定义 |
| ERP 真实接口 | erp_sync_log 表已创建，接口待实现 |
| 高级统计分析 | 生产看板、SPC、OEE等 |

---

## 3. 技术栈

### 后端

| 技术 | 版本 | 说明 |
|------|------|------|
| Java | 17 | 编译目标版本 |
| Spring Boot | 3.3.5 | 应用框架 |
| MyBatis-Plus | 3.5.7 | ORM 框架 |
| MySQL | 8.0+ | 关系型数据库（utf8mb4） |
| Maven | 3.8+ | 多模块项目构建 |
| JWT (jjwt) | 0.11.5 | 管理端+App端双通道认证 |
| Lombok | 1.18.32 | 代码简化 |
| EasyExcel | 3.3.4 | 报表导出 |
| Jakarta Validation | — | Bean参数校验 |
| Spring Security Crypto | — | BCrypt 密码加密 |
| Testcontainers | 1.20.4 | 集成测试 |

### 管理端前端

| 技术 | 版本 | 说明 |
|------|------|------|
| Vue | ^3.4.0 | 组合式 API |
| TypeScript | ^5.4.0 | 类型安全 |
| Vite | ^5.4.0 | 构建工具 |
| Element Plus | ^2.7.0 | UI 组件库 |
| Pinia | ^2.1.0 | 状态管理 |
| Vue Router | ^4.3.0 | 前端路由 |
| Axios | ^1.7.0 | HTTP 客户端 |
| Sass | ^1.77.0 | CSS 预处理 |
| Vitest | ^4.1.10 | 测试框架 |
| vue-tsc | ^2.0.0 | 类型检查 |

### 微信小程序

| 技术 | 版本 | 说明 |
|------|------|------|
| uni-app | 3.0.0-4080420251103001 | 跨端开发框架 |
| Vue | ^3.4.21 | 组合式 API |
| TypeScript | ^4.9.4 | 类型安全 |
| Vite | 5.2.8 | 构建工具 |
| Pinia | 2.1.7 | 状态管理 |
| Vitest | ^4.1.10 | 测试框架 |
| vue-tsc | ^1.0.24 | 类型检查 |

---

## 4. 目录结构

```
bike-assembly-mes/
├── bike-assembly-common/          # 公共模块：统一返回、异常、常量、JWT工具
├── bike-assembly-pojo/            # 数据对象：Entity(30个)、DTO、VO
├── bike-assembly-server/          # 服务端：Controller、Service、Mapper、Config
│   └── src/main/resources/
│       ├── application.yml        # 主配置
│       ├── application-dev.yml    # 开发环境配置
│       └── mapper/                # MyBatis Mapper XML（28个）
├── bike-assembly-mes-web/         # 管理端前端（Vue 3 + Element Plus）
├── bike-assembly-mes-miniapp/     # 微信小程序（uni-app）
├── sql/                           # 数据库脚本
│   ├── init_database.sql          # 全量初始化DDL+种子数据 ★
│   ├── dev_seed_full.sql          # 全表演示数据 ★
│   ├── verify_database.sql        # 数据库验证脚本 ★
│   ├── MIGRATION_ORDER.md         # 迁移顺序说明
│   └── migration_v3.*.sql         # 旧库升级迁移脚本
├── docs/                          # 文档
│   ├── 数据库全表清单.md
│   ├── 演示数据说明.md
│   ├── 数据库重置与验证指南.md
│   ├── 最终功能完成度.md
│   └── openapi.yaml
└── pom.xml                        # Maven 父 POM（多模块）
```

---

## 5. 环境要求

| 软件 | 版本 | 说明 |
|------|------|------|
| JDK | 17 | 编译和运行必需 |
| Maven | 3.8+ | 或使用 `./mvnw`（Maven Wrapper） |
| Node.js | ≥18 且 <23 | 管理端 + 小程序构建（见各 package.json engines） |
| npm | 9+ | 随 Node.js 安装 |
| MySQL | 8.0+ | 数据库，utf8mb4 |
| 微信开发者工具 | 最新版 | 小程序预览调试 |

---

## 6. 数据库初始化

### ⚠️ 警告

`init_database.sql` 会**删除现有表和数据**，仅适用于开发、测试和答辩演示环境。**禁止直接用于有真实数据的生产数据库**。

### 从零初始化（推荐）

```bash
# 1. 创建数据库
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS bike_assembly_mes DEFAULT CHARACTER SET utf8mb4 DEFAULT COLLATE utf8mb4_unicode_ci;"

# 2. 初始化表结构 + 系统种子数据（角色/菜单/用户/配置）
mysql -u root -p bike_assembly_mes < sql/init_database.sql

# 3. 插入全表演示数据
mysql -u root -p bike_assembly_mes < sql/dev_seed_full.sql

# 4. 验证数据库
mysql -u root -p bike_assembly_mes < sql/verify_database.sql
```

### 数据库脚本说明

| 脚本 | 用途 |
|------|------|
| `sql/init_database.sql` | **全量初始化DDL**：删除全部表→创建31张表→外键→索引→生成列→系统种子数据 |
| `sql/dev_seed_full.sql` | **全表演示数据**：20张表，覆盖6大演示场景 |
| `sql/verify_database.sql` | **数据库验证**：结构检查+数据完整性+演示数据验证 |
| `sql/MIGRATION_ORDER.md` | **迁移说明**：各migration用途和执行顺序 |
| `sql/migration_v3.*.sql` | **旧库升级**：仅用于从旧数据库版本升级，新环境无需执行 |

---

## 7. 后端运行

### 环境变量

在 `bike-assembly-server/src/main/resources/application-dev.yml` 中配置：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/bike_assembly_mes?useUnicode=true&characterEncoding=utf-8&serverTimezone=Asia/Shanghai
    username: ${MYSQL_USERNAME:root}
    password: ${MYSQL_PASSWORD:your_password}
```

也可通过环境变量覆盖：
```bash
export MYSQL_USERNAME=your_user
export MYSQL_PASSWORD=your_password
```

### 密钥配置

以下密钥需通过环境变量配置（**不得在配置文件中硬编码真实值**）：

| 环境变量 | 说明 |
|---------|------|
| `JWT_ADMIN_SECRET` | 管理端 JWT 签名密钥 |
| `JWT_APP_SECRET` | 小程序端 JWT 签名密钥 |
| `WECHAT_APP_ID` | 微信小程序 AppID |
| `WECHAT_SECRET` | 微信小程序 Secret |

开发环境可使用任意字符串作为 JWT 密钥。

### 启动

```bash
# 编译
./mvnw clean compile

# 运行测试
./mvnw test

# 启动（默认 http://localhost:8080）
./mvnw spring-boot:run
```

验证：
```bash
curl http://localhost:8080/admin/health
```

---

## 8. Web 管理端运行

```bash
cd bike-assembly-mes-web

# 安装依赖
npm install

# 开发模式启动（http://localhost:5173）
npm run dev

# 类型检查
npm run build    # vue-tsc && vite build（含类型检查）

# 运行测试
npm run test     # vitest run
```

---

## 9. 微信小程序运行

```bash
cd bike-assembly-mes-miniapp

# 安装依赖
npm install

# 开发模式启动
npm run dev:mp-weixin

# 生产构建
npm run build:mp-weixin

# 类型检查
npm run type-check   # vue-tsc --noEmit

# 运行测试
npm run test         # vitest run
```

编译输出在 `dist/dev/mp-weixin/`（开发）或 `dist/build/mp-weixin/`（生产），用微信开发者工具导入该目录预览。

开发时可在微信开发者工具中选择 **"不校验合法域名"**。

---

## 10. 演示账号

**所有演示账号统一开发密码：`Demo@123456`**

| 账号 | 角色 | 主要权限 | 适用端 | 小程序openid |
|------|------|---------|:--:|------|
| `admin` | 系统管理员 | 全部权限 | Web + 小程序 | — |
| `planner` | 生产计划员 | 工单管理、查看全部数据 | Web + 小程序 | — |
| `operator01` | 生产操作员 | 工序执行、报工、返工、报修 | 小程序 | `demo_openid_operator01` |
| `inspector01` | 质量检验员 | 质检全权限 | 小程序 | `demo_openid_inspector01` |
| `maintainer01` | 设备维修员 | 维修受理、完成维修 | 小程序 | `demo_openid_maintainer01` |
| `viewer01` | 普通查看用户 | 所有模块只读 | 小程序 | `demo_openid_viewer01` |

> ⚠️ **安全警告**：这些账号仅用于开发演示。生产部署时必须删除或修改所有演示账号和密码！不要在README中存放JWT密钥、微信Secret或数据库真实密码。

---

## 11. 推荐演示流程

### 管理员（Web端）
1. 登录 `admin` → 检查基础资料（物料/设备/工序/BOM/路线）
2. 进入工单管理 → 查看已有演示工单
3. 对"已创建"状态工单执行"下达"
4. 观察工序记录自动生成

### 操作员（小程序）
1. 登录 `operator01` → 查看我的工单
2. 开始第一道工序 → 完成 → 报工
3. 依次完成各工序（观察工序自动流转）
4. 需要质检的工序报工后自动触发质检任务

### 质检员（小程序）
1. 登录 `inspector01` → 查看待检验列表
2. 对待检任务录入检验结果
3. 场景B（返工复检）：查看 WO-DEMO-202607-003 的两轮质检记录
4. 理解：不合格→发起返工→返工完成→重新质检→合格→解锁下一工序

### 维修员（小程序）
1. 登录 `maintainer01` → 查看维修任务
2. 受理待维修单 → 状态变更为"维修中"
3. 完成维修 → 填写维修结果
4. 观察设备 `running_status` 恢复为"可运行"

### 最终验证（Web端）
1. 最后一道工序完成 → 工单自动完工
2. 设备台账中运行状态与维修单联动
3. 质检记录完整可追溯

### 安灯说明
安灯模块为**待实现**，当前仅展示表结构和2条历史演示数据，不演示完整闭环流程。

---

## 12. 测试说明

### 当前测试结果

| 测试类型 | 结果 | 命令 |
|---------|:--:|------|
| 后端单元测试 | ✅ 59项通过 | `./mvnw test` |
| Web端构建 | ✅ 通过 | `cd bike-assembly-mes-web && npm run build` |
| 小程序type-check | ✅ 通过 | `cd bike-assembly-mes-miniapp && npm run type-check` |
| 小程序构建 | ✅ 通过 | `cd bike-assembly-mes-miniapp && npm run build:mp-weixin` |
| MySQL数据库集成测试 | ⬜ 待真实环境执行 | — |

---

## 13. 已知限制

| 限制 | 说明 |
|------|------|
| 安灯完整闭环 | 待实现。表结构已就绪，前端页面展示"待实现" |
| RabbitMQ | 目前为架构预留，未形成真实业务消费 |
| ERP 真实接口 | 未实现。erp_sync_log 表已创建 |
| 部分数据库并发场景 | 代码已实现（乐观锁/FOR UPDATE），待MySQL环境实际验证 |
| 所有演示数据均为虚构 | 不包含任何真实公司、人员、产品信息 |

---

## 14. 开发规范

本项目严格遵循 **苍穹外卖** 风格分层架构：

1. Controller → 参数接收、校验、调用 Service、返回结果
2. Service → 业务逻辑和事务
3. Mapper → 数据库操作，SQL 写在 XML 或注解
4. 所有组件 Spring IoC 管理，禁止手动 new
5. 使用 `@RequirePermission` + AOP 实现方法级权限控制
6. 使用 `@OperLog` + AOP 自动记录操作日志
7. 统一异常处理（分类返回业务异常、参数校验、权限、未知异常）

详细规范见 `.claude/CLAUDE.md`。

---

**V3.7 · 2026-07-18**

🤖 Generated with [Claude Code](https://claude.com/claude-code)
