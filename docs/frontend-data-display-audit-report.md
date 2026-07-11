# 前端数据显示排查审计报告

生成时间：2026-07-11
更新时间：2026-07-11（修复完成）

## 一、排查概览

对 25 个模块进行了 DB → API → 前端 API → 前端页面字段映射的全面排查。

### 后端接口统一模式
- 所有 Controller 返回 `Result<List<XxxVO>>`（全量列表，无分页）
- 前端 response interceptor 剥离 Result 包装：`res.code === 1` 时返回 `res.data`
- 前端统一使用 `Array.isArray(res) ? res : (res?.records || [])` 兼容读取

### 数据库状态
- 所有业务表均有 demo_ 前缀假数据
- **sys_menu 表为空** — 菜单数据缺失

---

## 二、逐模块检查表

### 基础数据模块

| # | 模块 | DB有数据 | API返回 | 字段匹配 | 状态 |
|---|------|---------|---------|---------|------|
| 1 | base-item | ✅ 15条 | ✅ | ❌ specModel→itemSpec, unit→itemUnit | 需修复 |
| 2 | base-work-unit | ✅ 5条 | ✅ | ✅ 全部匹配 | 正常 |
| 3 | base-process | ✅ 8条 | ✅ | ✅ 全部匹配 | 正常 |
| 4 | base-equipment | ✅ 10条 | ✅ | ❌ 5个字段缺失 | 需修复 |
| 5 | base-bom | ✅ 3条 | ✅ | ✅ 全部匹配 | 正常 |
| 6 | base-route | ✅ 3条 | ✅ | ✅ 全部匹配 | 正常 |

### 系统管理模块

| # | 模块 | DB有数据 | API返回 | 字段匹配 | 状态 |
|---|------|---------|---------|---------|------|
| 7 | sys-user | ✅ 2条 | ✅ | ✅ 全部匹配 | 正常 |
| 8 | sys-role | ✅ 2条 | ✅ | ✅ 全部匹配 | 正常 |
| 9 | sys-menu | ❌ 0条 | ✅ 空数组 | ✅ 匹配 | 缺数据 |
| 10 | sys-config | ✅ 7条 | ✅ | ✅ 全部匹配 | 正常 |
| 11 | sys-oper-log | ✅ 5条 | ✅ | ✅ 全部匹配 | 正常 |

### 生产模块

| # | 模块 | DB有数据 | API返回 | 字段匹配 | 状态 |
|---|------|---------|---------|---------|------|
| 12 | pro-work-order | ✅ 5条 | ✅ | ❌ 6个字段不一致 | 需修复 |
| 13 | pro-work-process | ✅ 10条 | ✅ | ✅ 全部匹配 | 正常 |

### 质量模块

| # | 模块 | DB有数据 | API返回 | 字段匹配 | 状态 |
|---|------|---------|---------|---------|------|
| 14 | qms-inspection | ✅ 5条 | ✅ | ❌ 5个字段不一致 | 需修复 |
| 15 | qms-inspection-item | ✅ 8条 | ✅ | ✅ 全部匹配 | 正常 |

### 仓储模块

| # | 模块 | DB有数据 | API返回 | 字段匹配 | 状态 |
|---|------|---------|---------|---------|------|
| 16 | wms-location | ✅ 6条 | ✅ | ✅ 全部匹配 | 正常 |
| 17 | wms-inventory | ✅ 10条 | ✅ | ❌ 9个字段不一致 | 需修复 |
| 18 | wms-stock-doc | ✅ 5条 | ✅ | ✅ 全部匹配 | 正常 |

### 设备模块

| # | 模块 | DB有数据 | API返回 | 字段匹配 | 状态 |
|---|------|---------|---------|---------|------|
| 19 | eqm-maintenance | ✅ 3条 | ✅ | ❌ createTime缺失 | 需修复 |
| 20 | eqm-repair-order | ✅ 3条 | ✅ | ❌ createTime缺失 | 需修复 |

### 安灯/安全模块

| # | 模块 | DB有数据 | API返回 | 字段匹配 | 状态 |
|---|------|---------|---------|---------|------|
| 21 | andon-alert | ✅ 5条 | ✅ | ✅ 全部匹配 | 正常 |
| 22 | saf-training | ✅ 5条 | ✅ | ✅ 全部匹配 | 正常 |
| 23 | saf-safety-event | ✅ 3条 | ✅ | ✅ 全部匹配 | 正常 |

---

## 三、字段不匹配详情

### 3.1 base-item（严重）

| 前端 prop | 后端 VO 字段 | 问题 |
|-----------|-------------|------|
| itemSpec | specModel | 字段名不一致 → 列空白 |
| itemUnit | unit | 字段名不一致 → 列空白 |

### 3.2 base-equipment（严重）

| 前端 prop | 后端 VO 字段 | 问题 |
|-----------|-------------|------|
| equipmentModel | model | 字段名不一致 → 列空白 |
| equipmentType | (无) | 后端VO缺失，数据库无此字段 |
| department | (无) | 后端VO缺失，数据库存储 unitId |
| location | (无) | 后端VO缺失，数据库存储 unitId |
| purchaseDate | (无) | 后端VO缺失，数据库无此字段 |

### 3.3 pro-work-order（严重）

| 前端 prop | 后端 VO 字段 | 问题 |
|-----------|-------------|------|
| orderId | workOrderId | 字段名不一致 → ID列空白 |
| productCode | (无) | 后端只有 itemId(FK) |
| productName | (无) | 后端只有 itemId(FK) |
| quantity | planQty | 字段名不一致 |
| actualStartTime | (无) | 后端VO缺失 |
| actualEndTime | (无) | 后端VO缺失 |

### 3.4 qms-inspection（严重）

| 前端 prop | 后端 VO 字段 | 问题 |
|-----------|-------------|------|
| orderNo | (无) | 后端只有 workOrderId(FK) |
| itemCode | (无) | 后端VO缺失 |
| itemName | (无) | 后端VO缺失 |
| inspectionType | (无) | 后端VO缺失 |
| inspectionResult | result | 字段名不一致 |
| remark | (无) | 前端types有，VO无 |

### 3.5 wms-inventory（严重）

| 前端 prop | 后端 VO 字段 | 问题 |
|-----------|-------------|------|
| itemCode | (无) | 后端只有 itemId(FK) |
| itemName | (无) | 后端只有 itemId(FK) |
| warehouseCode | (无) | 后端只有 locationId(FK) |
| warehouseName | (无) | 后端只有 locationId(FK) |
| quantity | qty | 字段名不一致 |
| lockedQuantity | lockedQty | 字段名不一致 |
| availableQuantity | (无) | 前端计算字段 |
| unit | (无) | 后端VO缺失 |
| status | (无) | 后端VO缺失 |

### 3.6 eqm-maintenance / eqm-repair-order（中等）

| 前端 prop | 后端 VO 字段 | 问题 |
|-----------|-------------|------|
| createTime | (无) | 后端VO未包含 createTime |

---

## 四、基础设施问题

### 4.1 sys-menu 数据为空

`GET /admin/sys-menu/list` 返回 `{"code":1,"msg":"success","data":[]}`

菜单表为空导致前端侧边栏无法动态渲染。需要补充菜单数据（或前端使用静态路由）。

### 4.2 后端无分页

所有 Controller 的 `/list` 接口返回全量数据，无分页参数。前端也全部使用客户端筛选。

---

## 五、已修复问题列表

### 第一批：base-item + base-equipment ✅

**base-item 修复**（2字段不匹配）：

| 修复位置 | 修复前 | 修复后 |
|---------|--------|--------|
| `types/api.ts` BaseItem | `itemSpec: string; itemUnit: string` | `specModel: string; unit: string` |
| `views/base/item.vue` table | `prop="itemSpec"` `prop="itemUnit"` | `prop="specModel"` `prop="unit"` |
| `views/base/item.vue` form | `form.itemSpec` `form.itemUnit` | `form.specModel` `form.unit` |
| `views/base/item.vue` handleEdit | `row.itemSpec` `row.itemUnit` | `row.specModel` `row.unit` |

**base-equipment 修复**（5字段不匹配）：

| 修复位置 | 修复前 | 修复后 |
|---------|--------|--------|
| `types/api.ts` BaseEquipment | `equipmentModel, equipmentType, department, location, purchaseDate` | `model, unitId` |
| `views/base/equipment.vue` table | 5个不匹配列 | `model`, `unitId`, `createTime` |
| `views/base/equipment.vue` form | 7个表单字段 | `model`, `unitId` (对齐DTO) |

### 第二批：pro-work-order ✅

**pro-work-order 修复**（6字段不匹配）：
- `orderId` → `workOrderId`，`quantity` → `planQty`
- 移除 `productCode`, `productName`, `actualStartTime`, `actualEndTime`（后端VO无对应字段）
- 新增 `workOrderNo`, `itemId`, `unit`, `workUnitId`, `routeId`（对齐DTO）
- 重写 `views/production/workOrder.vue` 表单及逻辑

### 第三批：qms-inspection + wms-inventory ✅

**qms-inspection 修复**（5字段不匹配）：
- `inspectionResult` → `result`，移除 `orderNo`, `itemCode`, `itemName`, `inspectionType`
- 新增 `workOrderId`, `processId`, `detailsJson`
- result 枚举值对齐：`P`=合格, `F`=不合格

**wms-inventory 修复**（9字段不匹配）：
- `quantity` → `qty`, `lockedQuantity` → `lockedQty`
- 移除 `itemCode`, `itemName`, `warehouseCode`, `warehouseName`, `availableQuantity`, `unit`, `status`
- 新增 `itemId`, `locationId`, `batchNo`

### 第四批：eqm-maintenance + eqm-repair-order ✅

**修复**：两个模块的VO均无 `createTime` 字段，移除前端表格的 `createTime` 列（避免空白列）。
同时更新 `EqmMaintenance` 和 `EqmRepairOrder` TypeScript 类型。

### 第五批：sys-menu ✅

**状态**：无需修复。侧边栏菜单为硬编码（`layout/index.vue`），不依赖 `sys_menu` 表数据。
"菜单管理"页面显示空表格为预期行为（数据库无菜单记录）。

---

## 六、未修复问题

| # | 问题 | 说明 | 建议 |
|---|------|------|------|
| 1 | 后端无分页 | 所有 `/list` 返回全量数据 | 后续迭代添加 MyBatis PageHelper |
| 2 | 外键只显示ID | 如 workOrderId、itemId、equipmentId、locationId 等 | 后续可在VO中添加关联名称字段（如 itemName, equipmentName） |
| 3 | 部分VO缺少 createTime | eqm-maintenance, eqm-repair-order, saf-training, saf-safety-event 等 | 按需在VO中添加 createTime 字段 |
| 4 | 部分前端枚举值硬编码 | 如 status=0/1 映射中文，需与数据库实际值一致 | 后续统一枚举常量管理 |

---

## 七、修改文件清单

### 前端类型
- `bike-assembly-mes-web/src/types/api.ts`
  - BaseItem: `itemSpec→specModel`, `itemUnit→unit`
  - BaseEquipment: `equipmentModel→model`, 新增 `unitId`, 移除未支持字段
  - ProWorkOrder: `orderId→workOrderId`, `quantity→planQty`, 新增 `workOrderNo/unit/workUnitId/routeId`
  - QmsInspection: `inspectionResult→result`, 新增 `workOrderId/processId/detailsJson`
  - WmsInventory: `quantity→qty`, `lockedQuantity→lockedQty`, 新增 `itemId/locationId/batchNo`
  - EqmMaintenance: 移除 `createTime`
  - EqmRepairOrder: 移除 `createTime`

### 前端视图
- `views/base/item.vue` — table props + form fields + handleEdit
- `views/base/equipment.vue` — table props + form fields + handleEdit
- `views/production/workOrder.vue` — 完全重写对齐DTO
- `views/quality/inspection.vue` — 完全重写对齐DTO
- `views/warehouse/inventory.vue` — 完全重写对齐DTO
- `views/production/maintenance.vue` — 移除 createTime 列
- `views/production/repairOrder.vue` — 移除 createTime 列

### 后端
- 无修改

---

## 八、前端 build/type-check 结果

- `npx vue-tsc --noEmit`: ✅ 通过（无错误）

---

## 九、正常模块（无需修改）

以下模块前后端字段完全匹配，无需修复：

| 模块 | 状态 |
|------|------|
| base-work-unit | ✅ |
| base-process | ✅ |
| base-bom | ✅ |
| base-route | ✅ |
| sys-user | ✅ |
| sys-role | ✅ |
| sys-menu | ✅ (表空但sidebar硬编码) |
| sys-config | ✅ |
| sys-oper-log | ✅ |
| pro-work-process | ✅ |
| qms-inspection-item | ✅ |
| qms-defect | ✅ |
| wms-location | ✅ |
| wms-stock-doc | ✅ |
| andon-alert | ✅ |
| saf-training | ✅ |
| saf-safety-event | ✅ |

---

## 十、下一步建议

1. **前端**：可启动 dev server 逐页面验证数据展示
2. **后端**：后续对高频查询接口添加分页（MyBatis PageHelper）
3. **数据**：部分VO缺少 `createTime`，需评估是否在VO层补充
4. **体验**：外键列（如 itemId, equipmentId）显示名称比显示 ID 更好，可在 Service 层做 JOIN 查询或 VO 添加冗余名称字段
