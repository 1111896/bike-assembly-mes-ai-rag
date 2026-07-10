# OpenAPI 契约核对表

**核对日期**: 2026-07-09  
**核对范围**: System, Base-Data, Production, Quality, Warehouse 共 8 个代表性接口

## 一、证据来源

### 后端 Controller 签名（示例）
- `SysUserController.list()` → `Result<List<SysUserVO>>`
- `BaseItemController.list()` → `Result<List<BaseItemVO>>`

### 前端响应拦截器（bike-assembly-mes-web/src/api/request.ts:33）
```typescript
if (res.code === 1) {
  return res.data   // 直接返回 .data 字段
}
```

### 前端 Dashboard 使用方式（bike-assembly-mes-web/src/views/dashboard/index.vue:80）
```typescript
const users = await getSysUserList()
stats.userCount = Array.isArray(users) ? users.length : (users?.records?.length || users?.total || 0)
```
- 主路径是 `Array.isArray(users)`，即直接判断是否为数组
- 后备路径是 `users?.records?.length || users?.total`，为防御性兼容代码

### 实际 API 响应
```
GET /admin/sys-user/list    → {code:1, msg:"success", data:[...]}    data 为数组
GET /admin/sys-role/list    → {code:1, msg:"success", data:[...]}    data 为数组
GET /admin/base-item/list   → {code:1, msg:"success", data:[...]}    data 为数组
GET /admin/pro-work-order/list → {code:1, msg:"success", data:[...]} data 为数组
GET /admin/qms-inspection/list → {code:1, msg:"success", data:[...]} data 为数组
GET /admin/wms-inventory/list  → {code:1, msg:"success", data:[...]} data 为数组
GET /admin/sys-oper-log/list   → {code:1, msg:"success", data:[...]} data 为数组
GET /admin/wms-stock-doc/list  → {code:1, msg:"success", data:[...]} data 为数组
```

### OpenAPI 路径定义（已验证）
```yaml
# /admin/sys-user/list (line 1902-1905)
data:
  type: array
  items:
    $ref: "#/components/schemas/SysUserVO"

# /admin/base-item/list (line 2523-2524)
data:
  type: array

# /admin/pro-work-order/list (line 3382-3383)
data:
  type: array
```

所有路径定义的 `data` 都是 `type: array`，**没有一处引用 PageResult**。

## 二、契约核对表

| # | 模块 | 接口 | OpenAPI 定义 | 实际响应 | 前端读取 | 判断 | 应修改 |
|---|------|------|-------------|----------|----------|------|--------|
| 1 | System | sys-user/list | data: array ✓ | 平面数组 ✓ | Array.isArray 主路径 ✓ | **平面数组为预期设计** | 测试断言 |
| 2 | System | sys-role/list | data: array | 平面数组 | - | **平面数组为预期设计** | 测试断言 |
| 3 | Base-Data | base-item/list | data: array ✓ | 平面数组 ✓ | Array.isArray 主路径 ✓ | **平面数组为预期设计** | 测试断言 |
| 4 | Base-Data | base-equipment/list | data: array | 平面数组 | - | **平面数组为预期设计** | 测试断言 |
| 5 | Production | pro-work-order/list | data: array ✓ | 平面数组 ✓ | Array.isArray 主路径 ✓ | **平面数组为预期设计** | 测试断言 |
| 6 | Quality | qms-inspection/list | data: array | 平面数组 | - | **平面数组为预期设计** | 测试断言 |
| 7 | Warehouse | wms-inventory/list | data: array | 平面数组 | - | **平面数组为预期设计** | 测试断言 |
| 8 | System | sys-oper-log/list | data: array | 平面数组 | - | **平面数组为预期设计** | 测试断言 |

**总判断: 平面数组（data 直接为 JSON 数组）是后端、前端、OpenAPI 三方的共同预期设计。**

## 三、PageResult 状态

| 位置 | 存在状态 | 使用状态 |
|------|----------|----------|
| `bike-assembly-common/.../PageResult.java` | 存在 | **未被任何 Controller 引用** |
| `docs/openapi.yaml#/components/schemas/PageResult` (line 78-86) | 存在 | **未被任何路径定义引用** |

`PageResult` 是未使用的死代码/死文档，保留无影响，建议后续清理。

## 四、修正方案

1. **测试断言修复**: 所有列表接口移除 `$.data.total exists`、`$.data.records exists` 断言，改为 `$.data` 为数组的验证
2. **OpenAPI 文档**: 无需修改（路径定义已正确）
3. **后端代码**: 无需修改（Controller 返回格式正确）
4. **PageResult**: 可保留或移除，不影响测试
