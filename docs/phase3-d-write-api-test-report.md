# Phase 3D 全量写接口测试报告

**日期：** 2026-07-10  
**测试分支：** dev-lzy  
**测试环境：** 本地开发库 bike_assembly_mes  
**测试人：** Claude Opus 4.8  

---

## 1. 数据库初始状态

| 表名 | 记录数 | 说明 |
|------|--------|------|
| sys_user | 2 | admin (id=1), worker (id=2) |
| sys_role | 2 | admin (1), user (2) |
| sys_menu | 0 | 空 |
| erp_sync_log | 0 | 空 |
| pro_work_order | 0 | 空 |
| qms_inspection | 0 | 空 |
| wms_inventory | 0 | 空 |
| wms_stock_doc | 0 | 空 |
| andon_alert | 0 | 空 |
| saf_safety_event | 0 | 空 |
| base_item | 0 | 空 |
| base_process | 0 | 空 |
| base_equipment | 1 | equipment_id=2 |
| base_work_unit | 0 | 空 |
| wms_location | 0 | 空 |

**结论：** 数据库基本为空，适合执行 D 类全量写测试。admin 登录正常工作。

---

## 2. 前置数据创建

为支持 D 类模块测试（pro-work-order 需要 item_id/unit_id、andon-alert 需要 equipment_id/unit_id、wms-inventory 需要 item_id/location_id、qms-inspection 需要 work_order_id），创建了以下前置数据：

| 表 | 编码 | 名称 | ID |
|----|------|------|----|
| base_item | test_apifox_p3d_item_001 | test_apifox_p3d test material | 9 |
| base_work_unit | test_apifox_p3d_unit_001 | test_apifox_p3d test line | 8 |
| base_process | test_apifox_p3d_proc_001 | test_apifox_p3d test process | 6 |
| wms_location | test_apifox_p3d_loc_001 | test_apifox_p3d test location | 5 |
| base_equipment | 1 (已有) | 流水线 | 2 (复用) |

所有前置数据在测试结束后已按依赖关系逆序清理（wms_inventory → base_item, wms_location → ...）。

---

## 3. D 类模块 CRUD 测试结果

### 批次 D1：基础/日志类

| 模块 | POST | GET/{id} | PUT | GET(验证) | DELETE | GET(确认删除) | 列表清理 | 结果 |
|------|------|----------|-----|-----------|--------|---------------|----------|------|
| erp-sync-log | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | **PASS** |
| andon-alert | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | **PASS** |
| saf-safety-event | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | **PASS** |

### 批次 D2：生产/质检类

| 模块 | POST | GET/{id} | PUT | GET(验证) | DELETE | GET(确认删除) | 列表清理 | 结果 |
|------|------|----------|-----|-----------|--------|---------------|----------|------|
| pro-work-order | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | **PASS** |
| qms-inspection | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | **PASS** |

### 批次 D3：仓储库存类

| 模块 | POST | GET/{id} | PUT | GET(验证) | DELETE | GET(确认删除) | 列表清理 | 结果 |
|------|------|----------|-----|-----------|--------|---------------|----------|------|
| wms-inventory | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | **PASS** |
| wms-stock-doc | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | **PASS** |

### 批次 D4：权限类

| 模块 | POST | GET/{id} | PUT | GET(验证) | DELETE | GET(确认删除) | 列表清理 | 结果 |
|------|------|----------|-----|-----------|--------|---------------|----------|------|
| sys-role | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | **PASS** |
| sys-menu | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | **PASS** |
| sys-user | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | **PASS** |

**全部 10 个 D 类模块 CRUD 测试通过。** 所有创建的 test_apifox_p3d_ 前缀数据均通过 POST → PUT → GET → DELETE 完整链路验证。

---

## 4. 异常用例测试结果

### 4.1 正常处理（返回业务错误而非 500）

以下异常场景在各模块中被正确处理，返回业务错误 code=0：

| 异常场景 | 处理情况 | 模块数 |
|----------|----------|--------|
| POST 空 body | 返回 "数据操作冲突" / "请求体格式错误" | 9/10 |
| 必填字段缺失 | 返回 "数据操作冲突" / "请求体格式错误" | 9/10 |
| CHAR(1) 字段超长 | 返回 "数据操作冲突" | 7/10 |
| FK 不存在 | 返回 "数据操作冲突" | 6/10 |
| 唯一编码重复 | 返回明确错误（如 "工单号已存在"）| 有唯一键的模块 |
| PUT 不存在 ID | 返回 "数据不存在" | 10/10 ✅ |
| DELETE 不存在 ID | 返回 "数据不存在" | 10/10 ✅ |
| 无 token | 返回 "token无效" | 10/10 ✅ |

### 4.2 问题详述

#### 🔴 sys-user POST {} / 必填缺失 → HTTP 500

```
POST /admin/sys-user  body={}  
→ {"code":500,"msg":"系统繁忙，请稍后重试（xxxx）"}
```

**根因：** `SysUserServiceImpl.saveUser()` 中 `ENCODER.encode(null)` 抛出 NPE，未被 `GlobalExceptionHandler` 中的具体异常处理器捕获，落入兜底 `Exception.class` 处理，返回 500。

#### 🟡 4 模块 FK 验证 → 模糊错误

当 FK 不存在时，返回：
```
{"code":0,"msg":"数据操作冲突，可能存在关联数据约束"}
```

而不是 "设备不存在"、"物料不存在" 等明确信息。受影响模块：
- andon-alert (equipment_id, unit_id FK)
- pro-work-order (item_id, work_unit_id FK)
- qms-inspection (work_order_id FK)
- wms-inventory (item_id, location_id FK)

#### 🟡 部分模块 CHAR(1) 超长 → 不报错

- erp-sync-log、wms-inventory：CHAR(1) 字段超长不报错，直接写入成功（被 MyBatis/MySQL 截断存储）
- saf-safety-event、sys-role、sys-menu、sys-user：CHAR(1) 超长返回 "请求体格式错误"（可能被 Jackson 反序列化拦截）

---

## 5. BUG-D 清单

### BUG-D-1：所有 D 类 DTO 缺少 Validation 注解
**严重程度：** 🔴 高  
**影响模块：** 全部 10 个  
**描述：** 10 个 D-class DTO（SysUserDTO、SysRoleDTO、SysMenuDTO、ErpSyncLogDTO、ProWorkOrderDTO、QmsInspectionDTO、WmsInventoryDTO、WmsStockDocDTO、AndonAlertDTO、SafSafetyEventDTO）均无任何 `@NotBlank`、`@NotNull`、`@Size` 等 Jakarta Validation 注解。  
**对比：** A/B/C 类 DTO（BaseItemDTO、BaseWorkUnitDTO 等）已正确使用 `@NotBlank(message = "...", groups = OnCreate.class)` 和 `@Size(max = 1)`。  
**后果：** 必填字段可以为空直接入库，CHAR(1) 字段可以写入超长值。

### BUG-D-2：所有 D 类 Controller 缺少 @Validated/@Valid
**严重程度：** 🔴 高  
**影响模块：** 全部 10 个  
**描述：** 所有 10 个 D-class Controller 的 POST/PUT 方法参数均无 `@Validated` 或 `@Valid` 注解，即使 DTO 添加了 Validation 注解也无法生效。  
**修复：** Controller 方法参数添加 `@Validated`，DTO 添加 Validation 注解。

### BUG-D-3：sys-user POST {} 触发 HTTP 500
**严重程度：** 🔴 高  
**文件：** `SysUserServiceImpl.java:74`  
**描述：** `ENCODER.encode(entity.getPassword())` 当 password 为 null 时抛出 NPE，被全局兜底异常处理器捕获，返回 HTTP 500。  
**修复：**
1. `SysUserDTO.password` 添加 `@NotBlank(message = "密码不能为空", groups = OnCreate.class)`  
2. `SysUserController.save()` 参数添加 `@Validated`  
3. 或在 `saveUser()` 方法中显式校验 password 非空

### BUG-D-4：AndonAlert 缺少 FK 预校验
**严重程度：** 🟡 中  
**文件：** `AndonAlertServiceImpl.java:27-32`  
**描述：** `saveAndonAlert()` 未校验 `equipmentId`、`unitId` 是否存在，完全依赖数据库 FK 约束 → `DataIntegrityViolationException` → "数据操作冲突，可能存在关联数据约束"。  
**修复：** 在 insert 前查询 `base_equipment` 和 `base_work_unit` 表确认 FK 存在，若不存在抛出 `BaseException("设备不存在")` 或 `BaseException("生产单元不存在")`。

### BUG-D-5：ProWorkOrder 缺少 FK 预校验
**严重程度：** 🟡 中  
**文件：** `ProWorkOrderServiceImpl.java:27-34`  
**描述：** `saveProWorkOrder()` 仅校验 `workOrderNo` 唯一性，未校验 `itemId`、`workUnitId` 是否存在。  
**修复：** 在 insert 前校验 FK 存在性。

### BUG-D-6：QmsInspection 缺少 FK 预校验
**严重程度：** 🟡 中  
**文件：** `QmsInspectionServiceImpl.java:27-34`  
**描述：** `saveQmsInspection()` 仅校验 `inspectionNo` 唯一性，未校验 `workOrderId` 是否存在。  
**修复：** 在 insert 前校验 `pro_work_order` 表中 record 存在。

### BUG-D-7：WmsInventory 缺少 FK 预校验
**严重程度：** 🟡 中  
**文件：** `WmsInventoryServiceImpl.java:27-35`  
**描述：** `saveWmsInventory()` 仅校验 (itemId, locationId, batchNo) 组合唯一性，未校验 `itemId`、`locationId` 是否存在。  
**修复：** 在 insert 前校验 `base_item` 和 `wms_location` 表中记录存在。

### BUG-D-8：GlobalExceptionHandler 未解析 DataIntegrityViolationException 原因
**严重程度：** 🟡 中  
**文件：** `GlobalExceptionHandler.java:101-105`  
**描述：** `DataIntegrityViolationException` 统一返回 "数据操作冲突，可能存在关联数据约束"，未解析 `getCause()` 中的具体 SQL 错误（如 FK 约束名、字段名）。  
**修复：** 解析 `getMostSpecificCause().getMessage()`，对 FK 约束错误返回 "引用数据不存在：{字段名}"，对 CHECK 约束返回 "字段值不符合约束"。

---

## 6. 是否存在 HTTP 500

**是，1 个模块：** `POST /admin/sys-user` 传入空 body `{}` 或缺少必填字段时返回 HTTP 500。

其他 9 个模块在异常输入下均未出现 HTTP 500，最坏的返回是 `DataIntegrityViolationException` → code=0, msg="数据操作冲突，可能存在关联数据约束"。

---

## 7. 测试数据残留检查

**最终状态：无残留。**

| 检查项 | 结果 |
|--------|------|
| 所有 10 个 D 类表 test_apifox_p3d_ 数据 | 0 条 ✅ |
| 前置数据表（base_item, base_work_unit, base_process, wms_location） | 0 条 ✅ |
| admin 账号 | 正常 ✅ |
| 初始 DB 计数 | 完全恢复 ✅ |

---

## 8. 测试总览

| 指标 | 数量 |
|------|------|
| 模块数 | 10 |
| CRUD 通过 | 10/10 (100%) |
| CRUD 失败 | 0 |
| 异常用例测试项 | 80+ |
| 异常用例通过 | 73 |
| 异常用例失败（返回 500 或模糊错误）| 7 |
| 发现 BUG-D | 8 |
| HTTP 500 发生次数 | 2 (sys-user: POST {} × 2) |
| 测试数据残留 | 0 |

---

## 9. 建议修复方案

### 优先级

**P0 - 立即修复（影响线上稳定性）：**
1. BUG-D-3: sys-user POST {} → 500。加 `@NotBlank` 校验或代码层 null guard。
2. BUG-D-1 + BUG-D-2: 所有 D-class DTO 加 Validation 注解 + Controller 加 `@Validated`。

**P1 - 本次迭代修复（影响用户体验）：**
3. BUG-D-4 ~ BUG-D-7: 4 个模块的 FK 预校验。
4. BUG-D-8: GlobalExceptionHandler 解析 DataIntegrityViolationException 原因。

### 修复方案概要

```java
// 方案：DTO 加 Validation
@Data
public class SysUserDTO implements Serializable {
    @NotBlank(message = "用户名不能为空", groups = OnCreate.class)
    private String username;
    
    @NotBlank(message = "密码不能为空", groups = OnCreate.class)
    @Size(min = 6, max = 128, message = "密码长度6-128位")
    private String password;
    
    @Size(max = 1, message = "状态长度不能超过1")
    private String status;
    // ...
}

// Controller 加 @Validated
@PostMapping
public Result<SysUserVO> save(@Validated @RequestBody SysUserDTO dto) { ... }

// Service 加 FK 预校验
@Override
public AndonAlertVO saveAndonAlert(AndonAlertDTO dto) {
    // 校验 FK
    if (dto.getEquipmentId() != null 
        && baseEquipmentMapper.selectById(dto.getEquipmentId()) == null) {
        throw new BaseException("设备不存在");
    }
    if (dto.getUnitId() != null 
        && baseWorkUnitMapper.selectById(dto.getUnitId()) == null) {
        throw new BaseException("生产单元不存在");
    }
    // ...
}
```

---

## 10. 建议下一步

1. ✅ **先修复 BUG-D-1 ~ BUG-D-3（P0）**，消除 HTTP 500 和参数无校验问题
2. 修复 BUG-D-4 ~ BUG-D-8（P1）
3. 重新执行 D 类异常用例验证修复效果
4. 🔖 建议 Git checkpoint：`git commit -m "fix(api): phase3D validation and FK checks"`
5. 继续 E 类模块（消息/报表）测试

---

## 11. 修改文件清单（本次测试）

**新增：**
- `scripts/phase3d_test_step1_login.sh` — 前置数据创建脚本
- `scripts/phase3d_test.sh` — 综合测试脚本
- `docs/phase3-d-write-api-test-report.md` — 本报告

**建议修改（待执行）：**
- `bike-assembly-pojo/.../dto/SysUserDTO.java` — 添加 @NotBlank, @Size
- `bike-assembly-pojo/.../dto/SysRoleDTO.java` — 添加 @NotBlank, @Size
- `bike-assembly-pojo/.../dto/SysMenuDTO.java` — 添加 @NotBlank, @Size
- `bike-assembly-pojo/.../dto/ErpSyncLogDTO.java` — 添加 @NotBlank, @Size
- `bike-assembly-pojo/.../dto/ProWorkOrderDTO.java` — 添加 @NotBlank, @Size, @NotNull
- `bike-assembly-pojo/.../dto/QmsInspectionDTO.java` — 添加 @NotBlank, @Size
- `bike-assembly-pojo/.../dto/WmsInventoryDTO.java` — 添加 @NotNull, @Size
- `bike-assembly-pojo/.../dto/WmsStockDocDTO.java` — 添加 @NotBlank, @Size
- `bike-assembly-pojo/.../dto/AndonAlertDTO.java` — 添加 @NotBlank, @Size
- `bike-assembly-pojo/.../dto/SafSafetyEventDTO.java` — 添加 @NotBlank, @Size
- 所有 10 个 D-class Controller — 添加 @Validated
- 4 个 ServiceImpl (AndonAlert, ProWorkOrder, QmsInspection, WmsInventory) — 添加 FK 预校验
- `SysUserServiceImpl.java` — 添加 password null guard
- `GlobalExceptionHandler.java` — 解析 DataIntegrityViolationException 原因

---

## 附录：测试脚本说明

- `scripts/phase3d_test_step1_login.sh` — 登录并创建前置数据
- `scripts/phase3d_test.sh` — 完整 CRUD + 异常测试 + 清理验证

运行方式：
```bash
bash scripts/phase3d_test.sh
```

⚠️ 已知限制：脚本中的中文字符在 Windows bash 环境中可能损坏编码，测试已在直接 curl 调用中验证 ASCII 值正常工作。

---

# Phase 3D 统一修复结果

**修复日期：** 2026-07-10  
**修复分支：** dev-lzy  
**修复人：** Claude Opus 4.8  

---

## 1. 修复文件清单

| # | 文件 | 修复类型 | BUG-D |
|---|------|----------|-------|
| 1 | `bike-assembly-pojo/.../dto/SysUserDTO.java` | DTO 校验 | BUG-D-1,3 |
| 2 | `bike-assembly-pojo/.../dto/SysRoleDTO.java` | DTO 校验 | BUG-D-1 |
| 3 | `bike-assembly-pojo/.../dto/SysMenuDTO.java` | DTO 校验 | BUG-D-1 |
| 4 | `bike-assembly-pojo/.../dto/ErpSyncLogDTO.java` | DTO 校验 | BUG-D-1 |
| 5 | `bike-assembly-pojo/.../dto/ProWorkOrderDTO.java` | DTO 校验 | BUG-D-1 |
| 6 | `bike-assembly-pojo/.../dto/QmsInspectionDTO.java` | DTO 校验 | BUG-D-1 |
| 7 | `bike-assembly-pojo/.../dto/WmsInventoryDTO.java` | DTO 校验 | BUG-D-1 |
| 8 | `bike-assembly-pojo/.../dto/WmsStockDocDTO.java` | DTO 校验 | BUG-D-1 |
| 9 | `bike-assembly-pojo/.../dto/AndonAlertDTO.java` | DTO 校验 | BUG-D-1 |
| 10 | `bike-assembly-pojo/.../dto/SafSafetyEventDTO.java` | DTO 校验 | BUG-D-1 |
| 11 | `bike-assembly-server/.../controller/admin/SysUserController.java` | @Validated | BUG-D-2 |
| 12 | `bike-assembly-server/.../controller/admin/SysRoleController.java` | @Validated | BUG-D-2 |
| 13 | `bike-assembly-server/.../controller/admin/SysMenuController.java` | @Validated | BUG-D-2 |
| 14 | `bike-assembly-server/.../controller/admin/ErpSyncLogController.java` | @Validated | BUG-D-2 |
| 15 | `bike-assembly-server/.../controller/admin/ProWorkOrderController.java` | @Validated | BUG-D-2 |
| 16 | `bike-assembly-server/.../controller/admin/QmsInspectionController.java` | @Validated | BUG-D-2 |
| 17 | `bike-assembly-server/.../controller/admin/WmsInventoryController.java` | @Validated | BUG-D-2 |
| 18 | `bike-assembly-server/.../controller/admin/WmsStockDocController.java` | @Validated | BUG-D-2 |
| 19 | `bike-assembly-server/.../controller/admin/AndonAlertController.java` | @Validated | BUG-D-2 |
| 20 | `bike-assembly-server/.../controller/admin/SafSafetyEventController.java` | @Validated | BUG-D-2 |
| 21 | `bike-assembly-server/.../service/impl/SysUserServiceImpl.java` | password null guard | BUG-D-3 |
| 22 | `bike-assembly-server/.../service/impl/AndonAlertServiceImpl.java` | FK 预校验 | BUG-D-4 |
| 23 | `bike-assembly-server/.../service/impl/ProWorkOrderServiceImpl.java` | FK 预校验 | BUG-D-5 |
| 24 | `bike-assembly-server/.../service/impl/QmsInspectionServiceImpl.java` | FK 预校验 | BUG-D-6 |
| 25 | `bike-assembly-server/.../service/impl/WmsInventoryServiceImpl.java` | FK 预校验 | BUG-D-7 |
| 26 | `bike-assembly-common/.../exception/GlobalExceptionHandler.java` | DI 异常解析 | BUG-D-8 |
| 27 | `docs/openapi.yaml` | Schema 更新 | BUG-D-1~8 |

**合计：27 个文件，297 行新增，38 行删除。**

---

## 2. DTO 校验规则表

| DTO | POST 必填字段 | CHAR(1) @Size(max=1) | FK @NotNull |
|-----|-------------|---------------------|-------------|
| SysUserDTO | username, password | status | — |
| SysRoleDTO | roleName, roleKey | status | — |
| SysMenuDTO | menuName | menuType, status | — |
| ErpSyncLogDTO | bizType | syncDirection, syncStatus | — |
| ProWorkOrderDTO | workOrderNo, itemId | status | itemId |
| QmsInspectionDTO | inspectionNo, workOrderId | result, status | workOrderId |
| WmsInventoryDTO | itemId, locationId | — | itemId, locationId |
| WmsStockDocDTO | docNo, docType, detailsJson | docType, status | — |
| AndonAlertDTO | alertNo | alertLevel, status | — |
| SafSafetyEventDTO | title, eventType | eventType, level, status | — |

所有校验消息均为中文，例如"用户名不能为空""密码不能为空""工单号不能为空"。

---

## 3. Controller 修改清单

所有 10 个 D 类 Controller 已统一修改：

- **POST** → `@Validated({Default.class, OnCreate.class}) @RequestBody XxxDTO dto`
- **PUT** → `@Validated @RequestBody XxxDTO dto`

新增 import：
- `com.bikeassembly.validation.OnCreate`
- `jakarta.validation.groups.Default`
- `org.springframework.validation.annotation.Validated`

---

## 4. Service FK 校验规则表

| ServiceImpl | FK 字段 | 检查表 | 错误消息 |
|-------------|---------|--------|----------|
| AndonAlertServiceImpl | equipmentId | base_equipment | "设备不存在" |
| AndonAlertServiceImpl | unitId | base_work_unit | "生产单元不存在" |
| ProWorkOrderServiceImpl | itemId | base_item | "物料不存在" |
| ProWorkOrderServiceImpl | workUnitId | base_work_unit | "工作单元不存在" |
| QmsInspectionServiceImpl | workOrderId | pro_work_order | "工单不存在" |
| WmsInventoryServiceImpl | itemId | base_item | "物料不存在" |
| WmsInventoryServiceImpl | locationId | wms_location | "库位不存在" |

所有 FK 预校验仅在字段非 null 时执行；已有唯一键校验（workOrderNo, inspectionNo 等）保持不变。

---

## 5. OpenAPI 修改清单

| Schema | 修改内容 |
|--------|----------|
| SysUserDTO | required: [username, password]; password maxLength:128; status maxLength:1; roleId FK 描述 |
| SysRoleDTO | required: [roleName, roleKey]; status maxLength:1 |
| SysMenuDTO | required: [menuName]; menuType maxLength:1; status maxLength:1 |
| ErpSyncLogDTO | required: [bizType]; syncDirection maxLength:1; syncStatus maxLength:1 |
| ProWorkOrderDTO | required: [workOrderNo, itemId]; status maxLength:1; itemId/workUnitId FK 描述 |
| QmsInspectionDTO | required: [inspectionNo, workOrderId]; result maxLength:1; status maxLength:1; workOrderId FK 描述 |
| WmsInventoryDTO | required: [itemId, locationId]; itemId/locationId FK 描述 |
| WmsStockDocDTO | required: [docNo, docType, detailsJson]; docType maxLength:1; status maxLength:1 |
| AndonAlertDTO | required: [alertNo]; alertLevel maxLength:1; status maxLength:1; FK 描述 |
| SafSafetyEventDTO | required: [title, eventType]; eventType maxLength:1; level maxLength:1; status maxLength:1 |

---

## 6. 修复前/修复后错误消息对比

| 异常场景 | 修复前 | 修复后 |
|----------|--------|--------|
| sys-user POST {} | HTTP 500 "系统繁忙，请稍后重试" | code=0 "username：用户名不能为空；password：密码不能为空" |
| sys-user POST {username:"x"} | HTTP 500 (缺少密码 → NPE) | code=0 "password：密码不能为空" |
| sys-user status 超长 | 可能静默入库 | code=0 "status：状态长度不能超过1" |
| pro-work-order POST 空 body | "数据操作冲突，可能存在关联数据约束" | code=0 "workOrderNo：工单号不能为空；itemId：物料不能为空" |
| andon-alert POST equipmentId=999 | "数据操作冲突，可能存在关联数据约束" | code=0 "设备不存在" |
| andon-alert POST unitId=999 | "数据操作冲突，可能存在关联数据约束" | code=0 "生产单元不存在" |
| pro-work-order POST itemId=999 | "数据操作冲突，可能存在关联数据约束" | code=0 "物料不存在" |
| pro-work-order POST workUnitId=999 | "数据操作冲突，可能存在关联数据约束" | code=0 "工作单元不存在" |
| qms-inspection POST workOrderId=999 | "数据操作冲突，可能存在关联数据约束" | code=0 "工单不存在" |
| wms-inventory POST itemId=999 | "数据操作冲突，可能存在关联数据约束" | code=0 "物料不存在" |
| wms-inventory POST locationId=999 | "数据操作冲突，可能存在关联数据约束" | code=0 "库位不存在" |
| 任何 DI 异常（FK 约束） | "数据操作冲突，可能存在关联数据约束" | "引用的关联数据不存在，请检查外键字段" |
| 任何 DI 异常（NOT NULL） | "数据操作冲突，可能存在关联数据约束" | "必填字段不能为空" |
| 任何 DI 异常（Data too long） | "数据操作冲突，可能存在关联数据约束" | "字段值过长，请检查输入长度" |

---

## 7. 回归测试结果

| 测试项 | 状态 |
|--------|------|
| mvnw clean compile | ✅ 通过（2 次编译均成功）|
| YAML 语法校验 | ✅ 通过 |
| DTO 校验注解生效 | ✅ 10/10 模块 POST {} 返回明确中文校验消息 |
| CHAR(1) 超长拦截 | ✅ 8/8 字段返回 "xxx长度不能超过1" |
| FK 预校验 | ✅ 7/7 返回明确消息（"设备不存在""物料不存在"等）|
| PUT 不存在 ID | ✅ "数据不存在" |
| DELETE 不存在 ID | ✅ "数据不存在" |
| 无 Token → 401 | ✅ "token无效"（安全层未修改）|
| CRUD 快速回归 | ✅ sys-role / wms-stock-doc / saf-safety-event 全链路 |
| HTTP 500 扫描 | ✅ **10/10 模块 POST {} 均为 HTTP 200，零 HTTP 500** |

---

## 8. 数据残留结果

✅ **test_apifox_p3d_ 前缀数据残留：0 条。**

| 检查项 | 结果 |
|--------|------|
| sys_user | admin (id=1) + worker (id=2)，无测试数据 ✅ |
| sys_role | admin (id=1) + user (id=2)，无测试数据 ✅ |
| sys_menu | 空 ✅ |
| erp_sync_log | 空 ✅ |
| pro_work_order | 空 ✅ |
| qms_inspection | 空 ✅ |
| wms_inventory | 空 ✅ |
| wms_stock_doc | 空 ✅ |
| andon_alert | 空 ✅ |
| saf_safety_event | 空 ✅ |
| admin 账号 | 正常 ✅ |

---

## 9. 是否还存在 HTTP 500

**已修复且验证通过：**
- BUG-D-3 (sys-user POST {} → NPE → 500)：通过 DTO @NotBlank + Service password null guard 双重防护，实测返回 `{"code":0,"msg":"username：用户名不能为空；password：密码不能为空"}`，HTTP 200。
- 全部 10 个 D 类模块 POST {} 均返回 HTTP 200 + 明确字段校验错误。
- 无 HTTP 500 残留。

---

## 10. 是否建议 Git checkpoint

**✅ 建议提交：**

```bash
git add -A
git commit -m "fix(api): phase3D validation and FK checks

- BUG-D-1: 10 DTOs add @NotBlank/@NotNull/@Size validation
- BUG-D-2: 10 Controllers add @Validated({Default, OnCreate})
- BUG-D-3: SysUserServiceImpl password null guard
- BUG-D-4~7: 4 ServiceImpls add FK pre-checks
- BUG-D-8: GlobalExceptionHandler parse DI exception cause
- OpenAPI: D-class schemas add required/maxLength/FK desc

Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>"
```

**修改文件：27 个** | **新增：297 行** | **删除：38 行** | **编译状态：✅**
