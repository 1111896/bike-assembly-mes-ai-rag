# Base-Route 模块接口测试报告

**模块**: base-route  
**测试日期**: 2026-07-10  
**测试环境**: 开发环境 (http://localhost:8080)  
**测试方式**: curl 直连测试  
**前置数据**: apifox_p3b_route_item_001 (itemId=7，已清理)  
**测试数据**: apifox_p3b_route_001 (routeId=1，已清理)

---

## 一、测试结果总览

| 类别 | 通过/总数 | 通过率 |
|------|-----------|--------|
| 正常 CRUD 流程 | 6/6 | 100% ✅ |
| 异常用例 | 6/6 | 100% ✅ |
| 数据清理 | 3/3 | 100% ✅ |
| **总计** | **15/15** | **100%** ✅ |

---

## 二、正常 CRUD 流程详细结果

| # | 用例 | 方法 | 路径 | 请求体 | 响应 code | 结果 |
|---|------|------|------|--------|-----------|------|
| 1 | POST 创建 | POST | `/admin/base-route` | `{itemId:7, routeCode:"apifox_p3b_route_001", version:"v1.0", stepsJson:"{\"steps\":[{\"seq\":1,\"name\":\"assemble\"}]}", status:"1"}` | 1 | ✅ |
| 2 | PUT 修改 | PUT | `/admin/base-route/1` | `{itemId:7, routeCode:"apifox_p3b_route_001", version:"v2.0", stepsJson:"{\"steps\":[{\"seq\":1,\"name\":\"assemble\"},{\"seq\":2,\"name\":\"inspect\"}]}", status:"1"}` | 1 | ✅ |
| 3 | GET 详情 | GET | `/admin/base-route/1` | - | 1 | ✅ |
| 4 | GET 列表 | GET | `/admin/base-route/list` | - | 1 | ✅ |
| 5 | DELETE 删除 | DELETE | `/admin/base-route/1` | - | 1 | ✅ |
| 6 | GET 确认删除 | GET | `/admin/base-route/1` | - | 0 | ✅ |

**验证点**:
- PUT 修改后 version 从 v1.0 → v2.0，stepsJson 新增 inspect 步骤 ✅
- createTime 和 updateTime 自动填充 ✅
- DELETE 后 GET 返回 `"数据不存在"` ✅
- DELETE 后列表为空 ✅

---

## 三、异常用例详细结果

| # | 用例 | 方法 | 路径 | 请求体 | 响应 msg | 结果 |
|---|------|------|------|--------|----------|------|
| 7 | POST 空 body | POST | `/admin/base-route` | `{}` | "数据操作冲突，可能存在关联数据约束" | ✅ |
| 8 | POST FK 不存在 | POST | `/admin/base-route` | `{itemId:99999, routeCode:"fk-test", version:"v1", stepsJson:"{}", status:"1"}` | "数据操作冲突，可能存在关联数据约束" | ✅ |
| 9 | PUT 不存在ID | PUT | `/admin/base-route/99999` | 正常 DTO | "数据不存在" | ✅ |
| 10 | DELETE 不存在ID | DELETE | `/admin/base-route/99999` | - | "数据不存在" | ✅ |
| 11 | 无 token | GET | `/admin/base-route/list` | - | "token无效" | ✅ |
| 12 | status 超长字符串 | POST | `/admin/base-route` | status=300个'x' | "数据操作冲突，可能存在关联数据约束" | ✅ |

**异常处理路径分析**:
- 用例 7（空 body）: `item_id` NOT NULL → `DataIntegrityViolationException` → 通用错误消息
- 用例 8（FK 不存在）: FK constraint 失败 → `DataIntegrityViolationException` → 通用错误消息
- 用例 9、10: Service 层主动检查 → `BaseException` → `"数据不存在"`
- 用例 11: `JwtTokenAdminInterceptor` 拦截 → `"token无效"`
- 用例 12: status 超长 → DB CHAR 列截断/约束 → `DataIntegrityViolationException` → 通用错误消息

---

## 四、DTO 校验缺失分析 ⚠️

### 4.1 当前状态

`BaseRouteDTO` 类 **无任何 Jakarta Validation 注解**：

```java
@Data
public class BaseRouteDTO implements Serializable {
    private Long routeId;       // 无校验
    private Long itemId;        // 无 @NotNull
    private String routeCode;   // 无 @NotBlank
    private String version;     // 无校验
    private String stepsJson;   // 无校验
    private String status;      // 无 @Size
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
```

`BaseRouteController` 类 **无 @Validated 注解**：

```java
@RestController
@RequestMapping("/admin/base-route")
public class BaseRouteController {
    @PostMapping
    public Result<BaseRouteVO> save(@RequestBody BaseRouteDTO dto) {  // 缺少 @Validated
        ...
    }
}
```

### 4.2 对比：BaseItemController 的正确实现

```java
@PostMapping
public Result<BaseItemVO> save(@Validated({Default.class, OnCreate.class}) @RequestBody BaseItemDTO dto) {
    ...
}
```

```java
@Data
public class BaseItemDTO implements Serializable {
    @NotBlank(message = "物料编码不能为空", groups = OnCreate.class)
    private String itemCode;
    @NotBlank(message = "物料名称不能为空", groups = OnCreate.class)
    private String itemName;
    @NotBlank(message = "物料类型不能为空", groups = OnCreate.class)
    @Size(max = 1, message = "物料类型长度不能超过1")
    private String itemType;
    @NotBlank(message = "单位不能为空", groups = OnCreate.class)
    private String unit;
}
```

### 4.3 与 BaseBomDTO 对比

BaseRouteDTO 与 BaseBomDTO 存在**同类型缺陷**：

| 缺陷 | BaseBomDTO | BaseRouteDTO |
|------|-----------|--------------|
| 无 Jakarta Validation 注解 | ❌ | ❌ |
| Controller 无 @Validated | ❌ | ❌ |
| itemId/FK 无 @NotNull | ❌ | ❌ |
| 业务编码字段无 @NotBlank | ❌ | ❌ |
| status 字段无 @Size | ❌ | ❌ |

### 4.4 建议修复清单

| 优先级 | 字段 | 建议注解 | 原因 |
|--------|------|----------|------|
| 🔴 P0 | `itemId` | `@NotNull(message = "产品物料ID不能为空")` | 当前空值到 DB 层才报错，消息不友好 |
| 🔴 P0 | `routeCode` | `@NotBlank(message = "路线编码不能为空")` | 同上 |
| 🔴 P0 | `stepsJson` | `@NotBlank(message = "工序步骤不能为空")` | DB 列 NOT NULL，当前空值报通用错误 |
| 🟡 P1 | `status` | `@Size(max = 1)` | CHAR(1)，缺少长度校验 |
| 🟡 P1 | `version` | `@NotBlank(message = "版本不能为空")` | 虽然 DB 有 DEFAULT，但业务上应要求 |
| 🟡 P1 | Controller | 添加 `@Validated` | 使校验生效 |
| 🟢 P2 | Service | `saveRoute()` 加 FK 检查 | 比 DB 层报错更友好 |
| 🟢 P2 | Service | `saveRoute()` 加 routeCode 重复检查 | 当前复用全局 `DuplicateKeyException`，消息为 "数据已存在" |

---

## 五、接口契约清单

### 前端 API (已验证一致)

| 前端调用 (baseRoute.ts) | 后端 Controller | 路径一致 |
|--------------------------|----------------|----------|
| `request.get('/admin/base-route/list')` | `@GetMapping("/list")` | ✅ |
| `request.get('/admin/base-route/${id}')` | `@GetMapping("/{id}")` | ✅ |
| `request.post('/admin/base-route', data)` | `@PostMapping` | ✅ |
| `request.put('/admin/base-route/${id}', data)` | `@PutMapping("/{id}")` | ✅ |
| `request.delete('/admin/base-route/${id}')` | `@DeleteMapping("/{id}")` | ✅ |

### 已验证接口清单

| 接口 | 方法 | 路径 | 认证 | 状态 |
|------|------|------|------|------|
| 查询路线列表 | GET | `/admin/base-route/list` | JWT | ✅ |
| 查询路线详情 | GET | `/admin/base-route/{id}` | JWT | ✅ |
| 新增路线 | POST | `/admin/base-route` | JWT | ✅ |
| 修改路线 | PUT | `/admin/base-route/{id}` | JWT | ✅ |
| 删除路线 | DELETE | `/admin/base-route/{id}` | JWT | ✅ |

---

## 六、数据库表结构

```sql
CREATE TABLE `base_route` (
  `route_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '路线ID',
  `item_id` BIGINT NOT NULL COMMENT '产品物料ID',
  `route_code` VARCHAR(64) NOT NULL COMMENT '路线编码',
  `version` VARCHAR(32) NOT NULL DEFAULT 'V1.0' COMMENT '版本',
  `steps_json` JSON NOT NULL COMMENT '工序步骤JSON',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`route_id`),
  UNIQUE KEY `uk_base_route_route_code` (`route_code`),
  CONSTRAINT `fk_base_route_item_id` FOREIGN KEY (`item_id`) REFERENCES `base_item` (`item_id`)
);
```

---

## 七、遗留风险

1. **无参数校验层**: 所有非法输入直接穿透到数据库层，用户看到的错误消息不友好
2. **无 FK 业务校验**: 不存在的 itemId 只在 DB 层被拦截，前端无法区分"物料不存在"和"其他约束冲突"
3. **无重复 routeCode 业务校验**: 依赖 DB unique key，无法在业务层给出精确提示
4. **status 字段无长度校验**: 300 字符的超长 status 穿透到 DB 层才被拦截
5. **与 BaseBomDTO 同类型缺陷**: base-route 和 base-bom 存在相同的 DTO 校验缺失问题，建议统一修复

---

## 八、数据清理确认

| 数据 | 清理状态 |
|------|----------|
| base-route: routeId=1 (apifox_p3b_route_001) | ✅ 已通过 DELETE 删除 |
| base-item: itemId=7 (apifox_p3b_route_item_001) | ✅ 已通过 DELETE 删除 |
| base-route list (apifox_p3b_route_ 残留) | ✅ 残留数=0 |
| base-item list (apifox_p3b_route_item_ 残留) | ✅ 残留数=0 |

---

**结论**: base-route 模块 CRUD 功能和异常处理均正常工作。DTO 校验缺失为已知缺陷（与 base-bom 同类型），建议后续统一修复，但当前不影响核心功能。
