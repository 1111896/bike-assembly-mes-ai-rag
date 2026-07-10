# Eqm-Maintenance 模块接口测试报告

**模块**: eqm-maintenance  
**测试日期**: 2026-07-10  
**测试环境**: 开发环境 (http://localhost:8080)  
**测试方式**: curl 直连测试  
**前置数据**: base-equipment equipmentId=2 (流水线，已存在，未清理)  
**测试数据**: apifox_p3b_mtn_ (maintenanceId=1，已清理)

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
| 1 | POST 创建 | POST | `/admin/eqm-maintenance` | `{equipmentId:2, maintenanceType:"1", responsibleUser:"apifox_p3b_mtn_user", status:"1", remark:"apifox_p3b_mtn_test"}` | 1 | ✅ |
| 2 | PUT 修改 | PUT | `/admin/eqm-maintenance/1` | `{equipmentId:2, maintenanceType:"2", responsibleUser:"apifox_p3b_mtn_user_updated", status:"2", remark:"apifox_p3b_mtn_updated"}` | 1 | ✅ |
| 3 | GET 详情 | GET | `/admin/eqm-maintenance/1` | - | 1 | ✅ |
| 4 | GET 列表 | GET | `/admin/eqm-maintenance/list` | - | 1 | ✅ |
| 5 | DELETE 删除 | DELETE | `/admin/eqm-maintenance/1` | - | 1 | ✅ |
| 6 | GET 确认删除 | GET | `/admin/eqm-maintenance/1` | - | 0 | ✅ |

**验证点**:
- PUT 修改后 maintenanceType 从 "1" → "2"，responsibleUser 更新，status 从 "1" → "2"，remark 更新 ✅
- createTime 和 updateTime 由 MyBatis-Plus 自动管理 ✅
- DELETE 后 GET 返回 `"数据不存在"` ✅
- DELETE 后列表为空 ✅

---

## 三、异常用例详细结果

| # | 用例 | 方法 | 路径 | 请求体 | 响应 msg | 结果 |
|---|------|------|------|--------|----------|------|
| 7 | POST 空 body | POST | `/admin/eqm-maintenance` | `{}` | "数据操作冲突，可能存在关联数据约束" | ✅ |
| 8 | POST FK 不存在 | POST | `/admin/eqm-maintenance` | `{equipmentId:99999, maintenanceType:"1", responsibleUser:"fk_test", status:"1"}` | "数据操作冲突，可能存在关联数据约束" | ✅ |
| 9 | PUT 不存在ID | PUT | `/admin/eqm-maintenance/99999` | 正常 DTO | "数据不存在" | ✅ |
| 10 | DELETE 不存在ID | DELETE | `/admin/eqm-maintenance/99999` | - | "数据不存在" | ✅ |
| 11 | 无 token | GET | `/admin/eqm-maintenance/list` | - | "token无效" | ✅ |
| 12 | status 超长字符串 | POST | `/admin/eqm-maintenance` | status=300个'x' | "数据操作冲突，可能存在关联数据约束" | ✅ |

**异常处理路径分析**:
- 用例 7（空 body）: `equipment_id` NOT NULL + `maintenance_type` NOT NULL → `DataIntegrityViolationException` → 通用错误消息
- 用例 8（FK 不存在）: FK constraint `fk_eqm_maintenance_equipment_id` 失败 → `DataIntegrityViolationException` → 通用错误消息
- 用例 9、10: Service 层主动检查 → `BaseException` → `"数据不存在"`
- 用例 11: `JwtTokenAdminInterceptor` 拦截 → `"token无效"`
- 用例 12: status 超长 → DB CHAR(1) 截断/约束 → `DataIntegrityViolationException` → 通用错误消息

---

## 四、DTO 校验缺失分析 ⚠️

### 4.1 当前状态

`EqmMaintenanceDTO` 类 **无任何 Jakarta Validation 注解**：

```java
@Data
public class EqmMaintenanceDTO implements Serializable {
    private Long maintenanceId;     // 无校验
    private Long equipmentId;       // 无 @NotNull
    private String maintenanceType; // 无 @NotBlank / @Size
    private LocalDateTime planTime;
    private LocalDateTime finishTime;
    private String responsibleUser;
    private String status;          // 无 @Size
    private String remark;
}
```

`EqmMaintenanceController` 类 **无 @Validated 注解**：

```java
@PostMapping
public Result<EqmMaintenanceVO> save(@RequestBody EqmMaintenanceDTO dto) {  // 缺少 @Validated
    ...
}
```

### 4.2 特殊发现：maintenanceType 是 CHAR(1)

数据库 schema 中 `maintenance_type` 为 `CHAR(1) NOT NULL`，但 DTO 中无任何提示或校验。开发人员可能误以为该字段是 VARCHAR，传递了 `"preventive"`（10 字符）导致 DB 层报错。这是当前 B 类模块中 **唯一一个有 CHAR(1) 业务字段**的模块（其余模块 CHAR(1) 字段均为 status）。

### 4.3 对比：已修复模块 vs 未修复模块

| 缺陷 | BaseItemDTO | BaseEquipmentDTO | BaseBomDTO | BaseRouteDTO | EqmMaintenanceDTO |
|------|:--:|:--:|:--:|:--:|:--:|
| 有 Jakarta Validation | ✅ | ✅ | ❌ | ❌ | ❌ |
| Controller 有 @Validated | ✅ | ✅ | ❌ | ❌ | ❌ |
| FK 字段有 @NotNull | ✅ | ✅ | ❌ | ❌ | ❌ |
| CHAR(1) 字段有 @Size | ✅ | ✅ | ❌ | ❌ | ❌ |

### 4.4 建议修复清单

| 优先级 | 字段 | 建议注解 | 原因 |
|--------|------|----------|------|
| 🔴 P0 | `equipmentId` | `@NotNull(message = "设备ID不能为空")` | 当前空值到 DB 层才报错 |
| 🔴 P0 | `maintenanceType` | `@NotBlank(message = "维护类型不能为空")` + `@Size(max = 1, message = "维护类型长度不能超过1")` | CHAR(1) NOT NULL，当前空值和超长值都报通用错误 |
| 🟡 P1 | `status` | `@Size(max = 1, message = "状态长度不能超过1")` | CHAR(1)，缺少长度校验 |
| 🟡 P1 | Controller | 添加 `@Validated` | 使校验生效 |
| 🟢 P2 | Service | `saveEqmMaintenance()` 加 FK 检查 | 比 DB 层报错更友好 |

---

## 五、接口契约清单

### 前端 API

| 前端调用 | 后端 Controller | 路径一致 |
|-----------|----------------|----------|
| `request.get('/admin/eqm-maintenance/list')` | `@GetMapping("/list")` | ✅ |
| `request.get('/admin/eqm-maintenance/${id}')` | `@GetMapping("/{id}")` | ✅ |
| `request.post('/admin/eqm-maintenance', data)` | `@PostMapping` | ✅ |
| `request.put('/admin/eqm-maintenance/${id}', data)` | `@PutMapping("/{id}")` | ✅ |
| `request.delete('/admin/eqm-maintenance/${id}')` | `@DeleteMapping("/{id}")` | ✅ |

### 已验证接口清单

| 接口 | 方法 | 路径 | 认证 | 状态 |
|------|------|------|------|------|
| 查询维护列表 | GET | `/admin/eqm-maintenance/list` | JWT | ✅ |
| 查询维护详情 | GET | `/admin/eqm-maintenance/{id}` | JWT | ✅ |
| 新增维护 | POST | `/admin/eqm-maintenance` | JWT | ✅ |
| 修改维护 | PUT | `/admin/eqm-maintenance/{id}` | JWT | ✅ |
| 删除维护 | DELETE | `/admin/eqm-maintenance/{id}` | JWT | ✅ |

---

## 六、数据库表结构

```sql
CREATE TABLE `eqm_maintenance` (
  `maintenance_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '维护ID',
  `equipment_id` BIGINT NOT NULL COMMENT '设备ID',
  `maintenance_type` CHAR(1) NOT NULL COMMENT '维护类型',       -- ⚠️ CHAR(1) 非 VARCHAR
  `plan_time` DATETIME NULL COMMENT '计划时间',
  `finish_time` DATETIME NULL COMMENT '完成时间',
  `responsible_user` VARCHAR(64) NULL COMMENT '责任人',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `remark` VARCHAR(255) NULL COMMENT '备注',
  PRIMARY KEY (`maintenance_id`),
  CONSTRAINT `fk_eqm_maintenance_equipment_id` FOREIGN KEY (`equipment_id`) REFERENCES `base_equipment` (`equipment_id`)
);
```

---

## 七、遗留风险

1. **无参数校验层**: 所有非法输入直接穿透到数据库层，用户看到的错误消息不友好
2. **无 FK 业务校验**: 不存在的 equipmentId 只在 DB 层被拦截，前端无法区分"设备不存在"和"其他约束冲突"
3. **maintenanceType 为 CHAR(1) 但无校验**: 开发人员容易误传长字符串（如 "preventive"），当前被 DB 层拦截但消息不明确
4. **status 字段无长度校验**: 300 字符的超长 status 穿透到 DB 层才被拦截
5. **与 BaseBomDTO、BaseRouteDTO 同类型缺陷**: eqm-maintenance 和 base-bom、base-route 存在相同的 DTO 校验缺失问题，建议统一修复

---

## 八、数据清理确认

| 数据 | 清理状态 |
|------|----------|
| eqm-maintenance: maintenanceId=1 (本轮创建) | ✅ 已通过 DELETE 删除 |
| eqm-maintenance list (apifox_p3b_mtn_ 残留) | ✅ 残留数=0 |
| base-equipment: equipmentId=2 (流水线) | ✅ 未创建临时设备，原有数据未受影响 |

---

**结论**: eqm-maintenance 模块 CRUD 功能和异常处理均正常工作。DTO 校验缺失为已知缺陷（与 base-bom、base-route 同类型）。`maintenanceType` 为 CHAR(1) 是一个需要特别注意的坑点。建议后续统一修复，但当前不影响核心功能。
