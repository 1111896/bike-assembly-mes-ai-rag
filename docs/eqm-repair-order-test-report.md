# Eqm-Repair-Order 模块接口测试报告

**模块**: eqm-repair-order  
**测试日期**: 2026-07-10  
**测试环境**: 开发环境 (http://localhost:8080)  
**测试方式**: curl 直连测试  
**前置数据**: base-equipment equipmentId=2 (流水线，已存在，未清理)  
**测试数据**: apifox_p3b_repair_ (repairId=1，已清理)

---

## 一、测试结果总览

| 类别 | 通过/总数 | 通过率 |
|------|-----------|--------|
| 正常 CRUD 流程 | 6/6 | 100% ✅ |
| 异常用例 | 6/6 | 100% ✅ |
| 数据清理 | 2/2 | 100% ✅ |
| **总计** | **14/14** | **100%** ✅ |

---

## 二、正常 CRUD 流程详细结果

| # | 用例 | 方法 | 路径 | 请求体 | 响应 code | 结果 |
|---|------|------|------|--------|-----------|------|
| 1 | POST 创建 | POST | `/admin/eqm-repair-order` | `{equipmentId:2, faultDesc:"apifox_p3b_repair_fault", reportUser:"...reporter", repairUser:"...repairer", status:"1", resultDesc:"...result"}` | 1 | ✅ |
| 2 | PUT 修改 | PUT | `/admin/eqm-repair-order/1` | `{equipmentId:2, faultDesc:"...updated", reportUser:"...v2", repairUser:"...v2", status:"2", resultDesc:"...fixed"}` | 1 | ✅ |
| 3 | GET 详情 | GET | `/admin/eqm-repair-order/1` | - | 1 | ✅ |
| 4 | GET 列表 | GET | `/admin/eqm-repair-order/list` | - | 1 | ✅ |
| 5 | DELETE 删除 | DELETE | `/admin/eqm-repair-order/1` | - | 1 | ✅ |
| 6 | GET 确认删除 | GET | `/admin/eqm-repair-order/1` | - | 0 | ✅ |

**验证点**:
- PUT 修改后 faultDesc、reportUser、repairUser、status、resultDesc 全部正确更新 ✅
- reportTime 由 DB DEFAULT CURRENT_TIMESTAMP 自动填充 ✅
- DELETE 后 GET 返回 `"数据不存在"` ✅
- DELETE 后列表为空 ✅

---

## 三、异常用例详细结果

| # | 用例 | 方法 | 路径 | 请求体 | 响应 msg | 结果 |
|---|------|------|------|--------|----------|------|
| 7 | POST 空 body | POST | `/admin/eqm-repair-order` | `{}` | "数据操作冲突，可能存在关联数据约束" | ✅ |
| 8 | POST FK 不存在 | POST | `/admin/eqm-repair-order` | `{equipmentId:99999, faultDesc:"fk_test", reportUser:"fk_test", status:"1"}` | "数据操作冲突，可能存在关联数据约束" | ✅ |
| 9 | PUT 不存在ID | PUT | `/admin/eqm-repair-order/99999` | 正常 DTO | "数据不存在" | ✅ |
| 10 | DELETE 不存在ID | DELETE | `/admin/eqm-repair-order/99999` | - | "数据不存在" | ✅ |
| 11 | 无 token | GET | `/admin/eqm-repair-order/list` | - | "token无效" | ✅ |
| 12 | status 超长字符串 | POST | `/admin/eqm-repair-order` | status=300个'x' | "数据操作冲突，可能存在关联数据约束" | ✅ |

**异常处理路径分析**:
- 用例 7（空 body）: `equipment_id` NOT NULL + `fault_desc` NOT NULL → `DataIntegrityViolationException` → 通用错误消息
- 用例 8（FK 不存在）: FK constraint `fk_eqm_repair_order_equipment_id` 失败 → `DataIntegrityViolationException` → 通用错误消息
- 用例 9、10: Service 层主动检查 → `BaseException` → `"数据不存在"`
- 用例 11: `JwtTokenAdminInterceptor` 拦截 → `"token无效"`
- 用例 12: status 超长 → DB CHAR(1) 约束 → `DataIntegrityViolationException` → 通用错误消息

---

## 四、DTO 校验缺失分析 ⚠️

### 4.1 当前状态

`EqmRepairOrderDTO` 类 **无任何 Jakarta Validation 注解**：

```java
@Data
public class EqmRepairOrderDTO implements Serializable {
    private Long repairId;          // 无校验
    private Long equipmentId;       // 无 @NotNull
    private String faultDesc;       // 无 @NotBlank (DB NOT NULL)
    private String reportUser;      // 无校验
    private LocalDateTime reportTime;
    private String repairUser;
    private LocalDateTime finishTime;
    private String status;          // 无 @Size
    private String resultDesc;
}
```

`EqmRepairOrderController` 类 **无 @Validated 注解**：

```java
@PostMapping
public Result<EqmRepairOrderVO> save(@RequestBody EqmRepairOrderDTO dto) {  // 缺少 @Validated
    ...
}
```

### 4.2 特殊发现：faultDesc 是 DB NOT NULL 但 DTO 无校验

`fault_desc` 在数据库是 `VARCHAR(255) NOT NULL`（无 DEFAULT），这意味着：
- 它是创建时必须提供的字段
- 空 body `{}` 会在 DB 层因 `fault_desc IS NULL` 失败
- DTO 缺少 `@NotBlank` 导致前端无法提前感知错误

### 4.3 B 类模块 DTO 校验对比

| 缺陷 | BaseEquipmentDTO | BaseBomDTO | BaseRouteDTO | EqmMaintenanceDTO | EqmRepairOrderDTO |
|------|:--:|:--:|:--:|:--:|:--:|
| 有 Jakarta Validation | ✅ | ❌ | ❌ | ❌ | ❌ |
| Controller 有 @Validated | ✅ | ❌ | ❌ | ❌ | ❌ |
| FK 字段有 @NotNull | ✅ | ❌ | ❌ | ❌ | ❌ |
| 业务必填字段有 @NotBlank | ✅ | ❌ | ❌ | ❌ | ❌ |
| CHAR(1) 字段有 @Size | ✅ | ❌ | ❌ | ❌ | ❌ |

### 4.4 建议修复清单

| 优先级 | 字段 | 建议注解 | 原因 |
|--------|------|----------|------|
| 🔴 P0 | `equipmentId` | `@NotNull(message = "设备ID不能为空")` | DB NOT NULL，当前空值到 DB 层才报错 |
| 🔴 P0 | `faultDesc` | `@NotBlank(message = "故障描述不能为空")` | DB NOT NULL，当前空值报通用错误 |
| 🟡 P1 | `status` | `@Size(max = 1, message = "状态长度不能超过1")` | CHAR(1)，缺少长度校验 |
| 🟡 P1 | Controller | 添加 `@Validated` | 使校验生效 |
| 🟢 P2 | Service | `saveEqmRepairOrder()` 加 FK 检查 | 比 DB 层报错更友好 |

---

## 五、接口契约清单

### 前端 API

| 前端调用 | 后端 Controller | 路径一致 |
|-----------|----------------|----------|
| `request.get('/admin/eqm-repair-order/list')` | `@GetMapping("/list")` | ✅ |
| `request.get('/admin/eqm-repair-order/${id}')` | `@GetMapping("/{id}")` | ✅ |
| `request.post('/admin/eqm-repair-order', data)` | `@PostMapping` | ✅ |
| `request.put('/admin/eqm-repair-order/${id}', data)` | `@PutMapping("/{id}")` | ✅ |
| `request.delete('/admin/eqm-repair-order/${id}')` | `@DeleteMapping("/{id}")` | ✅ |

### 已验证接口清单

| 接口 | 方法 | 路径 | 认证 | 状态 |
|------|------|------|------|------|
| 查询维修工单列表 | GET | `/admin/eqm-repair-order/list` | JWT | ✅ |
| 查询维修工单详情 | GET | `/admin/eqm-repair-order/{id}` | JWT | ✅ |
| 新增维修工单 | POST | `/admin/eqm-repair-order` | JWT | ✅ |
| 修改维修工单 | PUT | `/admin/eqm-repair-order/{id}` | JWT | ✅ |
| 删除维修工单 | DELETE | `/admin/eqm-repair-order/{id}` | JWT | ✅ |

---

## 六、数据库表结构

```sql
CREATE TABLE `eqm_repair_order` (
  `repair_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '维修单ID',
  `equipment_id` BIGINT NOT NULL COMMENT '设备ID',
  `fault_desc` VARCHAR(255) NOT NULL COMMENT '故障描述',         -- ⚠️ NOT NULL, 无 DEFAULT
  `report_user` VARCHAR(64) NULL COMMENT '报修人',
  `report_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '报修时间',
  `repair_user` VARCHAR(64) NULL COMMENT '维修人',
  `finish_time` DATETIME NULL COMMENT '完成时间',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `result_desc` VARCHAR(255) NULL COMMENT '维修结果',
  PRIMARY KEY (`repair_id`),
  CONSTRAINT `fk_eqm_repair_order_equipment_id` FOREIGN KEY (`equipment_id`) REFERENCES `base_equipment` (`equipment_id`)
);
```

---

## 七、遗留风险

1. **无参数校验层**: 所有非法输入直接穿透到数据库层，用户看到的错误消息不友好
2. **无 FK 业务校验**: 不存在的 equipmentId 只在 DB 层被拦截，前端无法区分"设备不存在"和"其他约束冲突"
3. **faultDesc 为 NOT NULL 但无 @NotBlank**: 空 body 穿透到 DB 层才报错，用户看到的是通用约束错误消息
4. **status 字段无长度校验**: 300 字符的超长 status 穿透到 DB 层才被拦截
5. **所有未修复 B 类模块缺陷一致**: eqm-repair-order、eqm-maintenance、base-bom、base-route 存在完全相同的 DTO 校验缺失问题

---

## 八、数据清理确认

| 数据 | 清理状态 |
|------|----------|
| eqm-repair-order: repairId=1 (本轮创建) | ✅ 已通过 DELETE 删除 |
| eqm-repair-order list (apifox_p3b_repair_ 残留) | ✅ 残留数=0 |
| base-equipment: equipmentId=2 (流水线) | ✅ 未创建临时设备，原有数据未受影响 |

---

**结论**: eqm-repair-order 模块 CRUD 功能和异常处理均正常工作。DTO 校验缺失为已知缺陷（与其余 4 个未修复 B 类模块同类型）。建议统一修复，但当前不影响核心功能。
