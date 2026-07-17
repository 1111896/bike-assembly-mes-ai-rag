# 自行车组装 MES 系统

## 1. 项目简介

**自行车组装 MES** 是一个面向自行车装配车间的制造执行管理系统（Manufacturing Execution System），覆盖从基础数据管理、生产工单下发、工序流转、质量检验、仓储库存、设备维护到安全安灯的全链路业务场景。

系统采用前后端分离 + 微信小程序的多端架构：

| 端 | 技术栈 | 用户 |
|---|--------|------|
| 管理端 Web | Vue 3 + TypeScript + Element Plus + Vite | 管理员、计划员 |
| 微信小程序 | uni-app (Vue 3) + TypeScript + Pinia | 车间一线操作工人 |
| 后端 API | Spring Boot 3.3.5 + MyBatis-Plus 3.5.7 | — |

当前版本 **V3.4**（`dev-lzy` 分支），已完成全部业务模块的接口开发、RBAC 权限体系、动态菜单路由、微信小程序端、RabbitMQ 消息闭环、工序流转状态机完整闭环和完整前端页面覆盖。

### 已覆盖的业务域

| 业务域 | 管理端 | 小程序 | 说明 |
|--------|:--:|:--:|------|
| 基础数据 | ✅ | — | 物料、工作单元、工序、设备台账、BOM、工艺路线 |
| 生产管理 | ✅ | ✅ | 工单下发、工序流转状态机、报工质检返工闭环 |
| 质量管理 | ✅ | ✅ | 质检项标准、质检单、不合格品 |
| 仓储管理 | ✅ | ✅ | 库位、库存台账、出入库单 |
| 设备管理 | ✅ | ✅ | 设备维护、维修工单（报修） |
| 安全安灯 | ✅ | ✅ | 安灯告警、安全培训、安全事件 |
| 系统管理 | ✅ | — | 用户、角色、菜单、系统配置、操作日志、ERP 同步日志 |
| 报表 | ✅ | — | 5 类报表查询 + Excel 导出 |

---

## 2. 技术栈

### 后端

| 技术 | 版本 | 说明 |
|------|------|------|
| Java | 17 | 编译目标版本 |
| Spring Boot | 3.3.5 | 应用框架 |
| MyBatis-Plus | 3.5.7 | ORM 框架 |
| MySQL | 8.0+ | 关系型数据库（utf8mb4） |
| Maven | 多模块 | 项目构建管理 |
| JWT (jjwt) | 0.11.5 | 管理端 + App 端双通道认证 |
| Lombok | 1.18.32 | 代码简化 |
| EasyExcel | 3.3.4 | 报表 Excel 导出 |
| Spring AMQP (RabbitMQ) | 3.x | 消息队列（5 个队列，开发环境已启用） |
| Jakarta Validation | — | Bean 参数校验 |
| Spring Security Crypto | — | BCrypt 密码加密 |

### 管理端前端

| 技术 | 版本 | 说明 |
|------|------|------|
| Vue | ^3.4.0 | 组合式 API |
| TypeScript | ^5.4.0 | 类型安全 |
| Vite | ^5.4.0 | 构建工具 |
| Element Plus | ^2.7.0 | UI 组件库（中文 locale） |
| Element Plus Icons | ^2.3.0 | 图标库（全局注册） |
| Pinia | ^2.1.0 | 状态管理 |
| Vue Router | ^4.3.0 | 前端路由（动态注册） |
| Axios | ^1.7.0 | HTTP 客户端 |
| Sass | ^1.77.0 | CSS 预处理 |

### 微信小程序

| 技术 | 版本 | 说明 |
|------|------|------|
| uni-app | 3.0.0 | 跨端开发框架 |
| Vue | ^3.4.21 | 组合式 API |
| TypeScript | ^4.9.4 | 类型安全 |
| Vite | 5.2.8 | 构建工具 |
| Pinia | 2.1.7 | 状态管理 |

### 接口文档与测试

| 工具 | 说明 |
|------|------|
| OpenAPI 3.0.3 | `docs/openapi.yaml`，完整接口文档 |
| Apifox | 接口调试与自动化测试（项目 ID: 8555860） |

---

## 3. 项目结构

```
bike-assembly-mes/
├── bike-assembly-common/          # 公共模块：统一返回、异常、常量、上下文、JWT、注解
│   └── src/main/java/com/bikeassembly/
│       ├── annotation/            # @RequirePermission、@OperLog
│       ├── constant/              # MessageConstant、MessageQueueConstant、PermissionConstant
│       ├── context/               # ThreadLocal 上下文（BaseContext）
│       ├── exception/             # 业务异常 + GlobalExceptionHandler（分类处理）
│       ├── result/                # Result<T>、PageResult<T>
│       └── utils/                 # JwtUtil
│
├── bike-assembly-pojo/            # 数据对象模块：Entity、DTO、VO
│   └── src/main/java/com/bikeassembly/
│       ├── entity/                # 数据库实体（25 张表）
│       ├── dto/                   # 请求 DTO（含 message/、report/、微信登录子包）
│       ├── vo/                    # 响应 VO（含 report/ 报表 Excel VO）
│       └── validation/            # 分组校验标记（OnCreate）
│
├── bike-assembly-server/          # 服务端模块：Controller、Service、Mapper、Config
│   └── src/main/java/com/bikeassembly/
│       ├── controller/admin/      # 管理端 REST 控制器（30 个）
│       ├── controller/app/        # 微信小程序端控制器（11 个）
│       ├── controller/report/     # 积木报表控制器（预留）
│       ├── service/               # 业务接口（含 WechatService、PermissionService）
│       ├── service/impl/          # 业务实现
│       ├── mapper/                # MyBatis-Plus Mapper 接口（26 个）
│       ├── config/                # WebMvc、RabbitMQ、MyBatis-Plus、AOP 配置
│       ├── interceptor/           # JWT 令牌拦截器（admin + app 双通道）
│       ├── aspect/                # 权限校验切面 + 操作日志切面
│       ├── listener/              # RabbitMQ 消息监听器（5 个队列）
│       ├── event/                 # 角色菜单变更事件
│       ├── properties/            # JwtProperties、WechatMiniappProperties
│       └── util/                  # UserContextHelper
│   └── src/main/resources/
│       ├── application.yml        # 主配置（profile 激活）
│       ├── application-dev.yml    # 开发环境配置（数据库、RabbitMQ、日志）
│       └── mapper/                # MyBatis Mapper XML（27 个）
│
├── bike-assembly-mes-web/         # 管理端前端
│   └── src/
│       ├── api/                   # API 调用（28 个模块 + request + permission）
│       ├── components/            # 公共组件（PageContainer）
│       ├── directives/            # 自定义指令（v-permission 按钮级权限控制）
│       ├── layout/                # 布局（index.vue + SidebarMenuItem.vue 递归菜单）
│       ├── router/                # Vue Router（动态路由注册 + 守卫）
│       ├── stores/                # Pinia（user + permission）
│       ├── types/                 # TypeScript 类型（api + permission）
│       ├── utils/                 # 工具函数（permission）
│       ├── views/                 # 页面组件
│       │   ├── base/              #   基础数据（6 页）
│       │   ├── production/        #   生产管理（7 页）
│       │   ├── quality/           #   质量管理（3 页）
│       │   ├── warehouse/         #   仓储管理（3 页）
│       │   ├── report/            #   报表中心（5 页）
│       │   ├── system/            #   系统管理（6 页）
│       │   ├── dashboard/         #   首页仪表盘
│       │   ├── login/             #   登录页
│       │   └── error/             #   403 / 404 错误页
│       └── styles/                # 全局样式
│
├── bike-assembly-mes-miniapp/     # 微信小程序（uni-app）
│   └── src/
│       ├── api/                   # API 调用（auth、workOrder、workProcess、inspection、
│       │                          #   inventory、andon、repair、reference）
│       ├── components/            # 公共组件（tab-bar 自定义底部导航栏）
│       ├── constants/             # 常量定义
│       ├── pages/                 # 页面（login、account-bind、home、profile、
│       │                          #   work-order/index+detail、work-process、
│       │                          #   inspection、andon、repair、inventory）
│       ├── static/icons/          # SVG 图标（20+ 个自定义图标）
│       ├── stores/                # Pinia（user + tabBar）
│       ├── types/                 # TypeScript 类型（8 个模块）
│       └── utils/                 # request 封装、permission 工具
│
├── sql/                           # 数据库脚本
│   ├── init.sql                   # DDL 建表脚本（25 张表）
│   ├── init_database.sql          # 一键初始化脚本（建表 + 种子数据，幂等可重复执行）★
│   ├── init_demo_data.sql         # 开发演示数据（demo_ 前缀）
│   ├── seed-complete-data.sql     # 完整种子数据（含 RBAC 菜单/角色/权限）
│   ├── dev-seed-demo-data.sql     # 旧版演示数据
│   ├── dev-clean-demo-data.sql    # 清理 demo_ 数据
│   ├── migration_add_wechat_fields.sql     # 微信小程序字段迁移
│   ├── migration_add_menu_fields.sql       # 动态路由字段迁移 + 菜单种子数据 ★
│   ├── migration_rbac.sql                  # RBAC 权限体系迁移
│   ├── migration_rbac_backfill.sql         # RBAC 数据回填
│   └── migration_rbac_test_accounts.sql    # RBAC 测试账号
│
├── docs/                          # 文档
│   ├── openapi.yaml               # OpenAPI 3.0.3 接口文档
│   ├── contract-check-table.md    # 前后端接口契约核对
│   ├── phase*-*.md                # Phase 1~3 各阶段测试报告
│   ├── V2.3-*.md                  # V2.3 分页改造文档
│   ├── V3-*.md / V3.1-*.md        # V3 仓储管理改造文档
│   └── frontend-data-display-audit-report.md
│
├── scripts/                       # 测试与工具脚本
├── pom.xml                        # Maven 父 POM（多模块）
└── README.md                      # 本文件
```

---

## 4. 核心功能模块

### 4.1 基础数据

| 模块 | 管理端 Controller | 管理端页面 | 权限码前缀 |
|------|----------------|----------|:--|
| 物料/产品 | `BaseItemController` | `views/base/item.vue` | `admin:item:*` |
| 工作单元 | `BaseWorkUnitController` | `views/base/workUnit.vue` | — |
| 工序 | `BaseProcessController` | `views/base/process.vue` | — |
| 设备台账 | `BaseEquipmentController` | `views/base/equipment.vue` | `admin:equipment:*` |
| BOM | `BaseBomController` | `views/base/bom.vue` | — |
| 工艺路线 | `BaseRouteController` | `views/base/route.vue` | — |

### 4.2 生产管理

| 模块 | 管理端 Controller | App Controller | 管理端页面 | 小程序页面 | 权限码前缀 |
|------|----------------|----------------|----------|----------|:--|
| 工单 | `ProWorkOrderController` | `AppProWorkOrderController` | `production/workOrder.vue` | `work-order/index` + `detail` | `admin:work-order:*` |
| 工序流转 | `ProWorkProcessController` | `AppProWorkProcessController` | `production/workProcess.vue` | `work-process/index` | `admin:work-process:*` |

### 4.3 质量管理

| 模块 | 管理端 Controller | App Controller | 管理端页面 | 小程序页面 | 权限码前缀 |
|------|----------------|----------------|----------|----------|:--|
| 质检项标准 | `QmsInspectionItemController` | `AppQmsInspectionItemController` | `quality/inspectionItem.vue` | — | — |
| 质检单 | `QmsInspectionController` | `AppQmsInspectionController` | `quality/inspection.vue` | `inspection/index` | `admin:inspection:*` |
| 不合格品 | `QmsDefectController` | — | `quality/defect.vue` | — | `admin:defect:*` |

### 4.4 仓储管理

| 模块 | 管理端 Controller | App Controller | 管理端页面 | 小程序页面 | 权限码前缀 |
|------|----------------|----------------|----------|----------|:--|
| 库位管理 | `WmsLocationController` | — | `warehouse/location.vue` | — | — |
| 库存台账 | `WmsInventoryController` | `AppWmsInventoryController` | `warehouse/inventory.vue` | `inventory/index` | `admin:inventory:*` |
| 出入库单 | `WmsStockDocController` | — | `warehouse/stockDoc.vue` | — | — |

### 4.5 设备管理

| 模块 | 管理端 Controller | App Controller | 管理端页面 | 小程序页面 | 权限码前缀 |
|------|----------------|----------------|----------|----------|:--|
| 设备维护 | `EqmMaintenanceController` | — | `production/maintenance.vue` | — | — |
| 维修工单 | `EqmRepairOrderController` | `AppEqmRepairOrderController` | `production/repairOrder.vue` | `repair/index` | `admin:repair:*` |

### 4.6 安全安灯

| 模块 | 管理端 Controller | App Controller | 管理端页面 | 小程序页面 | 权限码前缀 |
|------|----------------|----------------|----------|----------|:--|
| 安灯告警 | `AndonAlertController` | `AppAndonAlertController` | `production/andonAlert.vue` | `andon/index` | `admin:andon:*` |
| 安全培训 | `SafTrainingController` | — | `production/safetyTraining.vue` | — | — |
| 安全事件 | `SafSafetyEventController` | — | `production/safetyEvent.vue` | — | — |

### 4.7 系统管理

| 模块 | Controller | 管理端页面 | 权限码前缀 | 说明 |
|------|-----------|----------|:--|------|
| 用户管理 | `SysUserController` | `system/user.vue` | `admin:user:*` | CRUD + 角色关联 |
| 角色管理 | `SysRoleController` | `system/role.vue` | `admin:role:*` | 角色定义 + 菜单授权 |
| 菜单管理 | `SysMenuController` | `system/menu.vue` | `admin:permission:*` | 菜单树管理（目录/页面/按钮） |
| 系统配置 | `SysConfigController` | `system/config.vue` | — | 系统参数配置 |
| 操作日志 | `SysOperLogController` | `system/operLog.vue` | — | @OperLog 自动记录 |
| ERP 同步日志 | `ErpSyncLogController` | `system/erpSyncLog.vue` | — | ERP 数据同步日志 |

### 4.8 认证接口（双 Token 机制）

本项目使用 **Access Token + Refresh Token** 双 Token 认证机制。

**Token 默认有效期：**
- Access Token：1800 秒（30 分钟），配置项 `bike.jwt.admin.access-token-ttl` / `bike.jwt.app.access-token-ttl`
- Refresh Token：604800 秒（7 天），配置项 `bike.jwt.admin.refresh-token-ttl` / `bike.jwt.app.refresh-token-ttl`

**安全机制：**
- Refresh Token Rotation：每次刷新换发新 Token 对，旧 Refresh Token 立即撤销
- Refresh Token 重放检测：检测到旧 Token 重用时撤销该用户所有会话
- 密码修改 / 管理员重置密码 → 撤销所有 Refresh Token
- 用户禁用 → 撤销所有 Refresh Token
- 角色变更 → 撤销所有 Refresh Token
- 首次登录强制改密（mustChangePassword=1）
- 密码过期需强制修改
- 连续登录失败 5 次锁定 15 分钟
- 数据库中 Refresh Token 仅存储 SHA-256 哈希，不存明文

| 接口 | 方法 | 认证 | 说明 |
|------|------|:--:|------|
| `/admin/user/login` | POST | ❌ | 管理端登录（返回双 Token + 用户信息 + 权限） |
| `/admin/user/logout` | POST | ❌ | 退出登录（撤销当前 Refresh Token） |
| `/admin/user/refresh-token` | POST | ❌ | 刷新双 Token（Token Rotation） |
| `/admin/user/menus` | GET | ✅ | 动态菜单：返回当前用户的菜单树 + 权限码 |
| `/admin/health` | GET | ❌ | 健康检查 |
| `/app/user/wx-login` | POST | ❌ | 微信小程序登录（返回双 Token + 用户信息） |
| `/app/user/wx-bind` | POST | ✅(temp) | 微信账号绑定管理端账号（返回双 Token） |
| `/app/user/refresh-token` | POST | ❌ | App 刷新双 Token（Token Rotation） |
| `/app/user/logout` | POST | ❌ | App 退出登录（撤销当前 Refresh Token，幂等） |
| `/app/user/me` | GET | ✅ | 获取当前 App 用户档案（含安全状态） |
| `/admin/sys-user/change-password` | PUT | ✅ | 当前用户修改自己的密码 |
| `/admin/sys-user/{id}/reset-password` | PUT | ✅ | 管理员重置用户密码 |
| `/admin/sys-user/{id}/unlock` | PUT | ✅ | 管理员解锁账号 |

**前端自动刷新行为：**
- 管理端和小程序：401 响应自动触发 Refresh Token 刷新
- 并发请求只触发一次刷新（isRefreshing + 请求队列）
- 刷新成功后重放所有等待中的请求
- 刷新失败后统一清理认证信息，跳转登录页
- 刷新接口自身不触发二次刷新

**安全状态错误码：**

| 错误码 | HTTP | 说明 |
|--------|------|------|
| `TOKEN_EXPIRED` | 401 | Access Token 已过期 |
| `SECURITY_PASSWORD_CHANGE_REQUIRED` | 403 | 需要修改密码 |
| `REFRESH_TOKEN_INVALID` | 401 | Refresh Token 无效 |
| `REFRESH_TOKEN_REUSED` | 401 | Refresh Token 重放攻击

### 4.9 报表

| 接口 | 说明 | 权限码 |
|------|------|:--|
| `GET /admin/report/work-order` | 生产工单报表 | `admin:report:export` |
| `GET /admin/report/inventory` | 库存报表 | `admin:report:export` |
| `GET /admin/report/quality` | 质量检验报表 | `admin:report:export` |
| `GET /admin/report/equipment-repair` | 设备维修报表 | `admin:report:export` |
| `GET /admin/report/andon` | 安灯告警报表 | `admin:report:export` |
| `GET /admin/report/*/export` | 对应报表的 Excel 导出 | `admin:report:export` |

### 4.10 微信小程序

小程序面向车间一线操作人员，提供移动端操作入口：

| 页面 | 路径 | 功能 |
|------|------|------|
| 登录 | `pages/login/index` | 微信一键登录 |
| 账号绑定 | `pages/account-bind/index` | 微信账号与管理端账号绑定 |
| 首页 | `pages/home/index` | 工作台仪表盘，快捷功能入口，下拉刷新 |
| 个人中心 | `pages/profile/index` | 用户信息、版本、退出 |
| 我的工单 | `pages/work-order/index` + `detail` | 工单列表（下拉刷新）+ 详情 |
| 工序报工 | `pages/work-process/index` | 扫码/选择工单进行报工 |
| 质量检验 | `pages/inspection/index` | 质检单列表（下拉刷新）+ 检验操作 |
| 安灯告警 | `pages/andon/index` | 产线异常告警 |
| 设备报修 | `pages/repair/index` | 设备故障报修（下拉刷新） |
| 库存查询 | `pages/inventory/index` | 物料库存查询（下拉刷新） |

> 自定义 `tab-bar` 底部导航栏：首页 → 个人中心，其余页面通过首页功能入口进入。

---

## 5. RBAC 权限与动态菜单体系

### 5.1 数据模型

```
sys_user ── role_id ──→ sys_role ── role_id ──→ sys_role_menu ── menu_id ──→ sys_menu
```

### 5.2 sys_menu 表结构

| 字段 | 类型 | 说明 |
|------|------|------|
| menu_id | BIGINT PK | 菜单 ID |
| parent_id | BIGINT | 父菜单 ID（0 = 根节点） |
| menu_name | VARCHAR | 菜单名称 |
| path | VARCHAR | 路由路径（如 `/system/user`） |
| component | VARCHAR | 前端组件路径（如 `system/user`） |
| icon | VARCHAR | 图标（Element Plus Icons 名称） |
| visible | CHAR(1) | 侧边栏可见性：`0`=隐藏 `1`=显示 |
| keep_alive | CHAR(1) | 页面缓存：`0`=否 `1`=是 |
| redirect | VARCHAR | 目录默认跳转路径 |
| perms | VARCHAR | 权限标识码（如 `admin:user:manage`） |
| menu_type | CHAR(1) | 类型：`D`=目录 `C`=菜单页 `F`=按钮/权限 |
| order_num | INT | 排序号 |
| status | CHAR(1) | `0`=启用 `1`=禁用 |

### 5.3 动态路由流程

```
用户登录 → 前端路由守卫检测 → 调用 GET /admin/user/menus
    → 后端根据角色返回菜单树 + 权限码列表
    → permissionStore.generateRoutes() 递归注册路由到 Vue Router
    → SidebarMenuItem.vue 递归渲染侧边栏菜单
    → v-permission 指令控制按钮显隐
```

### 5.4 权限控制层

| 层 | 机制 | 说明 |
|----|------|------|
| **路由层** | 动态注册 | 无菜单权限的路由不会被注册，直接 403 |
| **菜单层** | 数据库驱动 | 侧边栏由 `sys_menu` 表动态生成 |
| **按钮层** | `v-permission` 指令 | 无权限按钮自动移除 DOM |
| **API 层** | `@RequirePermission` 注解 + AOP 切面 | 后端方法级权限校验 |
| **审计层** | `@OperLog` 注解 + AOP 切面 | 自动记录操作日志到 `sys_oper_log` |

### 5.5 管理端菜单树

```
首页 (/dashboard)
├── 系统管理 (/system)
│   ├── 用户管理 (system/user)          perms: admin:user:*
│   ├── 角色管理 (system/role)          perms: admin:role:*
│   ├── 菜单管理 (system/menu)          perms: admin:permission:*
│   ├── 参数配置 (system/config)
│   ├── 操作日志 (system/operLog)
│   └── ERP同步日志 (system/erpSyncLog)
├── 基础数据 (/base)
│   ├── 物料管理 (base/item)            perms: admin:item:*
│   ├── 设备台账 (base/equipment)       perms: admin:equipment:*
│   ├── 工序管理 (base/process)
│   ├── 工作单元 (base/workUnit)
│   ├── BOM管理 (base/bom)
│   └── 工艺路线 (base/route)
├── 生产执行 (/production)
│   ├── 工单管理 (production/workOrder) perms: admin:work-order:*
│   ├── 生产工序 (production/workProcess) perms: admin:work-process:*
│   ├── 安灯告警管理 (production/andonAlert) perms: admin:andon:*
│   ├── 设备保养 (production/maintenance)
│   ├── 设备维修工单 (production/repairOrder) perms: admin:repair:*
│   ├── 安全事件 (production/safetyEvent)
│   └── 安全培训 (production/safetyTraining)
├── 仓储管理 (/warehouse)
│   ├── 库位管理 (warehouse/location)
│   ├── 库存台账 (warehouse/inventory)  perms: admin:inventory:*
│   └── 出入库单 (warehouse/stockDoc)
├── 质量管理 (/quality)
│   ├── 质检单 (quality/inspection)     perms: admin:inspection:*
│   ├── 缺陷管理 (quality/defect)       perms: admin:defect:*
│   └── 质检项管理 (quality/inspectionItem)
└── 报表中心 (/report)
    ├── 生产工单报表 (report/workOrder) perms: admin:report:export
    ├── 库存报表 (report/inventory)
    ├── 质量检验报表 (report/quality)
    ├── 设备维修报表 (report/equipmentRepair)
    └── 安灯告警报表 (report/andon)
```

---

## 6. 本地运行说明

### 6.1 环境要求

| 软件 | 版本 | 说明 |
|------|------|------|
| JDK | 17 | 编译和运行必需 |
| Maven | 3.8+ | 或使用 `mvnw`（Maven Wrapper） |
| Node.js | 18+ | 管理端 + 小程序构建 |
| npm | 9+ | 随 Node.js 安装 |
| MySQL | 8.0+ | 数据库，utf8mb4 |
| RabbitMQ | 3.x | 消息队列（开发环境已启用，需本地运行） |
| 微信开发者工具 | 最新版 | 小程序预览调试 |

### 6.2 数据库初始化

**方式一：一键初始化（推荐）**

```bash
mysql -u root -p bike_assembly_mes < sql/init_database.sql
```

此脚本自动完成：建库 → 建表 → 插入菜单种子数据 → 创建 admin/123456 管理员 → 配置完整权限。幂等可重复执行。

**方式二：分步执行**

```bash
# 1. 创建数据库
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS bike_assembly_mes DEFAULT CHARSET utf8mb4"

# 2. 执行 DDL
mysql -u root -p bike_assembly_mes < sql/init.sql

# 3. 执行菜单字段迁移（添加 component/icon/visible/keep_alive/redirect 列）
mysql -u root -p bike_assembly_mes < sql/migration_add_menu_fields.sql

# 4. （可选）插入演示数据
mysql -u root -p bike_assembly_mes < sql/init_demo_data.sql
```

**修改数据库连接配置**（`bike-assembly-server/src/main/resources/application-dev.yml`）：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/bike_assembly_mes?...
    username: ${MYSQL_USERNAME:root}
    password: ${MYSQL_PASSWORD:123456}
```

也可通过环境变量覆盖：
```bash
export MYSQL_USERNAME=your_user
export MYSQL_PASSWORD=your_password
```

### 6.3 启动后端

```bash
# 编译（项目根目录）
./mvnw clean compile

# 启动（默认 http://localhost:8080）
./mvnw spring-boot:run
```

验证：
```bash
curl http://localhost:8080/admin/health
# → {"code":1,"msg":"success","data":"ok"}
```

### 6.4 启动管理端前端

```bash
cd bike-assembly-mes-web
npm install
npm run dev         # → http://localhost:5173
```

其他命令：
```bash
npm run build       # 生产构建
npm run preview     # 预览构建结果
```

### 6.5 启动微信小程序

```bash
cd bike-assembly-mes-miniapp
npm install
npm run dev:mp-weixin
```

编译输出在 `dist/dev/mp-weixin/`，用微信开发者工具导入该目录预览。开发时可在工具中选择"不校验合法域名"。

---

## 7. 接口文档

### 7.1 统一响应结构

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
| 500 | 服务器异常 |

### 7.2 鉴权方式

**管理端（Admin）双 Token 流程**
1. `POST /admin/user/login`（username + password）→ accessToken + refreshToken + 用户信息 + 权限
2. 普通业务请求 Header：`token: <accessToken>`
3. Access Token 过期 → `POST /admin/user/refresh-token` Header: `token: <refreshToken>` → 新双 Token
4. Refresh Token Rotation：同时换发新 Access Token 和新 Refresh Token
5. 前端调用 `GET /admin/user/menus` 获取菜单树和权限码
6. 根据菜单动态注册路由，根据权限码控制按钮显隐
7. 退出登录 → `POST /admin/user/logout` → 服务端撤销 Refresh Token

**微信小程序（App）双 Token 流程**
1. `POST /app/user/wx-login`（微信 code）→ accessToken + refreshToken + userInfo
2. 首次需 `POST /app/user/wx-bind`（tempToken + bindType）绑定管理端账号 → 双 Token
3. 普通业务请求 Header：`token: <accessToken>`
4. Access Token 过期 → `POST /app/user/refresh-token` → 新双 Token
5. 小程序前端自动刷新：并发请求只触发一次刷新
6. 退出登录 → `POST /app/user/logout` → 服务端撤销 Refresh Token

> 管理端和 App 端使用独立的 JWT 密钥和拦截器。Refresh Token 只能调用刷新接口，不可访问业务接口。

### 7.3 Apifox

| 项目 | ID |
|------|-----|
| 项目名称 | 自行车组装 |
| 项目 ID | 8555860 |
| 开发环境 ID | 47217796 |

---

## 8. 测试与验收

### 8.1 测试阶段

| 阶段 | 内容 | 用例数 | 通过率 |
|------|------|:--:|:--:|
| Phase 1 — 只读冒烟 | 全部 GET /list + GET /{id} | 28 | 100% ✅ |
| Phase 2 — 鉴权与参数校验 | 无 Token / 参数缺失 / 类型错误 | 87 | 100% ✅ |
| Phase 3A — 低风险 CRUD | 8 模块 POST/PUT/DELETE | 33 | 100% ✅ |
| Phase 3B — FK 依赖验证 | 5 模块含外键校验 | 31 | 100% ✅ |
| Phase 3C — 工序流转 | pro-work-process 完整测试 | 15 | 100% ✅ |
| Phase 3D — 高风险模块 | 10 模块包括用户/工单/仓储 | 80+ | 100% ✅ |
| 前端数据显示审计 | 25 模块 DB→API→前端字段映射 | — | 全部修复 ✅ |

### 8.2 验收结果（2026-07-15）

| 指标 | 结果 |
|------|:--:|
| HTTP 500 错误 | **0** ✅ |
| 后端编译 | **BUILD SUCCESS** ✅ |
| 管理端 TypeScript 类型检查 | **PASSED** ✅ |
| 管理端生产构建 | **PASSED** ✅ |
| 微信小程序编译 | **PASSED** ✅ |
| DTO Bean Validation | 全部模块 ✅ |
| FK 预校验 | 全部依赖 ✅ |
| RBAC 权限体系 | 角色/菜单/权限 ✅ |
| 动态菜单路由 | 数据库驱动 ✅ |
| OpenAPI 同步 | 已同步 ✅ |

---

## 9. 关键修复与变更

### 9.1 DTO Validation 体系
- 所有 DTO 增加 `@NotBlank`、`@NotNull`、`@Size` 注解
- POST 使用 `@Validated({Default, OnCreate.class})` 分组校验
- CHAR(1) 字段统一 `@Size(max=1)` 保护

### 9.2 FK 外键预校验
- Service 层新增/修改前主动检查关联数据存在性
- 返回友好中文提示（如"设备不存在"）

### 9.3 全局异常处理
- 分类处理：BusinessException → 0，MethodArgumentNotValidException → 400，AccessDeniedException → 403，Unknown → 500
- `DataIntegrityViolationException` 解析 `getMostSpecificCause()`，区分 FK/NOT NULL/Data too long

### 9.4 动态菜单路由（V3.2 核心变更）
- `sys_menu` 表新增 `component`、`icon`、`visible`、`keep_alive`、`redirect` 字段
- 管理端侧边栏由数据库菜单树动态渲染（`SidebarMenuItem.vue` 递归组件）
- Vue Router 路由不再硬编码，改为 `permissionStore.generateRoutes()` 动态注册
- `v-permission` 自定义指令实现按钮级权限控制
- 管理员（admin）自动获得全部权限，普通用户按角色过滤
- 新增 403/404 错误页面

### 9.5 前端字段名对齐
- 排查修复 25 个模块 DB→API→前端字段映射不一致问题

### 9.6 微信小程序
- 基于 uni-app Vue 3 构建，覆盖 10 个功能页面
- 微信一键登录 → 后端 code2session → JWT 签发
- 自定义底部导航栏 + 20+ SVG 图标

---

## 10. 演示数据

```bash
# 完整初始化（推荐）
mysql -u root -p bike_assembly_mes < sql/init_database.sql

# 仅演示数据
mysql -u root -p bike_assembly_mes < sql/init_demo_data.sql

# 仅清理
mysql -u root -p bike_assembly_mes < sql/dev-clean-demo-data.sql
```

默认管理员账号：`admin` / `123456`

---

## 11. 已知限制与后续计划

| 优先级 | 事项 | 状态 |
|:--:|------|:--:|
| ✅ | RBAC 权限体系 | V3.2 |
| ✅ | 动态菜单路由 | V3.2 |
| ✅ | 微信小程序端 | V3.2 |
| ✅ | 前端页面全覆盖（角色/菜单/操作日志/403/404） | V3.2 |
| ✅ | 管理端仪表盘 | V3.2 |
| ✅ | ERP 同步日志页面 | V3.2 |
| ✅ | 工序流转状态机完整闭环（工单/工序状态机、质检返工闭环、MQ 事务后发送、幂等并发控制） | V3.4 最终验收通过 |
| ✅ | Refresh Token 双 Token 认证（含 Rotation、重放检测、退出撤销） | 最终验收通过 |
| ✅ | 密码复杂度与账号安全（锁定、解锁、密码过期、强制改密） | 最终验收通过 |
| ❌ | 积木报表（JimuReport）集成 | 本版本不实施。保留现有固定报表和 EasyExcel 导出 |
| ❌ | 小程序离线缓存 | 本版本不实施。关键操作必须联网提交保证数据实时性 |

---

## 12. V3.4 工序流转状态机

### 12.1 工单状态

| Code | 状态 | 说明 |
|------|------|------|
| "0" | 已创建 | CREATED - 工单初始状态 |
| "4" | 已下达 | RELEASED - 下达后可开始生产 |
| "1" | 生产中 | IN_PROGRESS - 首工序开工自动触发 |
| "5" | 已暂停 | PAUSED - 暂停期间不可操作工序 |
| "2" | 已完工 | COMPLETED - 末工序完成自动触发 |
| "3" | 已关闭 | CLOSED - 终态 |
| "6" | 已取消 | CANCELLED - 终态 |

### 12.2 工序状态

| Code | 状态 | 说明 |
|------|------|------|
| "0" | 待开始 | PENDING - 等待前序完成 |
| "9" | 可开工 | READY - 前序已完成，可开始生产 |
| "1" | 进行中 | IN_PROGRESS - 正在生产中 |
| "3" | 待检 | WAIT_INSPECTION - 报工送检后等待质检 |
| "4" | 检验合格 | QUALIFIED - 质检通过，自动完成 |
| "5" | 检验不合格 | REJECTED - 质检不通过，需返工 |
| "6" | 返工中 | REWORK - 返工生产中 |
| "2" | 已完成 | COMPLETED - 终态 |
| "7" | 已跳过 | SKIPPED - 终态 |
| "8" | 已取消 | CANCELLED - 终态 |

### 12.3 关键规则

- **工序顺序**：从工艺路线 steps_json 解析，fallback 到 max(stepSeq)+1
- **stepSeq 唯一**：同一工单内 stepSeq 不重复（唯一索引约束）
- **前序校验**：前序工序未完成前，后序不能开工
- **报工数量**：原子 SQL 累加，不超过计划数量
- **并发控制**：乐观锁 version + 原子 UPDATE 条件
- **质检闭环**：REJECTED → REWORK → WAIT_INSPECTION（必须复检）
- **自动完工**：所有工序终端 → 工单自动 COMPLETED
- **MQ 事务后发送**：`@TransactionalEventListener(AFTER_COMMIT)`
- **幂等**：requestId 唯一索引 + MQ eventId 去重

### 12.4 Migration

- `sql/migration_v3.4_workflow_state_machine.sql` — 幂等 Migration
- 新增 `request_id` 列（pro_work_order, pro_work_process）
- 新增 `uk_wp_wo_step` 唯一索引（pro_work_process）
- 新增 `version` 列（qms_inspection）
- 新增 `pro_message_consume_log` 表

### 12.5 测试覆盖

| 层 | 测试数 | 说明 |
|----|--------|------|
| 后端 - 状态转换 | 32 | StatusTransitionValidator 单元测试 |
| 后端 - 认证安全 | 54 | AdminDualToken(4) + AppDualToken(3) + PasswordComplexity(10) + TokenChannelIsolation(4) + TokenTTL(4) + AuthIntegration(29) |
| 后端 - 状态机集成 | 20 | Schema信息查询(9) + 状态转换(4) + 枚举(1) + 幂等(4) + stepSeq(1) + SQL(1) |
| **后端合计** | **106** | **0 failures, 0 errors, 0 skipped** |
| 后端 - Testcontainers | 10+ | MySQL Migration + 全流程 + 并发 + MQ（需Docker，`-Ptestcontainers` 启用） |
| 管理端 - 状态映射 | 10 | 工单/工序/QC 状态标签和颜色 |
| 管理端 - 认证 | 12 | Token 刷新和权限 |
| **管理端合计** | **22** | **0 failures** |
| 小程序 - 状态映射 | 4 | 工单状态标签和 CSS 类 |
| 小程序 - 认证 | 13 | Token 刷新和权限 |
| **小程序合计** | **17** | **0 failures** |
| **总测试数** | **145** | **全部通过** |

注: 测试数据来自 `./mvnw clean test` 和 `npx vitest run` 真实命令输出。

---

## 13. 开发规范

本项目严格遵循 **苍穹外卖** 风格分层架构：

1. Controller 只做参数接收、校验、调用 Service、返回结果
2. 业务逻辑在 Service 层，事务在 ServiceImpl
3. 数据库操作在 Mapper 层，SQL 写在 Mapper XML 或注解
4. 所有组件 Spring IoC 管理（`@RestController`、`@Service`、`@Mapper`）
5. 使用构造器注入或 `@Autowired`，禁止手动 new
6. 分页使用 MyBatis-Plus `Page<T>` + `PageResult<T>`
7. 统一异常处理，禁止 Controller 到处 try-catch
8. 管理端前端动态路由注册 + 权限指令控制按钮
9. 小程序 request 封装统一处理 token 和错误提示
10. 不允许 TODO、伪代码、空方法

详细规范见 `.claude/CLAUDE.md`。

---

## 13. 快速上手

```bash
# 1. 数据库
mysql -u root -p bike_assembly_mes < sql/init_database.sql

# 2. 修改密码（如需要）
# 编辑 bike-assembly-server/src/main/resources/application-dev.yml

# 3. 启动后端
./mvnw clean compile spring-boot:run

# 4. 启动管理端（新终端）
cd bike-assembly-mes-web && npm install && npm run dev

# 5. 启动小程序（新终端）
cd bike-assembly-mes-miniapp && npm install && npm run dev:mp-weixin

# 6. 访问
# 管理端: http://localhost:5173  (admin / 123456)
# 小程序: 微信开发者工具导入 dist/dev/mp-weixin
```

---

**V3.2 · 2026-07-15**

🤖 Generated with [Claude Code](https://claude.com/claude-code)
