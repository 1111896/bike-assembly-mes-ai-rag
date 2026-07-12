# 自行车组装 MES 系统

## 1. 项目简介

**自行车组装 MES** 是一个面向自行车装配车间的制造执行管理系统（Manufacturing Execution System），覆盖从基础数据管理、生产工单下发、工序流转、质量检验、仓储库存、设备维护到安全安灯的全链路业务场景。

系统采用前后端分离架构，后端为 Spring Boot 多模块 Maven 工程，前端为 Vue 3 + TypeScript 单页应用。当前版本为 **V3.1**，已完成全部模块的接口开发、参数校验、FK 预校验、异常处理、前端数据显示修复、分页改造、仓储管理前端三页面完整实现和 5 大业务域 RabbitMQ 消息闭环。

### 已覆盖的业务域

| 业务域 | 说明 |
|--------|------|
| 基础数据 | 物料/产品、工作单元、工序、设备台账、BOM、工艺路线 |
| 生产管理 | 单车工单下发、工序流转记录 |
| 质量管理 | 质检项标准、质检单、不合格品记录 |
| 仓储管理 | 库位管理、库存台账、出入库单据 |
| 设备管理 | 设备维护记录、维修工单 |
| 安全安灯 | 安灯告警、安全培训、安全事件 |
| 系统管理 | 用户、角色、菜单、系统配置、操作日志 |
| ERP 同步 | ERP 同步日志 |
| 报表 | 生产工单/库存/质检/设备维修/安灯告警报表查询与 Excel 导出 |

---

## 2. 技术栈

以下均为项目中真实使用的技术，版本号来自 `pom.xml` 和 `bike-assembly-mes-web/package.json`。

### 后端

| 技术 | 版本 | 说明 |
|------|------|------|
| Java | 17 | 编译目标版本 |
| Spring Boot | 3.3.5 | 应用框架 |
| MyBatis-Plus | 3.5.7 | ORM 框架 |
| MySQL | — | 关系型数据库（建议 8.0+） |
| Maven | 多模块 | 项目构建管理 |
| JWT (jjwt) | 0.11.5 | 管理端认证令牌 |
| Lombok | 1.18.32 | 代码简化 |
| EasyExcel | 3.3.4 | 报表 Excel 导出 |
| Spring AMQP (RabbitMQ) | — | 消息队列（开发环境默认关闭 auto-startup） |
| Jakarta Validation | — | Bean 参数校验 |

### 前端

| 技术 | 版本 | 说明 |
|------|------|------|
| Vue | ^3.4.0 | 渐进式框架 |
| TypeScript | ^5.4.0 | 类型安全 |
| Vite | ^5.4.0 | 构建工具 |
| Element Plus | ^2.7.0 | UI 组件库 |
| Element Plus Icons | ^2.3.0 | 图标库 |
| Pinia | ^2.1.0 | 状态管理 |
| Vue Router | ^4.3.0 | 前端路由 |
| Axios | ^1.7.0 | HTTP 客户端 |
| Sass | ^1.77.0 | CSS 预处理 |

### 接口文档与测试

| 工具 | 说明 |
|------|------|
| OpenAPI 3.0.3 | `docs/openapi.yaml`，完整接口文档 |
| Apifox | 接口调试与自动化测试套件（项目 ID: 8555860） |
| curl / Node.js 脚本 | 快速冒烟与手动验证 |

---

## 3. 项目结构

```
bike-assembly-mes/
├── bike-assembly-common/          # 公共模块：统一返回 Result、异常类、常量、上下文、JWT 工具
│   └── src/main/java/com/bikeassembly/
│       ├── constant/              # 消息常量、MQ 常量
│       ├── context/               # ThreadLocal 上下文（BaseContext）
│       ├── exception/             # 业务异常 + 全局异常处理器
│       ├── result/                # Result<T> 统一响应、PageResult（预留）
│       └── utils/                 # JwtUtil
│
├── bike-assembly-pojo/            # 数据对象模块：Entity、DTO、VO
│   └── src/main/java/com/bikeassembly/
│       ├── entity/                # 数据库实体（24 张表）
│       ├── dto/                   # 请求 DTO（含子包 message/、report/）
│       └── vo/                    # 响应 VO
│
├── bike-assembly-server/          # 服务端模块：Controller、Service、Mapper、Config
│   └── src/main/java/com/bikeassembly/
│       ├── controller/admin/      # 管理端 REST 控制器（25 个）
│       ├── controller/report/     # 积木报表控制器（预留）
│       ├── service/               # 业务接口
│       ├── service/impl/          # 业务实现
│       ├── mapper/                # MyBatis-Plus Mapper 接口
│       ├── config/                # WebMvc、RabbitMQ 等配置
│       ├── interceptor/           # JWT 令牌拦截器
│       └── listener/              # RabbitMQ 消息监听器（5 个队列）
│   └── src/main/resources/
│       ├── application.yml        # 主配置文件
│       ├── application-dev.yml    # 开发环境配置
│       └── mapper/                # MyBatis Mapper XML（26 个）
│
├── bike-assembly-mes-web/         # 前端模块：Vue 3 + TypeScript + Vite
│   └── src/
│       ├── api/                   # 按模块拆分的 API 调用（25 个模块 + request 封装）
│       ├── components/            # 公共组件（PageContainer）
│       ├── layout/                # 布局组件
│       ├── router/                # Vue Router 路由配置
│       ├── stores/                # Pinia 状态管理（用户信息）
│       ├── types/                 # TypeScript 类型定义
│       ├── views/                 # 页面组件（基础数据/生产/质量/仓储/报表/系统管理）
│       └── styles/                # 全局样式
│
├── docs/                          # 文档：测试报告、合同核对、OpenAPI 契约
│   ├── openapi.yaml               # OpenAPI 3.0.3 接口文档
│   ├── contract-check-table.md    # 前后端接口契约核对
│   ├── phase*-*.md                # Phase 1~3 各阶段测试报告
│   └── frontend-data-display-audit-report.md  # 前端数据显示审计
│
├── sql/                           # 数据库脚本
│   ├── init.sql                   # 建库 + 24 张表 DDL
│   ├── dev-seed-demo-data.sql     # 开发假数据（demo_ 前缀）
│   └── dev-clean-demo-data.sql    # 清理 demo_ 假数据
│
├── scripts/                       # 测试与工具脚本
│   ├── gen_tc.py / gen_tc_v3.py   # 测试用例生成
│   ├── batch_create.sh            # 批量创建接口
│   ├── p3_putdel.js               # Phase 3 PUT/DELETE 测试
│   ├── p3b_*.js / p3b_*.sh        # Phase 3B 测试脚本
│   ├── phase3d_test*.sh           # Phase 3D 测试脚本
│   └── run-apifox-regression.ps1  # Apifox 回归测试
│
├── pom.xml                        # Maven 父 POM
└── README.md                      # 本文件
```

---

## 4. 核心功能模块

### 4.1 基础数据

| 模块 | 后端 Controller | 前端页面 | 说明 |
|------|----------------|----------|------|
| 物料/产品 | `BaseItemController` | `views/base/item.vue` | 统一物料与产品管理，支持编码、名称、规格、单位 |
| 工作单元 | `BaseWorkUnitController` | `views/base/workUnit.vue` | 生产线/工作单元定义 |
| 工序 | `BaseProcessController` | `views/base/process.vue` | 工序定义（编码、名称、标准工时） |
| 设备台账 | `BaseEquipmentController` | `views/base/equipment.vue` | 设备资产信息（编号、名称、类型、状态） |
| BOM | `BaseBomController` | `views/base/bom.vue` | 物料清单主表（关联物料 itemId） |
| 工艺路线 | `BaseRouteController` | `views/base/route.vue` | 工艺路线主表（关联物料 itemId） |

### 4.2 生产管理

| 模块 | 后端 Controller | 前端页面 | 说明 |
|------|----------------|----------|------|
| 工单 | `ProWorkOrderController` | `views/production/workOrder.vue` | 单车工单（工单号、物料、数量、状态、计划时间） |
| 工序流转 | `ProWorkProcessController` | `views/production/workProcess.vue` | 工序流转记录（关联工单、工序、设备、报工数量、质检结果） |

### 4.3 质量管理

| 模块 | 后端 Controller | 前端页面 | 说明 |
|------|----------------|----------|------|
| 质检项标准 | `QmsInspectionItemController` | `views/quality/inspectionItem.vue` | 质检项目定义（编码、名称、标准值、公差） |
| 质检单 | `QmsInspectionController` | `views/quality/inspection.vue` | 质检单（关联工单、检验结果、检验人） |
| 不合格品 | `QmsDefectController` | `views/quality/defect.vue` | 不合格品记录（关联工单、缺陷类型、处理方式） |

### 4.4 仓储管理

| 模块 | 后端 Controller | 前端页面 | 说明 |
|------|----------------|----------|------|
| 库位管理 | `WmsLocationController` | `views/warehouse/location.vue` | 库位 CRUD、父级层级、类型与状态编码 |
| 库存台账 | `WmsInventoryController` | `views/warehouse/inventory.vue` | 库存 CRUD、物料/库位下拉关联、服务端搜索、详情 |
| 出入库单 | `WmsStockDocController` | `views/warehouse/stockDoc.vue` | 单据 CRUD、结构化明细表单、服务端搜索、详情 |

> V3.1 新增：仓储管理三页面均已独立实现，菜单统一归入"仓储管理"分组，顺序为库位管理 → 库存台账 → 出入库单。

### 4.5 设备管理

| 模块 | 后端 Controller | 前端页面 | 说明 |
|------|----------------|----------|------|
| 设备维护 | `EqmMaintenanceController` | `views/production/maintenance.vue` | 设备保养/维修记录 |
| 维修工单 | `EqmRepairOrderController` | `views/production/repairOrder.vue` | 设备故障报修单 |

### 4.6 安全安灯

| 模块 | 后端 Controller | 前端页面 | 说明 |
|------|----------------|----------|------|
| 安灯告警 | `AndonAlertController` | `views/production/andonAlert.vue` | 产线异常告警（类型、级别、状态） |
| 安全培训 | `SafTrainingController` | `views/production/safetyTraining.vue` | 安全培训活动记录 |
| 安全事件 | `SafSafetyEventController` | `views/production/safetyEvent.vue` | 安全事故/事件记录 |

### 4.7 系统管理

| 模块 | 后端 Controller | 前端页面 | 说明 |
|------|----------------|----------|------|
| 用户管理 | `SysUserController` | `views/system/user.vue` | 系统用户 CRUD（登录账号、角色关联） |
| 角色管理 | `SysRoleController` | （CRUD 接口可用，前端页面待补充） | 角色定义 |
| 菜单管理 | `SysMenuController` | （CRUD 接口可用，前端页面待补充） | 菜单权限定义 |
| 系统配置 | `SysConfigController` | `views/system/config.vue` | 系统参数配置 |
| 操作日志 | `SysOperLogController` | （CRUD 接口可用，前端页面待补充） | 用户操作审计日志 |

### 4.8 通用接口

| 接口 | 说明 |
|------|------|
| `POST /admin/user/login` | 用户登录（返回 JWT token） |
| `POST /admin/user/logout` | 用户退出 |
| `GET /admin/health` | 健康检查（无需认证） |

### 4.9 报表

| 接口 | 说明 |
|------|------|
| `GET /admin/report/work-order` | 生产工单报表 |
| `GET /admin/report/inventory` | 库存报表 |
| `GET /admin/report/quality` | 质量检验报表 |
| `GET /admin/report/equipment-repair` | 设备维修报表 |
| `GET /admin/report/andon` | 安灯告警报表 |
| `GET /admin/report/*/export` | 对应报表的 Excel 导出（返回 .xlsx 文件） |

---

## 5. 本地运行说明

### 5.1 环境要求

| 软件 | 建议版本 | 说明 |
|------|---------|------|
| JDK | 17 | 编译和运行必需 |
| Maven | 3.8+ | 或使用项目自带的 `mvnw`（Maven Wrapper） |
| Node.js | 18+ | 前端构建 |
| npm | 9+ | 随 Node.js 一起安装 |
| MySQL | 8.0+ | 数据库，字符集 utf8mb4 |
| RabbitMQ | 3.x（可选） | 开发环境已关闭 auto-startup，不启动也不影响 |

### 5.2 数据库初始化

**1. 创建数据库**

```sql
CREATE DATABASE IF NOT EXISTS `bike_assembly_mes`
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
```

**2. 执行建表脚本**

```bash
# 方式 1：mysql 命令行
mysql -u root -p bike_assembly_mes < sql/init.sql

# 方式 2：在 MySQL 客户端中执行
source sql/init.sql;
```

> `init.sql` 包含 24 张表的完整 DDL（CREATE TABLE），执行前会先 DROP IF EXISTS 再重建。

**3. （可选）插入演示数据**

```bash
mysql -u root -p bike_assembly_mes < sql/dev-seed-demo-data.sql
```

此脚本会插入以 `demo_` 为前缀的假数据，覆盖大部分业务表，用于前端展示和联调。脚本可重复执行（执行前自动删除旧的 demo_ 数据，不影响 admin 用户和真实数据）。

**4. 修改数据库连接配置**

打开 `bike-assembly-server/src/main/resources/application-dev.yml`：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/bike_assembly_mes?...  # 修改 host/port/db 名称
    username: ${MYSQL_USERNAME:root}                         # 改为你的 MySQL 用户名
    password: ${MYSQL_PASSWORD:your_password}                # 改为你的 MySQL 密码
```

也可以通过环境变量覆盖（无需修改文件）：

```bash
export MYSQL_USERNAME=your_user
export MYSQL_PASSWORD=your_password
```

> ⚠️ 请勿将真实密码提交到 Git。

### 5.3 启动后端

```bash
# 在项目根目录执行

# 编译（使用 Maven Wrapper，无需预装 Maven）
./mvnw clean compile          # Windows Git Bash / macOS / Linux
# 或
mvnw.cmd clean compile        # Windows CMD / PowerShell

# 启动应用
./mvnw spring-boot:run        # Windows Git Bash / macOS / Linux
```

应用启动后默认运行在 `http://localhost:8080`。

验证启动成功：

```bash
curl http://localhost:8080/admin/health
# 返回: {"code":1,"msg":"success","data":"ok"}
```

### 5.4 启动前端

```bash
cd bike-assembly-mes-web

# 安装依赖（首次）
npm install

# 启动开发服务器
npm run dev
```

前端开发服务器默认运行在 `http://localhost:5173`。

其他命令：

```bash
npm run build      # TypeScript 类型检查 + 生产构建
npm run preview    # 预览生产构建
```

---

## 6. 接口文档

### 6.1 OpenAPI 文档

完整的 OpenAPI 3.0.3 规范文档位于：

```
docs/openapi.yaml
```

涵盖全部 25 个模块的接口定义，包括请求参数、响应 Schema、安全认证和 DTO 校验约束（required / maxLength）。

导入方式：
- **Apifox**：直接导入 `docs/openapi.yaml`
- **Swagger UI**：可用在线工具渲染预览
- **Postman**：导入后自动生成集合

### 6.2 Apifox 项目

| 项目 | ID |
|------|-----|
| 项目名称 | 自行车组装 |
| 项目 ID | 8555860 |
| 开发环境 ID | 47217796 |

### 6.3 统一响应结构

所有接口使用统一响应格式 `Result<T>`：

```json
{
  "code": 1,
  "msg": "success",
  "data": { ... }
}
```

| code | 含义 |
|:----:|------|
| 1 | 成功 |
| 0 | 业务错误 |
| 400 | 参数校验错误 |
| 401 | 未登录 / 登录失效 |
| 403 | 无权限 |
| 500 | 服务器未知异常 |

### 6.4 鉴权方式

1. 调用 `POST /admin/user/login` 传入 `username` + `password`，获取 `token`
2. 后续请求在 Header 中携带：`token: <jwt_token>`
3. Token 默认有效期 2 小时（7200000 ms，见 `application.yml` 的 `bike.jwt.admin-ttl`）

除 `/admin/user/login`、`/admin/user/logout`、`/admin/health` 外，所有 `/admin/**` 接口均需携带有效 token。

---

## 7. 测试与验收

### 7.1 测试阶段总览

| 阶段 | 内容 | 测试用例数 | 通过率 |
|------|------|:--:|:--:|
| **Phase 1** — 只读冒烟 | 全部 GET /list 和 GET /{id} 接口 | 28 | 100% ✅ |
| **Phase 2** — 鉴权与参数校验 | 无 Token / 无效 Token / 参数缺失 / 类型错误 / 登录失效 | 87 | 100% ✅ |
| **Phase 3A** — 低风险 CRUD | 8 模块（base-item 等）POST/PUT/DELETE | 33 | 100% ✅ |
| **Phase 3B** — 需前置数据的 CRUD | 5 模块（base-equipment 等，含 FK 依赖验证） | 31 | 100% ✅ |
| **Phase 3C** — 工序流转 | pro-work-process POST/PUT/DELETE（含 qcResult CHAR(1) Bug 修复） | 15 | 100% ✅ |
| **Phase 3D** — 高风险模块 | 10 模块（sys-user / pro-work-order / 仓储库存等） | 80+ | 100% ✅ |
| **前端数据显示审计** | 25 模块 DB → API → 前端字段映射全面排查 | — | 全部修复 ✅ |

> 详细报告见 `docs/` 目录下的 `phase*-*.md` 和 `frontend-data-display-audit-report.md`。

### 7.2 验收结果（截至 2026-07-10）

| 指标 | 结果 |
|------|:--:|
| HTTP 500 错误 | **0 次** ✅ |
| 测试数据残留 | **0 条** ✅ |
| Token / 密码泄漏 | **0 处** ✅ |
| 后端编译 | **BUILD SUCCESS** ✅ |
| 前端 TypeScript 类型检查 | **PASSED** ✅ |
| 前端生产构建 | **PASSED** ✅ |
| DTO Bean Validation | 全部 24 模块已覆盖 ✅ |
| Controller @Validated | 全部 24 模块已覆盖 ✅ |
| FK 预校验（Service 层） | 7 个 FK 依赖全部校验 ✅ |
| OpenAPI 同步 | 已同步 required / maxLength / FK 描述 ✅ |
| 数据库 DDL/种子数据 | 零变更 ✅ |

---

## 8. 关键修复说明

以下是 V2.3 开发过程中修复的关键问题汇总：

### 8.1 DTO Validation 体系建立

- 所有 DTO 增加了 Jakarta Bean Validation 注解（`@NotBlank`、`@NotNull`、`@Size`）
- POST 接口使用 `@Validated({Default, OnCreate.class})` 分组校验
- PUT 接口使用 `@Validated`（支持部分更新，不强制 OnCreate 组必填）

### 8.2 CHAR(1) 字段长度保护

- 所有 CHAR(1) 数据库字段对应的 DTO 字段统一增加 `@Size(max = 1)`
- 示例：`status`、`qcResult`、`maintenanceType` 等
- 超长输入不再触发数据库异常，由 DTO 层提前拦截并返回明确消息

### 8.3 FK 外键预校验

- 不再依赖数据库 FK 约束报错
- Service 层在新增/修改前主动检查关联数据是否存在
- 返回友好中文提示（如 "设备不存在"、"工单不存在"）

### 8.4 sys-user 空 body HTTP 500 修复

- 根因：`SysUserDTO` 无 `@NotBlank` on password，Controller 无 `@Validated`，导致 NPE
- 修复：DTO 增加 `@NotBlank` + Service 层 null guard 双重保护
- 结果：POST {} 返回 HTTP 200 + 明确校验消息

### 8.5 pro-work-process qcResult 编码修复

- DB 定义 `qc_result CHAR(1)`（仅允许 1 个字符）
- 前端此前使用中文值 "合格"/"不合格"/"待复检"（2~3 字符）
- 修复：前端改用单字符编码 `"0"=待检, "1"=合格, "2"=不合格, "3"=待复检`

### 8.6 前端字段名对齐

- 排查了 25 个模块的 DB → API → 前端字段映射
- 修复了 base-item（specModel→itemSpec）、base-equipment（5 个字段）、pro-work-order（6 个字段）、qms-inspection（5 个字段）、wms-inventory（9 个字段）、eqm-maintenance / eqm-repair-order（createTime 缺失）等字段不一致问题
- 详情见 `docs/frontend-data-display-audit-report.md`

### 8.7 全局异常处理优化

- `GlobalExceptionHandler` 分类处理：BusinessException、MethodArgumentNotValidException、DataIntegrityViolationException、AccessDeniedException 等
- DataIntegrityViolationException 解析 `getMostSpecificCause()` 分别返回 FK 错误 / NOT NULL / Data too long 等明确消息
- 校验异常返回字段名前缀（如 "设备名称不能为空"），不再只返回 "validation failed"

---

## 9. 演示数据

### 9.1 demo_ 假数据

项目提供了 `sql/dev-seed-demo-data.sql` 脚本，可插入以 `demo_` 为前缀的假数据：

- **可重复执行**：执行前自动删除旧的 demo_ 数据
- **不影响真实数据**：只删除 demo_ 前缀的记录，不动 admin 用户和其他数据
- **按 FK 依赖顺序**：先插入基础资料，再插入依赖业务数据

覆盖范围：

| 模块 | demo 数据量 | 用途 |
|------|:--:|------|
| base-item | 15 条 | 物料展示 |
| base-work-unit | 5 条 | 工作单元 |
| base-process | 8 条 | 工序 |
| base-equipment | 10 条 | 设备台账 |
| base-bom | 3 条 | BOM |
| base-route | 3 条 | 工艺路线 |
| pro-work-order | 5 条 | 工单 |
| pro-work-process | 10 条 | 工序流转 |
| qms-inspection-item | 8 条 | 质检项 |
| qms-inspection | 5 条 | 质检单 |
| wms-location | 6 条 | 库位 |
| wms-inventory | 10 条 | 库存 |
| wms-stock-doc | 5 条 | 出入库单 |
| eqm-maintenance | 3 条 | 维护记录 |
| eqm-repair-order | 3 条 | 维修工单 |
| andon-alert | 5 条 | 安灯告警 |
| saf-safety-event | 3 条 | 安全事件 |
| saf-training | 5 条 | 培训活动 |
| sys-config | 7 条 | 系统参数 |
| sys-oper-log | 5 条 | 操作日志 |
| sys-user | 2 条 | admin + worker |

### 9.2 清理 demo 数据

如需清理所有 demo_ 假数据：

```bash
mysql -u root -p bike_assembly_mes < sql/dev-clean-demo-data.sql
```

---

## 10. 已知限制与后续计划

### 10.1 分页支持

所有 `/list` 接口均已实现 MyBatis-Plus 分页，返回 `PageResult<T>`（含 records、total、current、size、pages）。前端 `el-pagination` 组件已统一接入。

仓储模块三页面分页均已实现服务端分页或带筛选的客户端过滤。

### 10.2 状态流转逻辑

当前工序流转（pro-work-process）支持基本的 CRUD 操作，但未实现状态机流转（如：待加工 → 加工中 → 已完成 → 已质检）。后续需要根据实际业务需求补充。

### 10.3 前端页面覆盖

部分模块后端 CRUD 接口已完整实现，但前端页面尚未创建：

- `sys-role`（角色管理）
- `sys-menu`（菜单管理）
- `sys-oper-log`（操作日志查看）
- `sys-user`（用户管理页面已存在，CRUD 功能待完善）
- `qms-defect`（不合格品）

### 10.4 消息队列集成

RabbitMQ 基础设施已配置（5 个队列 + 5 个 Listener + DirectExchange），但开发环境设置为 `auto-startup: false`。后续需要时打开即可。

### 10.5 sys_menu 数据缺失

`sys_menu` 表当前无数据，前端菜单依赖硬编码路由。后续需要插入菜单数据并接入动态路由。

### 10.6 安全加固

- 默认管理员账号 `admin / 123456` 需在生产部署前修改
- Token 刷新机制（Refresh Token）待实现
- 密码复杂度策略待配置

### 10.7 建议优先处理项

| 优先级 | 事项 |
|:--:|------|
| 🔴 高 | 补充缺失的前端页面（角色、菜单、操作日志） |
| 🟡 中 | 状态流转逻辑 |
| 🟡 中 | 动态菜单路由 |
| 🟡 中 | 仓储管理服务端搜索（库位列表当前为客户端筛选） |
| 🟢 低 | RabbitMQ 开启并端到端测试 |
| 🟢 低 | 积木报表（JimuReport）完整集成 |

---

## 11. 开发规范

本项目严格遵循 **苍穹外卖** 风格分层架构，核心规则：

1. Controller 只做参数接收、参数校验、调用 Service、返回结果
2. 业务逻辑必须放在 Service 层
3. 数据库操作必须放在 Mapper 层
4. 所有组件使用 Spring IoC 容器管理（`@RestController`、`@Service`、`@Mapper`）
5. 依赖注入使用构造器注入或 `@Autowired`
6. 前端 request 拦截器统一处理 token 携带、401 跳转、错误展示
7. 不允许出现 TODO、伪代码、空方法

详细规范见 `.claude/CLAUDE.md`。

---

## 12. 相关文档索引

| 文档 | 路径 |
|------|------|
| OpenAPI 接口文档 | `docs/openapi.yaml` |
| 接口契约核对 | `docs/contract-check-table.md` |
| Phase 1 只读冒烟报告 | （Apifox 测试套件 ID 22886） |
| Phase 2 鉴权与参数校验报告 | `docs/phase2-regression-test-report.md` |
| Phase 3 写接口冒烟报告 | `docs/phase3-write-api-smoke-report.md` |
| Phase 3C 工序流转分析 | `docs/phase3-c-pro-work-process-analysis.md` |
| Phase 3D 高风险分析 | `docs/phase3-d-high-risk-analysis.md` |
| Phase 3D 测试报告 | `docs/phase3-d-write-api-test-report.md` |
| Phase 3 最终验收报告 | `docs/phase3-final-acceptance-report.md` |
| 前端数据显示审计 | `docs/frontend-data-display-audit-report.md` |
| BOM 测试报告 | `docs/base-bom-test-report.md` |
| 工艺路线测试报告 | `docs/base-route-test-report.md` |
| 设备维护测试报告 | `docs/eqm-maintenance-test-report.md` |
| 设备维修测试报告 | `docs/eqm-repair-order-test-report.md` |
| curl 测试示例 | `docs/curl-examples.md` |

---

## 13. 快速上手

从零启动的完整流程：

```bash
# 1. 初始化数据库
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS bike_assembly_mes DEFAULT CHARSET utf8mb4"
mysql -u root -p bike_assembly_mes < sql/init.sql

# 2. （可选）插入演示数据
mysql -u root -p bike_assembly_mes < sql/dev-seed-demo-data.sql

# 3. 修改数据库连接（如密码不是 123456）
# 编辑 bike-assembly-server/src/main/resources/application-dev.yml

# 4. 启动后端
./mvnw clean compile spring-boot:run

# 5. 启动前端（另一个终端）
cd bike-assembly-mes-web
npm install
npm run dev

# 6. 浏览器访问
# 前端: http://localhost:5173
# 登录: admin / 123456
```

---

**V3.1 · 2026-07-12**

🤖 Generated with [Claude Code](https://claude.com/claude-code)
