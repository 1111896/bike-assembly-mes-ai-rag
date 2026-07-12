# V3 仓储管理模块整改计划书

> **版本**：V3  
> **日期**：2026-07-12  
> **分支**：dev-lzy  
> **范围**：WmsLocation（库位管理）、WmsInventory（库存台账）、WmsStockDoc（出入库单）  
> **原则**：不修改数据库结构、不凭空创造字段和接口、以仓库实际代码为准

---

## 目录

1. [现状总览](#1-现状总览)
2. [后端接口清单](#2-后端接口清单)
3. [Entity / DTO / VO 字段对照](#3-entity--dto--vo-字段对照)
4. [前端已有实现](#4-前端已有实现)
5. [路由与菜单配置](#5-路由与菜单配置)
6. [问题清单](#6-问题清单)
7. [整改任务分解](#7-整改任务分解)
8. [页面字段与后端字段对应表](#8-页面字段与后端字段对应表)
9. [API 对应表](#9-api-对应表)
10. [路由和菜单调整方案](#10-路由和菜单调整方案)
11. [需要新建的文件](#11-需要新建的文件)
12. [需要修改的文件](#12-需要修改的文件)
13. [推荐开发顺序](#13-推荐开发顺序)
14. [验收标准](#14-验收标准)

---

## 1. 现状总览

### 1.1 技术栈

| 层 | 技术 |
|----|------|
| 后端框架 | Spring Boot 3.3.5 |
| ORM | MyBatis-Plus 3.5.x |
| 数据库 | MySQL 8.x |
| 消息队列 | RabbitMQ（可选启用） |
| 前端框架 | Vue 3 + TypeScript + Vite |
| UI 库 | Element Plus |
| HTTP 客户端 | Axios（已封装 request 拦截器） |

### 1.2 项目分层（苍穹外卖风格）

```
Controller → Service → ServiceImpl → Mapper → MySQL
    ↓           ↓           ↓           ↓
  DTO/VO     接口定义    业务逻辑    MyBatis XML
```

### 1.3 仓储模块文件清单

```
后端（bike-assembly-*）:
├── bike-assembly-pojo/
│   ├── entity/WmsLocation.java          ✅
│   ├── entity/WmsInventory.java         ✅
│   ├── entity/WmsStockDoc.java          ✅
│   ├── dto/WmsLocationDTO.java          ✅
│   ├── dto/WmsInventoryDTO.java         ✅
│   ├── dto/WmsStockDocDTO.java          ✅
│   ├── vo/WmsLocationVO.java            ✅
│   ├── vo/WmsInventoryVO.java           ⚠️ 缺少JOIN字段
│   └── vo/WmsStockDocVO.java            ✅
├── bike-assembly-server/
│   ├── controller/admin/WmsLocationController.java   ✅
│   ├── controller/admin/WmsInventoryController.java  ✅
│   ├── controller/admin/WmsStockDocController.java   ✅
│   ├── service/WmsLocationService.java               ✅
│   ├── service/WmsInventoryService.java              ✅
│   ├── service/WmsStockDocService.java               ✅
│   ├── service/impl/WmsLocationServiceImpl.java      ✅
│   ├── service/impl/WmsInventoryServiceImpl.java     ✅
│   ├── service/impl/WmsStockDocServiceImpl.java      ✅
│   ├── mapper/WmsLocationMapper.java                 ✅
│   ├── mapper/WmsInventoryMapper.java                ✅
│   ├── mapper/WmsStockDocMapper.java                 ✅
│   └── resources/mapper/
│       ├── WmsLocationMapper.xml                     ✅
│       ├── WmsInventoryMapper.xml                    ✅
│       └── WmsStockDocMapper.xml                     ✅

前端（bike-assembly-mes-web/src/）:
├── api/wmsLocation.ts            ✅
├── api/wmsInventory.ts           ⚠️ 返回类型有bug
├── api/wmsStockDoc.ts            ✅
├── types/api.ts                  ✅ (WmsLocation, WmsInventory, WmsStockDoc)
├── router/index.ts               ✅ (三条仓库路由已配置)
├── layout/index.vue              ✅ ("仓储库存"子菜单组已配置)
├── views/warehouse/location.vue  ⚠️ 搜索为前端本地筛选，缺少parentId
├── views/warehouse/inventory.vue ⚠️ 表格显示裸ID，表单用数字输入
└── views/warehouse/stockDoc.vue  ⚠️ 搜索为前端本地筛选
```

---

## 2. 后端接口清单

### 2.1 WmsLocationController — `/admin/wms-location`

| 方法 | 路径 | 参数 | 返回 |
|------|------|------|------|
| GET | `/admin/wms-location/list` | `page`(Long, 默认1), `size`(Long, 默认15) | `Result<PageResult<WmsLocationVO>>` |
| GET | `/admin/wms-location/{id}` | `id`(Path) | `Result<WmsLocationVO>` |
| POST | `/admin/wms-location` | `@RequestBody WmsLocationDTO` | `Result<WmsLocationVO>` |
| PUT | `/admin/wms-location/{id}` | `id`(Path), `@RequestBody WmsLocationDTO` | `Result<WmsLocationVO>` |
| DELETE | `/admin/wms-location/{id}` | `id`(Path) | `Result<Void>` |

**当前缺陷**：`list` 接口无搜索/筛选参数，前端只能做本地假筛选。

### 2.2 WmsInventoryController — `/admin/wms-inventory`

| 方法 | 路径 | 参数 | 返回 |
|------|------|------|------|
| GET | `/admin/wms-inventory/list` | `itemCode`(可选), `itemName`(可选), `warehouseName`(可选), `page`, `size` | `Result<PageResult<WmsInventoryVO>>` |
| GET | `/admin/wms-inventory/{id}` | `id`(Path) | `Result<WmsInventoryVO>` |
| POST | `/admin/wms-inventory` | `@RequestBody WmsInventoryDTO` | `Result<WmsInventoryVO>` |
| PUT | `/admin/wms-inventory/{id}` | `id`(Path), `@RequestBody WmsInventoryDTO` | `Result<WmsInventoryVO>` |
| DELETE | `/admin/wms-inventory/{id}` | `id`(Path) | `Result<Void>` |

**当前缺陷**：VO 缺少关联字段（itemCode/itemName/locationCode/locationName），前端只能显示裸 ID。

### 2.3 WmsStockDocController — `/admin/wms-stock-doc`

| 方法 | 路径 | 参数 | 返回 |
|------|------|------|------|
| GET | `/admin/wms-stock-doc/list` | `page`(Long, 默认1), `size`(Long, 默认15) | `Result<PageResult<WmsStockDocVO>>` |
| GET | `/admin/wms-stock-doc/{id}` | `id`(Path) | `Result<WmsStockDocVO>` |
| POST | `/admin/wms-stock-doc` | `@RequestBody WmsStockDocDTO` | `Result<WmsStockDocVO>` |
| PUT | `/admin/wms-stock-doc/{id}` | `id`(Path), `@RequestBody WmsStockDocDTO` | `Result<WmsStockDocVO>` |
| DELETE | `/admin/wms-stock-doc/{id}` | `id`(Path) | `Result<Void>` |

**当前缺陷**：`list` 接口无搜索/筛选参数，前端只能做本地假筛选。

---

## 3. Entity / DTO / VO 字段对照

### 3.1 WmsLocation（库位）

| 数据库列 | Entity | DTO | VO | 类型 | 约束 |
|----------|--------|-----|-----|------|------|
| location_id | locationId | locationId | locationId | Long | PK, AUTO_INCREMENT |
| parent_id | parentId | parentId | parentId | Long | NOT NULL, DEFAULT 0 |
| location_code | locationCode | locationCode | locationCode | String | UNIQUE, NOT NULL |
| location_name | locationName | locationName | locationName | String | NOT NULL |
| location_type | locationType | locationType | locationType | String | CHAR(1), NOT NULL |
| status | status | status | status | String | CHAR(1), DEFAULT '0' |
| create_time | createTime | createTime | createTime | LocalDateTime | DEFAULT CURRENT_TIMESTAMP |

**编码约定**：

- `locationType`：`W`=仓库, `A`=库区, `L`=库位
- `status`：`0`=启用, `1`=禁用

### 3.2 WmsInventory（库存台账）

| 数据库列 | Entity | DTO | VO | 类型 | 约束 |
|----------|--------|-----|-----|------|------|
| inventory_id | inventoryId | inventoryId | inventoryId | Long | PK, AUTO_INCREMENT |
| item_id | itemId | itemId | itemId | Long | FK → base_item.item_id |
| location_id | locationId | locationId | locationId | Long | FK → wms_location.location_id |
| qty | qty | qty | qty | BigDecimal | DECIMAL(18,4), DEFAULT 0 |
| locked_qty | lockedQty | lockedQty | lockedQty | BigDecimal | DECIMAL(18,4), DEFAULT 0 |
| batch_no | batchNo | batchNo | batchNo | String | NULLABLE |
| update_time | updateTime | updateTime | updateTime | LocalDateTime | ON UPDATE CURRENT_TIMESTAMP |

> ⚠️ **VO 严重缺陷**：WmsInventoryVO 仅返回 `itemId` 和 `locationId` 两个裸 ID，缺少 `itemCode`、`itemName`、`locationCode`、`locationName`、`unit` 等关联字段。对比 `InventoryReportVO` 拥有完整的 JOIN 字段。

### 3.3 WmsStockDoc（出入库单）

| 数据库列 | Entity | DTO | VO | 类型 | 约束 |
|----------|--------|-----|-----|------|------|
| doc_id | docId | docId | docId | Long | PK, AUTO_INCREMENT |
| doc_no | docNo | docNo | docNo | String | UNIQUE, NOT NULL |
| doc_type | docType | docType | docType | String | CHAR(1), NOT NULL |
| related_order_no | relatedOrderNo | relatedOrderNo | relatedOrderNo | String | NULLABLE |
| status | status | status | status | String | CHAR(1), DEFAULT '0' |
| details_json | detailsJson | detailsJson | detailsJson | String | JSON, NOT NULL |
| create_time | createTime | createTime | createTime | LocalDateTime | DEFAULT CURRENT_TIMESTAMP |

**编码约定**：

- `docType`：`I`=入库, `O`=出库, `T`=移库
- `status`：`0`=草稿, `1`=已提交, `2`=已审核, `3`=已作废

---

## 4. 前端已有实现

### 4.1 API 文件

| 文件 | 状态 | 问题 |
|------|------|------|
| `src/api/wmsLocation.ts` | ✅ 正常 | 无 |
| `src/api/wmsInventory.ts` | ⚠️ 有bug | `getWmsInventoryList` 返回类型为 `{ data: PageResult }`，与拦截器解包结果不一致 |
| `src/api/wmsStockDoc.ts` | ✅ 正常 | 无 |

**Bug 详情**（`src/api/wmsInventory.ts` 第7行）：

```typescript
// ❌ 错误：声明了额外的 data 包装层
export function getWmsInventoryList(params?: Record<string, unknown>) {
  return request.get<{ data: PageResult<WmsInventory> }>(`${BASE}/list`, { params })
}

// ✅ 正确：拦截器已将 Result.data 解包为 PageResult
export function getWmsInventoryList(params?: Record<string, unknown>) {
  return request.get<PageResult<WmsInventory>>(`${BASE}/list`, { params })
}
```

前端 workaround（`inventory.vue` 第141行）：
```typescript
const data = res?.data || res  // 兼容两种解包层级
```

### 4.2 TypeScript 类型

| 类型 | 字段与后端一致性 | 问题 |
|------|----------------|------|
| `WmsLocation` | ✅ 一致 | 无 |
| `WmsInventory` | ✅ 一致 | 缺少JOIN后的关联字段（itemCode等） |
| `WmsStockDoc` | ✅ 一致 | 无 |

### 4.3 视图页面

| 页面 | 功能完成度 | 搜索方式 | 表单问题 |
|------|----------|---------|---------|
| `warehouse/inventory.vue` | 基本CRUD完成 | 服务端搜索 ✅ | 物料/库位用 el-input-number 输入ID ⚠️ |
| `warehouse/location.vue` | 基本CRUD完成 | 前端本地筛选 ⚠️ | 缺少 parentId 字段 ⚠️ |
| `warehouse/stockDoc.vue` | 基本CRUD完成 | 前端本地筛选 ⚠️ | relatedOrderNo 校验与后端不一致 ⚠️ |

### 4.4 请求拦截器行为

```
后端返回 JSON:
{ "code": 1, "msg": "success", "data": { "records": [...], "total": 100, "current": 1, "size": 15, "pages": 7 } }

拦截器处理:
if (res.code === 1) return res.data   // → 直接返回 data 内的 PageResult 对象

前端 API 函数收到的:
{ records: [...], total: 100, current: 1, size: 15, pages: 7 }
```

### 4.5 分页确认

**所有仓储列表接口均为分页返回 `PageResult<T>`**，不是全量 List：

- WmsLocation：`MyBatis-Plus Page` → `PageResult.of(records, total, current, size)`
- WmsInventory：条件有值时走 `selectPageByCondition`（LEFT JOIN + 动态 SQL 分页），无条件时走全表分页
- WmsStockDoc：`MyBatis-Plus Page` 分页

**例外**：报表接口 `/admin/report/inventory` 返回 `Result<List<InventoryReportVO>>`（全量 List），不走分页。

---

## 5. 路由与菜单配置

### 5.1 路由（`src/router/index.ts`）

三条仓库路由均为静态配置，挂载在 Layout 下：

```typescript
{ path: 'warehouse/inventory',  name: 'WmsInventory', component: () => import('@/views/warehouse/inventory.vue'),  meta: { title: '库存管理', icon: 'Goods' } },
{ path: 'warehouse/location',   name: 'WmsLocation',  component: () => import('@/views/warehouse/location.vue'),   meta: { title: '库位管理', icon: 'Location' } },
{ path: 'warehouse/stock-doc',  name: 'WmsStockDoc',  component: () => import('@/views/warehouse/stockDoc.vue'),  meta: { title: '库存单据', icon: 'Tickets' } },
```

### 5.2 菜单（`src/layout/index.vue`）

```html
<el-sub-menu index="warehouse">
  <template #title>
    <el-icon><Goods /></el-icon>
    <span>仓储库存</span>
  </template>
  <el-menu-item index="/warehouse/inventory">库存管理</el-menu-item>
  <el-menu-item index="/warehouse/location">库位管理</el-menu-item>
  <el-menu-item index="/warehouse/stock-doc">库存单据</el-menu-item>
</el-sub-menu>
```

**配置方式**：前端硬编码，不走后端 `sys_menu` 表动态渲染。路由守卫仅检查 `localStorage.token` 存在性，无 RBAC 权限控制。

---

## 6. 问题清单

### 🔴 P0 — 阻塞性问题

#### P0-1：WmsInventoryVO 缺少关联字段

- **位置**：`bike-assembly-pojo/.../vo/WmsInventoryVO.java`
- **现象**：库存表格只能显示 `itemId=5, locationId=3` 这样的裸数字，对用户毫无意义
- **根因**：VO 只有 `itemId` 和 `locationId`，没有通过 JOIN 查询引入 `base_item.item_code`、`base_item.item_name`、`wms_location.location_code`、`wms_location.location_name`
- **对比**：`InventoryReportVO` 已有完整 JOIN 字段（itemCode, itemName, locationCode, locationName, quantity, lockedQuantity, unit）
- **影响页面**：库存管理（`warehouse/inventory.vue`）

#### P0-2：WmsLocation 和 WmsStockDoc 列表接口缺少服务端搜索参数

- **位置**：`WmsLocationController.list()`、`WmsStockDocController.list()`
- **现象**：前端搜索只能在当前页数据中做本地筛选，翻页后筛选失效
- **根因**：Controller 方法只接受 `page` 和 `size` 两个参数
- **前端标注**：`<!-- 前端本地筛选（仅作用于当前页；服务端筛选后续 V2.4 再做）-->`
- **影响页面**：库位管理、库存单据

### 🟡 P1 — 一般问题

#### P1-1：WmsInventory API 返回类型双重解包

- **位置**：`src/api/wmsInventory.ts` 第7行
- **现象**：返回类型声明为 `{ data: PageResult }`，但拦截器已将 `Result.data` 解包
- **workaround**：`inventory.vue` 中用 `const data = res?.data || res`
- **修复**：改为 `PageResult<WmsInventory>`

#### P1-2：WmsLocation 表单缺少 parentId 字段

- **位置**：`src/views/warehouse/location.vue`
- **现象**：Entity/DTO 都有 `parentId`（用于构建仓库→库区→库位树形结构），但表单完全缺失
- **影响**：无法创建层级化的库位结构

#### P1-3：WmsInventory 表单用数字输入框输入物料/库位ID

- **位置**：`src/views/warehouse/inventory.vue` 第61-65行
- **现象**：物料和库位使用 `el-input-number`，用户需手动输入裸 ID
- **影响**：用户体验极差，容易输入错误或无效 ID

#### P1-4：WmsStockDoc.relatedOrderNo 前后端校验不一致

- **前端**：`rules` 中 `relatedOrderNo: [{ required: true }]`（必填）
- **后端 DTO**：`relatedOrderNo` 无 `@NotBlank` 注解（可选）
- **数据库**：`related_order_no VARCHAR(64) NULL`
- **修复方向**：前端应改为可选，或后端 DTO 增加 `@NotBlank`

#### P1-5：WmsStockDoc.detailsJson 使用裸 textarea

- **位置**：`src/views/warehouse/stockDoc.vue`
- **现象**：用户需手写 JSON 字符串 `[{"itemCode":"M001","qty":10}]`
- **影响**：极易因格式错误导致数据异常

### 🔵 P2 — 优化建议

#### P2-1：缺少物料和库位的下拉选择接口

- **需求**：物料下拉需要 `GET /admin/base-item/all`（返回 `[{itemId, itemCode, itemName}]`）
- **需求**：库位下拉需要 `GET /admin/wms-location/all`（返回 `[{locationId, locationCode, locationName}]`）
- **当前替代方案**：使用分页 list 接口传 `size=9999`

#### P2-2：WmsLocation 删除只检查 wms_inventory 引用

- `countReferences` SQL 只统计 `wms_inventory` 表中引用
- `wms_stock_doc.details_json` 是 JSON 字符串，无法做外键约束检查

#### P2-3：库存报表字段命名与 CRUD VO 不一致

| CRUD VO | 报表 VO | 数据库列 |
|---------|---------|----------|
| `qty` | `quantity` | `qty` |
| `lockedQty` | `lockedQuantity` | `locked_qty` |

#### P2-4：缺少批量删除 / 批量操作功能

#### P2-5：WmsStockDoc 无操作日志（仅 create_time，无 update_time / operator）

---

## 7. 整改任务分解

### 任务 T1：修复 WmsInventoryVO 关联字段（P0-1）

**后端改动**：

1. `WmsInventoryVO.java` — 增加字段：
   ```java
   private String itemCode;       // 物料编码
   private String itemName;       // 物料名称
   private String locationCode;   // 库位编码
   private String locationName;   // 库位名称
   private String unit;           // 单位
   ```

2. `WmsInventoryMapper.xml` — 修改 `selectPageByCondition` SQL：
   ```sql
   SELECT wi.*, bi.item_code, bi.item_name, bi.unit, wl.location_code, wl.location_name
   FROM wms_inventory wi
   LEFT JOIN base_item bi ON bi.item_id = wi.item_id
   LEFT JOIN wms_location wl ON wl.location_id = wi.location_id
   ```

3. `WmsInventoryServiceImpl.java` — 修改 `listWmsInventories` 中的 VO 映射：
   - 当前使用 `BeanUtils.copyProperties(entity, vo)` 无法映射 JOIN 字段
   - 需改为手动映射，或使用 MyBatis resultMap

**前端改动**：

1. `src/types/api.ts` — `WmsInventory` 接口增加字段：
   ```typescript
   export interface WmsInventory {
     // ... 原有字段
     itemCode?: string
     itemName?: string
     locationCode?: string
     locationName?: string
     unit?: string
   }
   ```

2. `src/views/warehouse/inventory.vue` — 表格列改为显示名称而非 ID：
   - `itemId` 列 → `itemCode` + `itemName`
   - `locationId` 列 → `locationCode` + `locationName`

### 任务 T2：WmsLocation 增加服务端搜索（P0-2）

**后端改动**：

1. `WmsLocationController.java` — `list` 方法增加参数：
   ```java
   public Result<PageResult<WmsLocationVO>> list(
       @RequestParam(defaultValue = "1") Long page,
       @RequestParam(defaultValue = "15") Long size,
       @RequestParam(required = false) String locationCode,
       @RequestParam(required = false) String locationName) {
   ```

2. `WmsLocationService.java` + `WmsLocationServiceImpl.java` — 方法签名同步修改

3. `WmsLocationMapper.xml` — 增加动态条件分页查询：
   ```xml
   <select id="selectPageByCondition" resultType="com.bikeassembly.entity.WmsLocation">
       SELECT * FROM wms_location
       <where>
           <if test="locationCode != null and locationCode != ''">
               AND location_code LIKE concat('%', #{locationCode}, '%')
           </if>
           <if test="locationName != null and locationName != ''">
               AND location_name LIKE concat('%', #{locationName}, '%')
           </if>
       </where>
       ORDER BY create_time DESC
   </select>
   ```

4. `WmsLocationMapper.java` — 增加分页查询方法：
   ```java
   IPage<WmsLocation> selectPageByCondition(Page<WmsLocation> page,
       @Param("locationCode") String locationCode,
       @Param("locationName") String locationName);
   ```

**前端改动**：

1. `src/views/warehouse/location.vue` — 搜索参数传给后端而非本地筛选
2. 移除 `fetchList` 中的 `filter()` 逻辑

### 任务 T3：WmsStockDoc 增加服务端搜索（P0-2）

**后端改动**：

1. `WmsStockDocController.java` — `list` 方法增加参数：
   ```java
   public Result<PageResult<WmsStockDocVO>> list(
       @RequestParam(defaultValue = "1") Long page,
       @RequestParam(defaultValue = "15") Long size,
       @RequestParam(required = false) String docNo,
       @RequestParam(required = false) String docType,
       @RequestParam(required = false) String status) {
   ```

2. `WmsStockDocService.java` + `WmsStockDocServiceImpl.java` — 同步修改

3. `WmsStockDocMapper.xml` — 增加动态条件分页查询

4. `WmsStockDocMapper.java` — 增加分页查询方法

**前端改动**：

1. `src/views/warehouse/stockDoc.vue` — 搜索参数传给后端
2. 移除 `fetchList` 中的 `filter()` 逻辑

### 任务 T4：修复 WmsInventory API 返回类型（P1-1）

**文件**：`src/api/wmsInventory.ts`

```typescript
// 修改前
export function getWmsInventoryList(params?: Record<string, unknown>) {
  return request.get<{ data: PageResult<WmsInventory> }>(`${BASE}/list`, { params })
}

// 修改后
export function getWmsInventoryList(params?: Record<string, unknown>) {
  return request.get<PageResult<WmsInventory>>(`${BASE}/list`, { params })
}
```

**文件**：`src/views/warehouse/inventory.vue` — `fetchList` 中移除 `const data = res?.data || res` workaround

### 任务 T5：WmsLocation 表单增加 parentId（P1-2）

**文件**：`src/views/warehouse/location.vue`

1. 表单增加父级库位选择器（可使用 `el-tree-select` 或 `el-select` + 库位列表）
2. 表格增加父级库位列（显示 parentId 或父级名称）

### 任务 T6：WmsInventory 表单改用下拉选择（P1-3）

**文件**：`src/views/warehouse/inventory.vue`

1. 物料 `el-input-number` → `el-select` + 远程搜索（调用 baseItem list 接口）
2. 库位 `el-input-number` → `el-select` + 远程搜索（调用 wmsLocation list 接口）

### 任务 T7：修复 relatedOrderNo 校验（P1-4）

**文件**：`src/views/warehouse/stockDoc.vue`

- `getFormRules` 中移除 `relatedOrderNo` 的 `required: true`

### 任务 T8：前端类型同步

**文件**：`src/types/api.ts`

- `WmsInventory` 增加关联字段（与 T1 联动）
- 无需修改 WmsLocation 和 WmsStockDoc（字段已一致）

---

## 8. 页面字段与后端字段对应表

### 8.1 库存管理页面

| 前端显示列 | 后端 VO 字段 | 来源表 | 当前状态 |
|-----------|-------------|--------|---------|
| ID | `inventoryId` | wms_inventory | ✅ |
| 物料编码 | `itemCode`（待增加） | base_item | ❌ 缺失 |
| 物料名称 | `itemName`（待增加） | base_item | ❌ 缺失 |
| 库位编码 | `locationCode`（待增加） | wms_location | ❌ 缺失 |
| 库位名称 | `locationName`（待增加） | wms_location | ❌ 缺失 |
| 库存数量 | `qty` | wms_inventory | ✅ |
| 锁定数量 | `lockedQty` | wms_inventory | ✅ |
| 单位 | `unit`（待增加） | base_item | ❌ 缺失 |
| 批次号 | `batchNo` | wms_inventory | ✅ |
| 更新时间 | `updateTime` | wms_inventory | ✅ |

### 8.2 库位管理页面

| 前端显示列 | 后端 VO 字段 | 来源表 | 当前状态 |
|-----------|-------------|--------|---------|
| ID | `locationId` | wms_location | ✅ |
| 位置编码 | `locationCode` | wms_location | ✅ |
| 位置名称 | `locationName` | wms_location | ✅ |
| 父级库位 | `parentId` | wms_location | ⚠️ 表单缺失 |
| 位置类型 | `locationType` | wms_location | ✅ |
| 状态 | `status` | wms_location | ✅ |
| 创建时间 | `createTime` | wms_location | ✅ |

### 8.3 库存单据页面

| 前端显示列 | 后端 VO 字段 | 来源表 | 当前状态 |
|-----------|-------------|--------|---------|
| ID | `docId` | wms_stock_doc | ✅ |
| 单据编号 | `docNo` | wms_stock_doc | ✅ |
| 单据类型 | `docType` | wms_stock_doc | ✅ |
| 关联订单号 | `relatedOrderNo` | wms_stock_doc | ✅ |
| 状态 | `status` | wms_stock_doc | ✅ |
| 明细JSON | `detailsJson` | wms_stock_doc | ✅ |
| 创建时间 | `createTime` | wms_stock_doc | ✅ |

---

## 9. API 对应表

| 前端 API 函数 | HTTP | 后端路径 | 整改 |
|--------------|------|---------|------|
| `getWmsLocationList` | GET | `/admin/wms-location/list` | T2：增加搜索参数 |
| `getWmsLocationById` | GET | `/admin/wms-location/{id}` | 不变 |
| `createWmsLocation` | POST | `/admin/wms-location` | T5：表单增加 parentId |
| `updateWmsLocation` | PUT | `/admin/wms-location/{id}` | T5：同上 |
| `deleteWmsLocation` | DELETE | `/admin/wms-location/{id}` | 不变 |
| `getWmsInventoryList` | GET | `/admin/wms-inventory/list` | T1：VO增加字段，T4：修复返回类型 |
| `getWmsInventoryById` | GET | `/admin/wms-inventory/{id}` | T1：VO增加字段 |
| `createWmsInventory` | POST | `/admin/wms-inventory` | T6：表单改用下拉 |
| `updateWmsInventory` | PUT | `/admin/wms-inventory/{id}` | T6：同上 |
| `deleteWmsInventory` | DELETE | `/admin/wms-inventory/{id}` | 不变 |
| `getWmsStockDocList` | GET | `/admin/wms-stock-doc/list` | T3：增加搜索参数 |
| `getWmsStockDocById` | GET | `/admin/wms-stock-doc/{id}` | 不变 |
| `createWmsStockDoc` | POST | `/admin/wms-stock-doc` | T7：修复校验 |
| `updateWmsStockDoc` | PUT | `/admin/wms-stock-doc/{id}` | T7：同上 |
| `deleteWmsStockDoc` | DELETE | `/admin/wms-stock-doc/{id}` | 不变 |

---

## 10. 路由和菜单调整方案

**当前路由和菜单均已正确配置，无需新增或删除。**

可选微调：

- 在"仓储库存"菜单组增加"库存报表"菜单项（现有路由 `/report/inventory` 位于"报表中心"组，可考虑在此处增加快捷入口）

不强行调整，保持现有结构。

---

## 11. 需要新建的文件

| 文件 | 说明 |
|------|------|
| 无 | 本次整改不涉及新建文件，所有框架代码已就位 |

---

## 12. 需要修改的文件

### 后端（6个文件）

| 文件 | 任务 | 修改内容 |
|------|------|---------|
| `WmsInventoryVO.java` | T1 | 增加 itemCode, itemName, locationCode, locationName, unit |
| `WmsInventoryMapper.xml` | T1 | selectPageByCondition SQL 增加 JOIN 字段 |
| `WmsInventoryServiceImpl.java` | T1 | VO 映射逻辑调整（BeanUtils → 手动映射或 resultMap） |
| `WmsLocationController.java` | T2 | list 方法增加 locationCode, locationName 参数 |
| `WmsLocationService.java` | T2 | 接口方法签名同步 |
| `WmsLocationServiceImpl.java` | T2 | 实现类增加条件查询逻辑 |
| `WmsLocationMapper.java` | T2 | 增加 selectPageByCondition 方法 |
| `WmsLocationMapper.xml` | T2 | 增加动态条件分页 SQL |
| `WmsStockDocController.java` | T3 | list 方法增加 docNo, docType, status 参数 |
| `WmsStockDocService.java` | T3 | 接口方法签名同步 |
| `WmsStockDocServiceImpl.java` | T3 | 实现类增加条件查询逻辑 |
| `WmsStockDocMapper.java` | T3 | 增加 selectPageByCondition 方法 |
| `WmsStockDocMapper.xml` | T3 | 增加动态条件分页 SQL |

### 前端（5个文件）

| 文件 | 任务 | 修改内容 |
|------|------|---------|
| `src/types/api.ts` | T8 | WmsInventory 增加 itemCode, itemName, locationCode, locationName, unit |
| `src/api/wmsInventory.ts` | T4 | 修复 getWmsInventoryList 返回类型 |
| `src/views/warehouse/inventory.vue` | T1+T4+T6 | 表格显示名称、修复数据解包、表单改用下拉选择 |
| `src/views/warehouse/location.vue` | T2+T5 | 服务端搜索、表单增加 parentId |
| `src/views/warehouse/stockDoc.vue` | T3+T7 | 服务端搜索、修复 relatedOrderNo 校验 |

---

## 13. 推荐开发顺序

```
第1天 ── T1: 修复 WmsInventoryVO 关联字段（P0-1）
         ├── 后端：VO + Mapper XML + ServiceImpl
         └── 前端：types + 表格列调整

第2天 ── T2: WmsLocation 增加服务端搜索（P0-2）
         ├── 后端：Controller + Service + Mapper
         └── 前端：搜索参数改为服务端

第3天 ── T3: WmsStockDoc 增加服务端搜索（P0-2）
         ├── 后端：Controller + Service + Mapper
         └── 前端：搜索参数改为服务端

第4天 ── T4+T6: 修复 API 类型 + 表单改用下拉选择
         ├── T4: wmsInventory.ts 返回类型修复
         └── T6: inventory.vue 表单改造

第5天 ── T5+T7: 库位 parentId + 单据校验修复
         ├── T5: location.vue 增加 parentId 表单字段
         └── T7: stockDoc.vue 修复 relatedOrderNo 校验

第6天 ── 回归测试 + 验收
         ├── mvn compile 验证
         ├── 三个页面功能测试
         └── 前后端联调验证
```

---

## 14. 验收标准

### 14.1 编译验证

- [ ] `mvn compile` 通过，无编译错误
- [ ] 前端 `npm run build` 通过，无类型错误

### 14.2 库存管理页面

- [ ] 列表正确显示物料编码、物料名称、库位编码、库位名称（非裸ID）
- [ ] 服务端搜索（物料编码/名称/仓库名称）功能正常
- [ ] 分页功能正常（翻页后筛选条件保持）
- [ ] 新增/编辑表单使用下拉选择物料和库位
- [ ] 新增/编辑/删除功能正常
- [ ] 新增时物料/库位/批次唯一性校验生效
- [ ] 删除时引用检查生效

### 14.3 库位管理页面

- [ ] 列表服务端搜索（位置编码/名称）功能正常
- [ ] 分页功能正常（翻页后筛选条件保持）
- [ ] 新增/编辑表单包含 parentId 字段
- [ ] 新增/编辑/删除功能正常
- [ ] 删除时库存引用检查生效

### 14.4 库存单据页面

- [ ] 列表服务端搜索（单据编号/类型/状态）功能正常
- [ ] 分页功能正常
- [ ] relatedOrderNo 为可选字段
- [ ] 新增/编辑/删除功能正常
- [ ] 单据类型和状态编码正确显示中文

### 14.5 全局检查

- [ ] 前端不再出现裸 ID 列
- [ ] 前端不再有"本地筛选"字样
- [ ] 接口返回格式与 `Result<T>` 规范一致
- [ ] 错误信息对用户友好
- [ ] 无控制台报错

---

> **文档版本**：V1.0  
> **最后更新**：2026-07-12  
> **审核状态**：待审核
