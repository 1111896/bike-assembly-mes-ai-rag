# Phase 3D — 高风险接口完整分析报告

**分析时间**: 2026-07-10  
**分析范围**: Phase 3D 高风险模块（10 个模块）  
**分支**: `dev-lzy`  
**状态**: ✅ 分析完成（仅分析，未执行任何 POST/PUT/DELETE）

---

## 一、风险分级总览

| 级别 | 含义 | 模块数 | 策略 |
|:--:|------|:--:|------|
| **D3** | 🚫 禁止 POST/PUT/DELETE | 6 | 只允许 GET、鉴权、参数校验分析，不执行任何写操作 |
| **D2** | ⚠️ 需专项方案，不直接执行写测试 | 2 | 3 层 FK 链 + 多表引用，需独立测试方案 |
| **D2-light** | ⚠️ 偏 D2，但 FK 全 NULLABLE | 1 | 需先确认不会触发 MQ/通知，再决定是否 test_ CRUD |
| **D1** | ✅ 唯一候选写测试模块 | 1 | 叶子表、无 FK，可用 test_ 前缀安全隔离，但需单独授权 |

### 分级明细

| # | 模块 | 路径 | 分级 | 写操作风险 |
|---|------|------|:--:|------|
| 1 | sys-user | `/admin/sys-user` | **D3** | 🔴 可删除真实用户、修改密码、越权提权 |
| 2 | sys-role | `/admin/sys-role` | **D3** | 🔴 可修改/删除角色权限，影响全系统访问控制 |
| 3 | sys-menu | `/admin/sys-menu` | **D3** | 🔴 可修改/删除菜单，破坏导航和权限体系 |
| 4 | erp-sync-log | `/admin/erp-sync-log` | **D3** | 🔴 写入可能触发 ERP 同步，影响外部系统 |
| 5 | wms-inventory | `/admin/wms-inventory` | **D3** | 🔴 修改真实库存数量，影响财务/ERP |
| 6 | wms-stock-doc | `/admin/wms-stock-doc` | **D3** | 🔴 修改真实库存单据，影响出入库记录 |
| 7 | pro-work-order | `/admin/pro-work-order` | **D2** | 🟡 修改工单，3 层 FK 链 + 4 个引用表 |
| 8 | qms-inspection | `/admin/qms-inspection` | **D2** | 🟡 修改质检单，FK 链 + qms_defect 引用 |
| 9 | andon-alert | `/admin/andon-alert` | **D2-light** | 🟡 3 FK 全 NULLABLE，需先确认 MQ/通知风险 |
| 10 | saf-safety-event | `/admin/saf-safety-event` | **D1** | 🟢 叶子表、无 FK、可安全隔离测试 |

> ⚠️ **重要**: 本轮只做分析和分级，不执行任何 POST/PUT/DELETE 操作，不修改代码。

---

## 二、逐模块详细分析

---

### 2.1 sys-user（用户管理）— D3 🚫

**接口**: `/admin/sys-user`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/admin/sys-user/list` | 查询用户列表（支持 username/nickname 筛选） |
| GET | `/admin/sys-user/{id}` | 查询用户详情 |
| POST | `/admin/sys-user` | 新增用户（BCrypt 密码加密后入库） |
| PUT | `/admin/sys-user/{id}` | 修改用户（可重置密码） |
| DELETE | `/admin/sys-user/{id}` | 删除用户（物理删除） |

**表结构**:

| 列 | 类型 | 约束 |
|----|------|------|
| user_id | BIGINT | PK AUTO_INCREMENT |
| username | VARCHAR(64) | NOT NULL, UNIQUE |
| password | VARCHAR(128) | NOT NULL（BCrypt 密文） |
| nickname | VARCHAR(64) | NULL |
| phone | VARCHAR(20) | NULL |
| role_id | BIGINT | NULL, FK → sys_role.role_id |
| status | CHAR(1) | NOT NULL, DEFAULT '0' |
| create_time | DATETIME | NOT NULL, DEFAULT CURRENT_TIMESTAMP |

**FK 关系**:
- `role_id` → `sys_role.role_id`（FK `fk_sys_user_role_id`）
- 无子表引用（sys_user 是叶子表）

**Controller 校验**: ❌ 无 @Validated  
**DTO 校验**: ❌ 零 Validator 注解  
**Service 唯一性校验**: ✅ `checkUsernameUnique`（username 唯一）  
**Service FK 校验**: ❌ 无 role_id 存在性校验  
**Service 删除保护**: ❌ 无（允许删除 admin 用户，不做任何拦截）  

**🔴 禁止操作**:
1. ❌ 删除真实用户（包括 admin, id=1）
2. ❌ 修改 admin 用户密码
3. ❌ 修改已存在用户的 role_id（越权提权）
4. ❌ POST 创建后门账户

**已知风险**:
- `deleteUser` 无任何保护：可删除 admin（id=1）导致系统无管理员
- `updateUser` 无 role_id 存在性校验：可设置不存在的角色
- `deleteUser` 不检查 FK 引用：DB 有 `ON DELETE SET NULL` 或 `RESTRICT` 需确认

**种子数据**:
```sql
INSERT INTO sys_user VALUES (1, 'admin', '$2a$10$...', '系统管理员', '13800000000', 1, '0', NOW());
-- 密码: 123456, role_id=1 (管理员角色)
```

**推荐测试策略**: 
- ✅ GET list / GET by id — 只读安全
- ✅ 参数校验分析（检查 DTO Validator 缺失）
- ✅ 鉴权分析（检查 JWT 拦截器覆盖）
- ❌ 不执行 POST/PUT/DELETE

---

### 2.2 sys-role（角色管理）— D3 🚫

**接口**: `/admin/sys-role`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/admin/sys-role/list` | 查询角色列表 |
| GET | `/admin/sys-role/{id}` | 查询角色详情 |
| POST | `/admin/sys-role` | 新增角色 |
| PUT | `/admin/sys-role/{id}` | 修改角色 |
| DELETE | `/admin/sys-role/{id}` | 删除角色 |

**表结构**:

| 列 | 类型 | 约束 |
|----|------|------|
| role_id | BIGINT | PK AUTO_INCREMENT |
| role_name | VARCHAR(64) | NOT NULL |
| role_key | VARCHAR(64) | NOT NULL, UNIQUE |
| status | CHAR(1) | NOT NULL, DEFAULT '0' |
| create_time | DATETIME | NOT NULL, DEFAULT CURRENT_TIMESTAMP |

**FK 关系**:
- 被子表引用：`sys_user.role_id` → `sys_role.role_id`
- 出向 FK：无

**Controller 校验**: ❌ 无 @Validated  
**DTO 校验**: ❌ 零 Validator 注解  
**Service 唯一性校验**: ✅ `checkRoleKeyUnique`（roleKey 唯一）  
**Service 删除保护**: ❌ 无（不检查 sys_user 是否引用此角色）  

**🔴 禁止操作**:
1. ❌ 删除已分配给用户的角色（会导致 FK 约束错误或孤儿 role_id）
2. ❌ 修改管理员角色（role_id=1）的 role_key
3. ❌ 创建伪管理员角色

**已知风险**:
- `deleteRole` 不检查 `sys_user.role_id` 引用：删除有用户使用的角色会触发 DB FK 约束错误
- 种子数据 INSERT 有 Bug：使用 `role_code` 列名但实际列名是 `role_key`

**种子数据**:
```sql
INSERT INTO sys_role VALUES (1, '管理员', 'admin', '0', NOW());  -- 注意：SQL 文件写的是 role_code!
INSERT INTO sys_role VALUES (2, 'user', '普通用户', '0', NOW());
```

**推荐测试策略**: 
- ✅ GET list / GET by id — 只读
- ✅ 文档分析（角色-用户关系）
- ❌ 不执行 POST/PUT/DELETE

---

### 2.3 sys-menu（菜单管理）— D3 🚫

**接口**: `/admin/sys-menu`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/admin/sys-menu/list` | 查询菜单列表 |
| GET | `/admin/sys-menu/{id}` | 查询菜单详情 |
| POST | `/admin/sys-menu` | 新增菜单 |
| PUT | `/admin/sys-menu/{id}` | 修改菜单 |
| DELETE | `/admin/sys-menu/{id}` | 删除菜单 |

**表结构**:

| 列 | 类型 | 约束 |
|----|------|------|
| menu_id | BIGINT | PK AUTO_INCREMENT |
| parent_id | BIGINT | NOT NULL, DEFAULT 0（self-ref, 无 FK） |
| menu_name | VARCHAR(64) | NOT NULL |
| path | VARCHAR(128) | NULL |
| perms | VARCHAR(128) | NULL（权限标识） |
| menu_type | CHAR(1) | NOT NULL, DEFAULT 'M' |
| order_num | INT | NULL, DEFAULT 0 |
| status | CHAR(1) | NOT NULL, DEFAULT '0' |

**FK 关系**: 无（parent_id 自引用未声明 FK）  
**子表引用**: 无  

**Controller 校验**: ❌ 无 @Validated  
**DTO 校验**: ❌ 零 Validator 注解  
**Service 唯一性校验**: ❌ 无（不校验 menu_name 或 perms 唯一性）  
**Service 删除保护**: ❌ 无（不检查子菜单、不检查角色-菜单关联）  

**🔴 禁止操作**:
1. ❌ 删除现有菜单（前端导航断裂）
2. ❌ 修改已有菜单的 perms（权限标识变更导致访问控制失效）
3. ❌ 修改已有菜单的 parent_id（树结构断裂）

**已知风险**:
- 无任何唯一性校验：允许创建同名菜单
- 无 parent_id 校验：可指向不存在的父菜单
- 无删除保护：删除父菜单不处理子菜单
- 无 perms 唯一性约束

**推荐测试策略**: 
- ✅ GET list / GET by id — 只读
- ✅ 鉴权分析
- ❌ 不执行 POST/PUT/DELETE

---

### 2.4 erp-sync-log（ERP 同步日志）— D3 🚫

**接口**: `/admin/erp-sync-log`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/admin/erp-sync-log/list` | 查询同步日志列表 |
| GET | `/admin/erp-sync-log/{id}` | 查询同步日志详情 |
| POST | `/admin/erp-sync-log` | 新增同步日志 |
| PUT | `/admin/erp-sync-log/{id}` | 修改同步日志 |
| DELETE | `/admin/erp-sync-log/{id}` | 删除同步日志 |

**表结构**:

| 列 | 类型 | 约束 |
|----|------|------|
| sync_id | BIGINT | PK AUTO_INCREMENT |
| biz_type | VARCHAR(64) | NOT NULL |
| biz_id | VARCHAR(64) | NULL |
| sync_direction | CHAR(1) | NOT NULL |
| sync_status | CHAR(1) | NOT NULL, DEFAULT '0' |
| request_data | JSON | NULL |
| response_data | JSON | NULL |
| sync_time | DATETIME | NOT NULL, DEFAULT CURRENT_TIMESTAMP |

**FK 关系**: 无  
**子表引用**: 无（叶子表）  

**Controller 校验**: ❌ 无 @Validated  
**DTO 校验**: ❌ 零 Validator 注解  
**Service 唯一性校验**: ❌ 无  

**🔴 禁止操作**:
1. ❌ POST 伪造 ERP 同步日志
2. ❌ PUT 修改已同步的记录（破坏同步审计追踪）
3. ❌ DELETE 删除同步日志（破坏审计完整性）

**已知风险**:
- `request_data` 和 `response_data` 是 JSON 列，但 DTO 中声明为 `String`
- 无任何 data 格式校验
- 同步日志本质上是只追加的审计日志，不应支持 PUT/DELETE

**推荐测试策略**: 
- ✅ GET list / GET by id — 只读
- ✅ 接口契约审计（建议移除 PUT/DELETE）
- ❌ 不执行 POST/PUT/DELETE

---

### 2.5 wms-inventory（库存管理）— D3 🚫

**接口**: `/admin/wms-inventory`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/admin/wms-inventory/list` | 查询库存列表（支持 itemCode/itemName/warehouseName 筛选） |
| GET | `/admin/wms-inventory/{id}` | 查询库存详情 |
| POST | `/admin/wms-inventory` | 新增库存记录 |
| PUT | `/admin/wms-inventory/{id}` | 修改库存（可改 qty/locked_qty） |
| DELETE | `/admin/wms-inventory/{id}` | 删除库存记录 |

**表结构**:

| 列 | 类型 | 约束 |
|----|------|------|
| inventory_id | BIGINT | PK AUTO_INCREMENT |
| item_id | BIGINT | NOT NULL, FK → base_item.item_id |
| location_id | BIGINT | NOT NULL, FK → wms_location.location_id |
| qty | DECIMAL(18,4) | NOT NULL, DEFAULT 0 |
| locked_qty | DECIMAL(18,4) | NOT NULL, DEFAULT 0 |
| batch_no | VARCHAR(64) | NULL |
| update_time | DATETIME | NOT NULL, ON UPDATE CURRENT_TIMESTAMP |

**FK 关系**:
- `item_id` → `base_item.item_id`
- `location_id` → `wms_location.location_id`
- 无子表引用（叶子表）

**Service 唯一性校验**: ✅ 复合唯一：`itemId + locationId + batchNo`  
**Service 删除保护**: ✅ `countReferences`（但目前总是 0，预留给未来扩展）  

**🔴 禁止操作**:
1. ❌ 修改真实库存数量（qty/locked_qty）— 影响 ERP 和财务
2. ❌ 删除真实库存记录 — 丢失库存历史
3. ❌ POST 创建虚假库存（可能与真实库存编码冲突）

**已知风险**:
- `update_time` 有 `ON UPDATE CURRENT_TIMESTAMP`，每次修改自动刷新
- 库存数据通常由 MQ/ERP 同步，手动写入可能导致数据不一致
- 无 `status` 列（无软删除/冻结机制）

**推荐测试策略**: 
- ✅ GET list / GET by id — 只读
- ✅ 参数校验分析
- ❌ 不执行 POST/PUT/DELETE

---

### 2.6 wms-stock-doc（库存单据）— D3 🚫

**接口**: `/admin/wms-stock-doc`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/admin/wms-stock-doc/list` | 查询单据列表 |
| GET | `/admin/wms-stock-doc/{id}` | 查询单据详情 |
| POST | `/admin/wms-stock-doc` | 新增单据 |
| PUT | `/admin/wms-stock-doc/{id}` | 修改单据 |
| DELETE | `/admin/wms-stock-doc/{id}` | 删除单据 |

**表结构**:

| 列 | 类型 | 约束 |
|----|------|------|
| doc_id | BIGINT | PK AUTO_INCREMENT |
| doc_no | VARCHAR(64) | NOT NULL, UNIQUE |
| doc_type | CHAR(1) | NOT NULL |
| related_order_no | VARCHAR(64) | NULL |
| status | CHAR(1) | NOT NULL, DEFAULT '0' |
| details_json | JSON | NOT NULL |
| create_time | DATETIME | NOT NULL, DEFAULT CURRENT_TIMESTAMP |

**FK 关系**: 无  
**子表引用**: 无（叶子表）  

**Service 唯一性校验**: ❌ 无（虽有 DB UNIQUE 约束，Service 层不检查）  

**🔴 禁止操作**:
1. ❌ POST 创建虚假出入库单据
2. ❌ PUT 修改已完成的单据（破坏审计追踪）
3. ❌ DELETE 删除单据（破坏库存流水完整性）

**已知风险**:
- `details_json` 是 JSON 列，DTO 声明为 `String`
- 无 doc_no 唯一性 Service 层校验（仅靠 DB UK 约束）
- 库存单据通常不可逆，PUT/DELETE 在业务上不合理

**推荐测试策略**: 
- ✅ GET list / GET by id — 只读
- ✅ 接口契约审计
- ❌ 不执行 POST/PUT/DELETE

---

### 2.7 pro-work-order（生产工单）— D2 ⚠️

**接口**: `/admin/pro-work-order`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/admin/pro-work-order/list` | 查询工单列表（orderNo/productName 筛选） |
| GET | `/admin/pro-work-order/{id}` | 查询工单详情 |
| POST | `/admin/pro-work-order` | 新增工单 |
| PUT | `/admin/pro-work-order/{id}` | 修改工单 |
| DELETE | `/admin/pro-work-order/{id}` | 删除工单 |

**表结构**:

| 列 | 类型 | 约束 |
|----|------|------|
| work_order_id | BIGINT | PK AUTO_INCREMENT |
| work_order_no | VARCHAR(64) | NOT NULL, UNIQUE |
| order_no | VARCHAR(64) | NULL |
| item_id | BIGINT | NOT NULL, FK → base_item.item_id |
| plan_qty | DECIMAL(18,4) | NOT NULL, DEFAULT 0 |
| unit | VARCHAR(16) | NOT NULL |
| plan_start_time | DATETIME | NULL |
| plan_end_time | DATETIME | NULL |
| work_unit_id | BIGINT | NULL, FK → base_work_unit.unit_id |
| route_id | BIGINT | NULL, FK → base_route.route_id |
| status | CHAR(1) | NOT NULL, DEFAULT '0' |
| create_time | DATETIME | NOT NULL, DEFAULT CURRENT_TIMESTAMP |

**FK 依赖链（3 层）**:
```
base_item (物料) ──→ pro_work_order (工单)
base_work_unit (工作单元) ──→ pro_work_order (工单)
base_route (工艺路线) ──→ pro_work_order (工单)
```

**被引用关系（4 个子表）**:
```
pro_work_order ──→ pro_work_process (工序流转)
               ──→ qms_inspection (质检单)
               ──→ qms_defect (缺陷记录)
               ──→ andon_alert (安灯告警)
```

**Service 唯一性校验**: ✅ `checkWorkOrderNoUnique`  
**Service 删除保护**: ✅ `countReferences`（阻止有子引用的删除）  

**🔴 特别标记**:
1. ❌ 禁止修改真实工单的 status（影响生产执行）
2. ❌ 禁止删除有工序流转记录的工单
3. ❌ 禁止修改 item_id（换产品）

**⚠️ 测试前置数据需求**:
```
完整 CRUD 测试需要:
Step 1: 创建 base_item（物料）
Step 2: 创建 base_work_unit（工作单元，可选）
Step 3: 创建 base_route（工艺路线，可选）
Step 4: POST pro-work-order ← 目标
Step 5: DELETE pro-work-order（需先删所有子表引用）
```

**推荐测试策略**: 
- ✅ GET list / GET by id — 只读安全
- ⚠️ POST/PUT/DELETE — 需要专项测试方案（含完整前置数据脚本和子表清理）
- ⚠️ 不纳入 Phase 3 自动化测试范围

---

### 2.8 qms-inspection（质检单）— D2 ⚠️

**接口**: `/admin/qms-inspection`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/admin/qms-inspection/list` | 查询质检单列表（inspectionNo/itemName/inspector 筛选） |
| GET | `/admin/qms-inspection/{id}` | 查询质检单详情 |
| POST | `/admin/qms-inspection` | 新增质检单 |
| PUT | `/admin/qms-inspection/{id}` | 修改质检单 |
| DELETE | `/admin/qms-inspection/{id}` | 删除质检单 |

**表结构**:

| 列 | 类型 | 约束 |
|----|------|------|
| inspection_id | BIGINT | PK AUTO_INCREMENT |
| inspection_no | VARCHAR(64) | NOT NULL, UNIQUE |
| work_order_id | BIGINT | NOT NULL, FK → pro_work_order.work_order_id |
| process_id | BIGINT | NULL, FK → base_process.process_id |
| result | CHAR(1) | NOT NULL, DEFAULT '0' |
| details_json | JSON | NOT NULL |
| inspector | VARCHAR(64) | NULL |
| inspection_time | DATETIME | NOT NULL, DEFAULT CURRENT_TIMESTAMP |
| status | CHAR(1) | NOT NULL, DEFAULT '1' ⚠️ |

> ⚠️ **注意**: `status` 默认值是 `'1'`，与其他表（默认 `'0'`）不同。

**FK 依赖链**:
```
base_item → pro_work_order → qms_inspection
base_process ──→ qms_inspection
```

**被引用关系**:
```
qms_inspection ──→ qms_defect (缺陷记录)
```

**Service 唯一性校验**: ✅ `checkInspectionNoUnique`  
**Service 删除保护**: ✅ `countReferences`（检查缺陷记录引用）  

**🔴 特别标记**:
1. ❌ 禁止修改真实质检单的 result/status
2. ❌ 禁止删除有缺陷记录的质检单
3. ❌ 禁止修改 work_order_id（换工单）

**⚠️ 测试前置数据需求**:
```
完整 CRUD 测试需要:
Step 1: 创建 base_item
Step 2: 创建 pro_work_order（依赖 base_item）
Step 3: 创建 base_process（可选）
Step 4: POST qms-inspection ← 目标
Step 5: DELETE qms-inspection（需先删 qms_defect 引用）
```

**推荐测试策略**: 
- ✅ GET list / GET by id — 只读安全
- ⚠️ POST/PUT/DELETE — 需要专项方案（依赖 pro-work-order + base_item）

---

### 2.9 andon-alert（安灯告警）— D2-light / D2 偏 D1

**接口**: `/admin/andon-alert`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/admin/andon-alert/list` | 查询告警列表 |
| GET | `/admin/andon-alert/{id}` | 查询告警详情 |
| POST | `/admin/andon-alert` | 新增告警 |
| PUT | `/admin/andon-alert/{id}` | 修改告警 |
| DELETE | `/admin/andon-alert/{id}` | 删除告警 |

**表结构**:

| 列 | 类型 | 约束 |
|----|------|------|
| alert_id | BIGINT | PK AUTO_INCREMENT |
| alert_no | VARCHAR(64) | NOT NULL, UNIQUE |
| work_order_id | BIGINT | **NULL**, FK → pro_work_order.work_order_id |
| unit_id | BIGINT | **NULL**, FK → base_work_unit.unit_id |
| equipment_id | BIGINT | **NULL**, FK → base_equipment.equipment_id |
| alert_type | VARCHAR(64) | NOT NULL |
| alert_level | CHAR(1) | NOT NULL, DEFAULT '1' |
| status | CHAR(1) | NOT NULL, DEFAULT '0' |
| create_time | DATETIME | NOT NULL, DEFAULT CURRENT_TIMESTAMP |
| handle_time | DATETIME | NULL |

**FK 关系**: 3 个 FK **全部 NULLABLE**（work_order_id, unit_id, equipment_id）  
**子表引用**: 无（叶子表）  

**特点**: 所有 3 个 FK 均可为 NULL，意味着创建安灯告警**不需要任何前置数据**（只需 alert_no + alert_type + alert_level + status）。

**⚠️ MQ/通知风险**: 
- 存在 `AndonMessageListener.java` 监听器，POST 可能触发 RabbitMQ 消息
- **必须先在 Step 3 中确认**：阅读 Listener 代码和 RabbitMQ 配置，确认 POST 是否自动发送消息
- 如果无 MQ 触发：可降级为 D1，在 Step 2 之后执行 test_ CRUD
- 如果有 MQ 触发：维持 D2-light，只做 GET + 鉴权，不执行写操作

**推荐测试策略**: 
- ✅ GET list / GET by id — 只读
- ⚠️ 需先确认 MQ/通知风险（Step 3），再决定是否 test_ CRUD
- ⚠️ 如执行写测试，全部 FK 可置 NULL 避免前置数据依赖

---

### 2.10 saf-safety-event（安全事件）— D1 ✅

**接口**: `/admin/saf-safety-event`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/admin/saf-safety-event/list` | 查询安全事件列表 |
| GET | `/admin/saf-safety-event/{id}` | 查询安全事件详情 |
| POST | `/admin/saf-safety-event` | 新增安全事件 |
| PUT | `/admin/saf-safety-event/{id}` | 修改安全事件 |
| DELETE | `/admin/saf-safety-event/{id}` | 删除安全事件 |

**表结构**:

| 列 | 类型 | 约束 |
|----|------|------|
| event_id | BIGINT | PK AUTO_INCREMENT |
| parent_id | BIGINT | NOT NULL, DEFAULT 0（self-ref, 无 FK） |
| event_type | CHAR(1) | NOT NULL |
| title | VARCHAR(128) | NOT NULL |
| level | CHAR(1) | NULL |
| responsible_user | VARCHAR(64) | NULL |
| status | CHAR(1) | NOT NULL, DEFAULT '0' |
| event_time | DATETIME | NOT NULL, DEFAULT CURRENT_TIMESTAMP |
| close_time | DATETIME | NULL |

**FK 关系**: 无任何 FK 约束  
**子表引用**: 无（叶子表）  

**特点**: 
- **最简单的 D 类模块**：无 FK、无唯一约束、叶子表
- parent_id 自引用但无 FK 声明
- 可以用 test_ 前缀数据安全隔离测试

**推荐测试策略**: 
- ✅ GET list / GET by id — 只读
- ⚠️ POST/PUT/DELETE — **可在下一阶段测试**（最安全的 D 类模块）
- ✅ test_ 前缀数据可安全创建和清理

---

## 三、交叉分析

### 3.1 Controller 校验状态（全部缺失）

| 模块 | @Validated on POST | @Validated on PUT | DTO Validator 注解 |
|------|:--:|:--:|:--:|
| sys-user | ❌ | ❌ | ❌ |
| sys-role | ❌ | ❌ | ❌ |
| sys-menu | ❌ | ❌ | ❌ |
| erp-sync-log | ❌ | ❌ | ❌ |
| pro-work-order | ❌ | ❌ | ❌ |
| qms-inspection | ❌ | ❌ | ❌ |
| wms-inventory | ❌ | ❌ | ❌ |
| wms-stock-doc | ❌ | ❌ | ❌ |
| andon-alert | ❌ | ❌ | ❌ |
| saf-safety-event | ❌ | ❌ | ❌ |

**结论**: 所有 10 个 D 类 Controller 均缺少 @Validated。此问题与已修复的 A/B/C 类接口同型。

### 3.2 Service 层校验覆盖

| 模块 | 唯一性校验 | FK 存在性校验 | 删除引用检查 | 特殊逻辑 |
|------|:--:|:--:|:--:|------|
| sys-user | ✅ username | ❌ | ❌ | BCrypt 密码 + JWT 登录 |
| sys-role | ✅ roleKey | ❌ | ❌ | — |
| sys-menu | ❌ | ❌ | ❌ | — |
| erp-sync-log | ❌ | ❌ | ❌ | — |
| pro-work-order | ✅ workOrderNo | ❌ | ✅ countReferences | — |
| qms-inspection | ✅ inspectionNo | ❌ | ✅ countReferences | — |
| wms-inventory | ✅ 复合3字段 | ❌ | ✅ countReferences(预留) | 复合唯一键 |
| wms-stock-doc | ❌ | ❌ | ❌ | — |
| andon-alert | ❌ | ❌ | ❌ | — |
| saf-safety-event | ❌ | ❌ | ❌ | — |

### 3.3 引用关系热度图

```
pro_work_order (4 children) ─── 🔴 最热 ──┐
  ├── pro_work_process                    │
  ├── qms_inspection ── qms_defect        │  ← 核心业务链
  ├── qms_defect                          │
  └── andon_alert                         │
                                          │
sys_role (1 child) ─── 🟡 中等 ──────────┤
  └── sys_user                            │
                                          │
sys_user, sys_menu, erp_sync_log,         │  ← 叶子表（安全）
wms_inventory, wms_stock_doc,             │
saf_safety_event, andon_alert ─── 🟢 冷 ─┘
```

### 3.4 已知 Bug

| # | 模块 | 描述 |
|---|------|------|
| BUG-D1 | sys-role | 种子数据 INSERT 使用 `role_code` 列名，但 DDL 定义为 `role_key` |
| BUG-D2 | qms-inspection | `status` 默认值为 `'1'`，与其他所有表（默认 `'0'`）不一致 |
| BUG-D3 | wms-inventory | `details_json`/`request_data`/`response_data` 等 JSON 列在 DTO 中声明为 `String` |
| BUG-D4 | sys-menu | 无 parent_id 校验、无 perms 唯一性约束、无删除子菜单保护 |

---

## 四、禁止操作总清单

| # | 禁止操作 | 影响模块 | 后果 |
|---|----------|----------|------|
| 1 | 删除真实用户（admin id=1） | sys-user | 系统无管理员，无法登录 |
| 2 | 修改管理员密码 | sys-user | 无法登录 |
| 3 | 修改/删除已分配角色 | sys-role | 用户角色丢失或 DB FK 报错 |
| 4 | 修改/删除现有菜单 | sys-menu | 导航/权限体系崩溃 |
| 5 | 修改真实库存数量 | wms-inventory | ERP/财务数据不一致 |
| 6 | 修改真实工单 | pro-work-order | 生产执行受影响，4 个子表级联 |
| 7 | 伪造 ERP 同步日志 | erp-sync-log | 触发外部系统同步 |
| 8 | 修改真实质检单 | qms-inspection | 品质追溯断裂 |
| 9 | 修改/删除库存单据 | wms-stock-doc | 出入库流水断裂 |
| 10 | 触发安灯告警通知 | andon-alert | 可能触发 MQ 消息/通知 |

---

## 五、推荐测试策略矩阵

| 模块 | GET 只读 | 参数校验分析 | 鉴权分析 | test_ CRUD | 备注 |
|------|:--:|:--:|:--:|:--:|------|
| sys-user | ✅ | ✅ | ✅ | 🚫 | D3 — 核心安全 |
| sys-role | ✅ | ✅ | ✅ | 🚫 | D3 — 核心安全 |
| sys-menu | ✅ | ✅ | ✅ | 🚫 | D3 — 核心安全 |
| erp-sync-log | ✅ | ✅ | ✅ | 🚫 | D3 — 外部系统 |
| wms-inventory | ✅ | ✅ | ✅ | 🚫 | D3 — 真实库存 |
| wms-stock-doc | ✅ | ✅ | ✅ | 🚫 | D3 — 真实单据 |
| pro-work-order | ✅ | ✅ | ✅ | ⚠️ | D2 — 需专项方案 |
| qms-inspection | ✅ | ✅ | ✅ | ⚠️ | D2 — 需专项方案 |
| andon-alert | ✅ | ✅ | ✅ | ⚠️ | D2-light — FK 全 NULLABLE，需确认 MQ |
| saf-safety-event | ✅ | ✅ | ✅ | ⚠️ | D1 — 最安全 D 类，需单独授权 |

> ✅ = 可执行 | ⚠️ = 条件允许 | 🚫 = 禁止

---

## 六、Phase 3D 下一步执行顺序

按风险从低到高，严格分步执行：

### Step 1：D 类只读 + 无 Token 鉴权基线

**范围**: 全部 10 个 D 类模块  
**操作**: 
- GET list / GET by id 只读请求（使用已登录 token）
- 无 Token 请求确认 HTTP 401
- 确认所有 D 类接口均在 `/admin/**` 路径下（JWT 拦截器覆盖）
- 输出：鉴权基线报告

**不执行**: POST / PUT / DELETE  
**风险**: 🟢 零风险（只读）

---

### Step 2：saf-safety-event 专项低风险 CRUD

**范围**: `/admin/saf-safety-event`  
**条件**: 获得明确授权后执行  
**操作**:
- 使用 `test_apifox_p3d_` 前缀创建安全事件
- 完整 CRUD 通路：POST → GET 验证 → PUT 修改 → GET 验证 → DELETE
- 逆序清理，验证无数据残留

**为什么它是唯一候选**:
- 叶子表（无子表 FK 引用）
- 零 FK 约束（不依赖任何其他表）
- 零 UNIQUE 约束（不会与真实数据冲突）
- 使用 test_ 前缀可完全隔离

**不执行**: 修改/删除真实安全事件  
**风险**: 🟢 低（需先授权）

---

### Step 3：andon-alert MQ/通知风险确认

**范围**: `/admin/andon-alert`  
**操作**:
1. 阅读 `AndonMessageListener.java` — 确认 POST 是否触发 MQ 消息
2. 阅读 RabbitMQ 配置 — 确认 andon-alert 相关的 exchange/queue
3. 如果无 MQ/通知触发 → 降级为 D1，可在 Step 2 之后执行 test_ CRUD
4. 如果有 MQ/通知触发 → 维持 D2-light，只做 GET + 鉴权基线

**不执行**: 在确认完成前不执行 POST/PUT/DELETE  
**风险**: 🟡 中（取决于 MQ 依赖）

---

### Step 4：pro-work-order / qms-inspection 专项方案

**范围**: `/admin/pro-work-order` + `/admin/qms-inspection`  
**前提**: Step 1-3 全部完成  
**操作**:
- 编写专项测试方案文档（独立于本报告）
- 方案需包含：
  - 完整前置数据创建脚本（base_item → base_work_unit → base_route → pro_work_order）
  - 子表引用清理顺序（qms_defect → qms_inspection → andon_alert → pro_work_process → pro_work_order）
  - 异常用例设计（FK 不存在、唯一键冲突、删除被引用记录）
  - 回滚/清理验证脚本

**不执行**: 在方案审批通过前不执行任何写测试  
**风险**: 🟡 中高（复杂 FK 链 + 4 表引用）

---

### Step 5：D3 只做文档和安全校验，不做写操作

**范围**: sys-user, sys-role, sys-menu, erp-sync-log, wms-inventory, wms-stock-doc（共 6 个）  
**操作**:
- ✅ 补充 DTO Validator 缺失报告（与 A/B/C 类同型问题）
- ✅ 补充 Controller @Validated 缺失报告
- ✅ 补充 Service FK 校验缺失报告
- ✅ 补充 OpenAPI schema 问题报告（JSON 列类型、required 字段等）
- ✅ JWT 鉴权确认（GET 只读可做）

**绝对禁止**:
- ❌ 任何 POST/PUT/DELETE 操作
- ❌ test_ 前缀数据写入
- ❌ curl / Apifox 写操作测试
- ❌ 自动化测试脚本中的写操作

**风险**: 🔴 即使 test_ 前缀也会写入真实业务表，不可接受

---

## 七、文件清单

### 分析覆盖的文件

**Controller（10 个）**:
- `bike-assembly-server/.../controller/admin/SysUserController.java`
- `bike-assembly-server/.../controller/admin/SysRoleController.java`
- `bike-assembly-server/.../controller/admin/SysMenuController.java`
- `bike-assembly-server/.../controller/admin/ErpSyncLogController.java`
- `bike-assembly-server/.../controller/admin/ProWorkOrderController.java`
- `bike-assembly-server/.../controller/admin/QmsInspectionController.java`
- `bike-assembly-server/.../controller/admin/WmsInventoryController.java`
- `bike-assembly-server/.../controller/admin/WmsStockDocController.java`
- `bike-assembly-server/.../controller/admin/AndonAlertController.java`
- `bike-assembly-server/.../controller/admin/SafSafetyEventController.java`

**Service Impl（10 个）**:
- 上述 10 个模块对应的 `*ServiceImpl.java`

**DTO（10 个）**:
- `bike-assembly-pojo/.../dto/SysUserDTO.java`
- `bike-assembly-pojo/.../dto/SysRoleDTO.java`
- `bike-assembly-pojo/.../dto/SysMenuDTO.java`
- `bike-assembly-pojo/.../dto/ErpSyncLogDTO.java`
- `bike-assembly-pojo/.../dto/ProWorkOrderDTO.java`
- `bike-assembly-pojo/.../dto/QmsInspectionDTO.java`
- `bike-assembly-pojo/.../dto/WmsInventoryDTO.java`
- `bike-assembly-pojo/.../dto/WmsStockDocDTO.java`
- `bike-assembly-pojo/.../dto/AndonAlertDTO.java`
- `bike-assembly-pojo/.../dto/SafSafetyEventDTO.java`

**Entity（10 个）**:
- `bike-assembly-pojo/.../entity/SysUser.java`
- `bike-assembly-pojo/.../entity/SysRole.java`
- `bike-assembly-pojo/.../entity/SysMenu.java`
- `bike-assembly-pojo/.../entity/ErpSyncLog.java`
- `bike-assembly-pojo/.../entity/ProWorkOrder.java`
- `bike-assembly-pojo/.../entity/QmsInspection.java`
- `bike-assembly-pojo/.../entity/WmsInventory.java`
- `bike-assembly-pojo/.../entity/WmsStockDoc.java`
- `bike-assembly-pojo/.../entity/AndonAlert.java`
- `bike-assembly-pojo/.../entity/SafSafetyEvent.java`

**SQL Schema**: `sql/init.sql`

---

## 八、相关文档

- [Phase 3 C 类 pro-work-process 分析报告](phase3-c-pro-work-process-analysis.md) — C 类已修复
- [Phase 3 写接口通路测试报告](phase3-write-api-smoke-report.md) — A/B 类已完成
- [OpenAPI 规范](openapi.yaml) — 所有接口定义

---

**分析完成。未执行任何 POST/PUT/DELETE 操作，未修改任何代码。**
