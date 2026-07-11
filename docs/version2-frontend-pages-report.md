# Version 2.1 前端页面补齐报告

## 1. V2.1 目标

根据 README.md 第 10 节"已知限制与后续计划"，V2.1 目标为：

> 补齐 Version 1 中后端 CRUD 已完成但前端页面缺失或不完整的模块，让系统前端功能覆盖更完整。

**实际发现**：README.md §10.3 已过时。原列出的 7 个"缺失或不完整"模块的页面**全部已存在**，且骨架完整（列表/新增/编辑/删除均已实现，路由+菜单入口均已配置）。V2.1 的实际工作是**修复字段映射错误 + 补充种子数据**，而非从零创建页面。

---

## 2. 审计发现摘要

| 模块 | 原 README 描述 | 实际情况 | V2.1 处理 |
|------|---------------|----------|-----------|
| `wms-location` | "（待补充）" | 页面完整，`locationType` 自由文本 vs DB 编码 W/A/L | Batch 1 修复 |
| `wms-stock-doc` | "（待补充）" | 页面完整，`docType`+`status` 字段映射错误 | Batch 1 修复 |
| `qms-defect` | 未提及缺失 | 页面完整，`status` 显示"启用/禁用"不合业务 | Batch 1 修复 |
| `sys-role` | "前端页面待补充" | 页面完整，无 demo 种子数据 | Batch 2 补充 |
| `sys-menu` | "前端页面待补充" | 页面完整，无 demo 种子数据 | Batch 2 补充 |
| `sys-oper-log` | "前端页面待补充" | 页面完整，`operType` 中英文不匹配 | Batch 2 修复 |
| `sys-user` | "CRUD 功能待完善" | 页面完整，CRUD 全部可用 | 无需修改 |

---

## 3. 已补齐/修复内容

### 3.1 Batch 1 — 仓储 + 质量字段映射修复

#### wms-location (`views/warehouse/location.vue`)

| 字段 | 修复前 | 修复后 |
|------|--------|--------|
| `locationType` 表单 | `<el-input>` 自由文本 | `<el-select>` 下拉 W/A/L |
| `locationType` 表格 | 原始值直出 | 中文映射：W→仓库, A→库区, L→库位 |
| 提交值 | 任意文本 | CHAR(1) 编码 W/A/L |

**对应后端接口**：`WmsLocationController` — `GET/POST /admin/wms-location`, `PUT/DELETE /admin/wms-location/{id}`

#### wms-stock-doc (`views/warehouse/stockDoc.vue`)

| 字段 | 修复前 | 修复后 |
|------|--------|--------|
| `docType` 表单 | 中文下拉（"入库单"/"出库单"/…） | 编码下拉：I=入库, O=出库, T=移库 |
| `docType` 表格 | 匹配中文值 | `docTypeLabel()`: I→入库, O→出库, T→移库 |
| `status` 表单 | 单选 0=启用/1=禁用 | Select: 0=草稿, 1=已提交, 2=已审核, 3=已作废 |
| `status` 表格 | Tag: 0=启用(green)/other=禁用(red) | Tag 按业务状态着色 |

**对应后端接口**：`WmsStockDocController` — `GET/POST /admin/wms-stock-doc`, `PUT/DELETE /admin/wms-stock-doc/{id}`

#### qms-defect (`views/quality/defect.vue`)

| 字段 | 修复前 | 修复后 |
|------|--------|--------|
| `status` 表单 | 单选 0=启用/1=禁用 | Select: 0=待处理, 1=处理中, 2=已闭环 |
| `status` 表格 | Tag: 0=启用(green)/other=禁用(red) | Tag: 0=danger(待处理), 1=warning(处理中), 2=success(已闭环) |

**对应后端接口**：`QmsDefectController` — `GET/POST /admin/qms-defect`, `PUT/DELETE /admin/qms-defect/{id}`

### 3.2 Batch 2 — 系统管理种子数据 + operType 修复

#### sys-role 种子数据 (`sql/dev-seed-demo-data.sql`)

新增 4 条 demo_ 角色：

| role_key | role_name | status |
|----------|-----------|:--:|
| `demo_admin` | demo_管理员 | 0 |
| `demo_manager` | demo_生产经理 | 0 |
| `demo_operator` | demo_操作员 | 0 |
| `demo_viewer` | demo_只读用户 | 0 |

清理策略：`DELETE FROM sys_role WHERE role_key LIKE 'demo_%'`（不影响 init.sql 中的 admin(1) 和 user(2)）

#### sys-menu 种子数据 (`sql/dev-seed-demo-data.sql`)

新增 **39 条**菜单数据，覆盖全部 6 个侧边栏分组：

| 顶级目录 (M) | 子菜单数 | perms 前缀 |
|-------------|:--:|------|
| 系统管理 | 6 | `demo_system:*` |
| 基础数据 | 6 | `demo_base:*` |
| 生产执行 | 7 | `demo_production:*` |
| 仓储库存 | 3 | `demo_warehouse:*` |
| 质量管理 | 3 | `demo_quality:*` |
| 报表中心 | 5 | `demo_report:*` |

清理策略：`DELETE FROM sys_menu WHERE perms LIKE 'demo_%'`

> ⚠️ 注意：sys-menu 页面当前 `menuType` 表单使用中文值（"目录"/"菜单"/"按钮"），但 DB 列是 `CHAR(1)`。种子数据直接使用编码 `M`/`C`。此 bug 已在 V2.1.1 修复。

#### sys-oper-log (`views/system/operLog.vue`)

| 字段 | 修复前 | 修复后 |
|------|--------|--------|
| `operType` 表单 value | 中文："新增"/"修改"/"删除"/… | 英文编码：`INSERT`/`UPDATE`/`DELETE`/`QUERY`/`EXPORT`/`OTHER` |
| `operType` 表单 label | 纯中文 | "新增 (INSERT)"/"修改 (UPDATE)"… |
| `operType` 表格 | 原始值直出 | `operTypeLabel()`: INSERT→新增, UPDATE→修改… |
| `operType` Tag 颜色 | 匹配中文值 | INSERT=success, DELETE=danger, UPDATE=warning |

**对应后端接口**：`SysOperLogController` — `GET/POST /admin/sys-oper-log`, `PUT/DELETE /admin/sys-oper-log/{id}`

### 3.3 Batch 3 — sys-user

**无需修改**。页面已实现完整 CRUD，包括：

- 列表展示（走后端搜索参数）
- 新增用户（密码必填校验）
- 编辑用户（密码可选，留空不修改密码）
- 删除用户（Popconfirm 确认）
- computed rules 区分新增/编辑校验规则
- request 拦截器统一错误处理

### 3.4 Batch 4 — V2.1.1 sys-menu menuType 修复

#### sys-menu (`views/system/menu.vue`)

**背景**：V2.1 报告中已知问题 #1 指出，sys-menu 页面 `menuType` 表单使用中文值（"目录"/"菜单"/"按钮"），但数据库 `sys_menu.menu_type` 是 `CHAR(1)`，种子数据使用 `M`/`C`/`F` 编码。前端提交中文值到 `CHAR(1)` 字段会导致截断或数据库错误。

| 字段 | 修复前 | 修复后 |
|------|--------|--------|
| `menuType` 表单 | `<el-option>` value="目录"/"菜单"/"按钮" | value="M"/"C"/"F"，label="目录 (M)"/"菜单 (C)"/"按钮 (F)" |
| `menuType` 表格 Tag | 匹配中文值，type: ''/success/warning | 匹配编码 M/C/F，显示中文："目录"/"菜单"/"按钮"，type: primary/success/warning |
| 提交值 | "目录"/"菜单"/"按钮"（中文 → CHAR(1) 截断） | "M"/"C"/"F"（正确编码） |
| 搜索栏 placeholder | "菜单类型（本地筛选）" | "M/C/F（本地筛选）" |
| `openapi.yaml` SysMenuDTO.menuType | `maxLength: 1`（无 enum） | + `enum: [M, C, F]`，description 统一为 "M=目录，C=菜单，F=按钮" |
| `openapi.yaml` SysMenuVO.menuType | 无 description/maxLength | + `description: M=目录，C=菜单，F=按钮` + `maxLength: 1` |
| `types/api.ts` SysMenu.menuType | `menuType: string` | + `/** M=目录, C=菜单, F=按钮 */ menuType: string` |

**修改文件**：
- `bike-assembly-mes-web/src/views/system/menu.vue` — 表单 + 表格 + 搜索栏
- `bike-assembly-mes-web/src/types/api.ts` — 注释
- `docs/openapi.yaml` — SysMenuDTO + SysMenuVO 约束

**构建结果**：✅ `npm run build` 成功（vue-tsc 零错误，vite build 11.51s）

---


## 4. 每个页面对应接口

| 页面 | 路由路径 | 列表接口 | 新增接口 | 编辑接口 | 删除接口 |
|------|---------|---------|---------|---------|---------|
| 库位管理 | `/warehouse/location` | `GET /admin/wms-location/list` | `POST /admin/wms-location` | `PUT /admin/wms-location/{id}` | `DELETE /admin/wms-location/{id}` |
| 库存单据 | `/warehouse/stock-doc` | `GET /admin/wms-stock-doc/list` | `POST /admin/wms-stock-doc` | `PUT /admin/wms-stock-doc/{id}` | `DELETE /admin/wms-stock-doc/{id}` |
| 缺陷管理 | `/quality/defect` | `GET /admin/qms-defect/list` | `POST /admin/qms-defect` | `PUT /admin/qms-defect/{id}` | `DELETE /admin/qms-defect/{id}` |
| 角色管理 | `/system/role` | `GET /admin/sys-role/list` | `POST /admin/sys-role` | `PUT /admin/sys-role/{id}` | `DELETE /admin/sys-role/{id}` |
| 菜单管理 | `/system/menu` | `GET /admin/sys-menu/list` | `POST /admin/sys-menu` | `PUT /admin/sys-menu/{id}` | `DELETE /admin/sys-menu/{id}` |
| 操作日志 | `/system/oper-log` | `GET /admin/sys-oper-log/list` | `POST /admin/sys-oper-log` | `PUT /admin/sys-oper-log/{id}` | `DELETE /admin/sys-oper-log/{id}` |
| 用户管理 | `/system/user` | `GET /admin/sys-user/list` | `POST /admin/sys-user` | `PUT /admin/sys-user/{id}` | `DELETE /admin/sys-user/{id}` |

---

## 5. 修改文件清单

| # | 文件 | 修改行数 | 说明 |
|---|------|:--:|------|
| 1 | `bike-assembly-mes-web/src/views/warehouse/location.vue` | +19 -4 | locationType 下拉改造 |
| 2 | `bike-assembly-mes-web/src/views/warehouse/stockDoc.vue` | +48 -12 | docType I/O/T + status 业务状态 |
| 3 | `bike-assembly-mes-web/src/views/quality/defect.vue` | +27 -6 | status 缺陷处理状态 |
| 4 | `bike-assembly-mes-web/src/views/system/operLog.vue` | +27 -6 | operType 英文编码 |
| 5 | `sql/dev-seed-demo-data.sql` | +112 -4 | sys_role + sys_menu 清理+种子数据 |
| 6 | `bike-assembly-mes-web/src/views/system/menu.vue` | +5 -5 | V2.1.1: menuType 编码化 M/C/F |
| 7 | `bike-assembly-mes-web/src/types/api.ts` | +1 -1 | V2.1.1: SysMenu.menuType 注释 |
| 8 | `docs/openapi.yaml` | +4 -2 | V2.1.1: SysMenuDTO enum + SysMenuVO 描述 |

**总计**: 8 个文件，V2.1 +201/-32，V2.1.1 +10/-8。

**未修改的文件（已验证完整）**：

- `bike-assembly-mes-web/src/views/system/user.vue` — 已完善
- `bike-assembly-mes-web/src/views/system/role.vue` — 骨架完整
- `bike-assembly-mes-web/src/views/system/menu.vue` — ✅ V2.1.1 已修复 menuType 编码问题
- 所有 `src/api/*.ts` — 无需修改（V2.1.1 仅修改注释）
- `src/types/api.ts` — V2.1.1 补充 menuType 注释
- `src/router/index.ts` — 无需修改
- `src/layout/index.vue` — 无需修改

---

## 6. 构建结果

```
npm run build (vue-tsc && vite build)

Batch 1 构建:
  ✅ TypeScript type check: PASSED (零错误)
  ✅ Vite production build: PASSED (21.94s)

Batch 2 构建:
  ✅ TypeScript type check: PASSED (零错误)
  ✅ Vite production build: PASSED (12.51s)

V2.1.1 构建:
  ✅ TypeScript type check: PASSED (零错误)
  ✅ Vite production build: PASSED (11.51s)

最终状态: BUILD SUCCESS
```

已有的 warning（非本次引入）：
- Sass legacy JS API deprecation
- Chunk size >500KB (Element Plus)
- vueuse/core pure annotation position

---

## 7. 已知问题

### 7.1 本次未修复（不在 V2.1 范围）

| # | 问题 | 模块 | 严重度 | 状态 |
|---|------|------|:--:|:--:|
| 1 | ~~`sys-menu` 页面 `menuType` 表单发中文值到 `CHAR(1)` DB 列~~ | sys-menu | — | ✅ V2.1.1 已修复 |
| 2 | `wms-stock-doc` 旧 demo 数据 `docType` 可能是中文值 | wms-stock-doc | 🟡 中 | 数据迁移 |
| 3 | `sys-oper-log` demo 数据 `operUser='admin'` 不带 `demo_` 前缀 | sys-oper-log | 🟢 低 | 数据清理 |
| 4 | `init.sql` 中 sys_role INSERT 使用 `role_code` 但 DDL 定义 `role_key` | 数据库 | 🟡 中 | DDL/init 一致性 |
| 5 | 所有 `/list` 接口无分页 | 全局 | 🔴 高 | V2.2 |
| 6 | `sys_menu` 表示无 `create_time` 列 | sys-menu | 🟢 低 | DDL 补充 |

### 7.2 设计决策说明

- **wms-stock-doc status 枚举**（0=草稿/1=已提交/2=已审核/3=已作废）基于一般 WMS 业务惯例暂定，如业务方有不同定义可调整。
- **qms-defect status 枚举**（0=待处理/1=处理中/2=已闭环）同理。
- **sys-menu menu_type 编码**（M=目录/C=菜单/F=按钮）已在 V2.1.1 中同步修复，表单和表格均使用编码值。

---

## 8. 下一步建议

### ✅ 建议进入 V2.2：全局分页改造

V2.2 目标（按 README §10.1）：

1. 为高频 `/list` 接口增加分页参数（page/size）
2. 接入 MyBatis-Plus 分页插件
3. 前端统一分页组件
4. `PageResult` 类接入 Controller

**优先级**: 🔴 高（当前所有列表接口全量返回，数据量大时性能问题显著）

### 后续版本规划参考

| 版本 | 内容 | 优先级 |
|------|------|:--:|
| V2.2 | 全局分页改造 | 🔴 高 |
| V2.3 | 工序流转状态机 | 🟡 中 |
| V2.4 | 动态菜单路由（接入 sys_menu 表） | 🟡 中 |
| V2.5 | RabbitMQ 端到端测试 | 🟢 低 |
| V2.6 | 积木报表完整集成 | 🟢 低 |

---

**Version 2.1 · 2026-07-11**

🤖 Generated with [Claude Code](https://claude.com/claude-code)
