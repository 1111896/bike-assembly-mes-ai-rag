# Base-BOM 模块接口测试报告

**模块**: base-bom  
**测试日期**: 2026-07-10  
**测试环境**: 开发环境 (http://localhost:8080)  
**测试方式**: curl 直连测试  
**前置数据**: apifox_p3b_item_001 (itemId=6，已清理)  
**测试数据**: apifox_p3b_bom_001 (bomId=1，已清理)

---

## 一、测试结果总览

| 类别 | 通过/总数 | 通过率 |
|------|-----------|--------|
| 正常 CRUD 流程 | 6/6 | 100% ✅ |
| 异常用例 | 5/5 | 100% ✅ |
| 数据清理 | 2/2 | 100% ✅ |
| **总计** | **13/13** | **100%** ✅ |

---

## 二、正常 CRUD 流程详细结果

| # | 用例 | 方法 | 路径 | 请求体 | 响应 code | 结果 |
|---|------|------|------|--------|-----------|------|
| 1 | POST 创建 | POST | `/admin/base-bom` | `{itemId:6, bomCode:"apifox_p3b_bom_001", version:"v1.0", detailsJson:"{\"parts\":[]}", status:"1"}` | 1 | ✅ |
| 2 | PUT 修改 | PUT | `/admin/base-bom/1` | `{itemId:6, bomCode:"apifox_p3b_bom_001", version:"v2.0", detailsJson:"{\"parts\":[{\"name\":\"frame\"}]}", status:"1"}` | 1 | ✅ |
| 3 | GET 详情 | GET | `/admin/base-bom/1` | - | 1 | ✅ |
| 4 | GET 列表 | GET | `/admin/base-bom/list` | - | 1 | ✅ |
| 5 | DELETE 删除 | DELETE | `/admin/base-bom/1` | - | 1 | ✅ |
| 6 | GET 确认删除 | GET | `/admin/base-bom/1` | - | 0 | ✅ |

**验证点**:
- PUT 修改后 version 从 v1.0 → v2.0，detailsJson 更新正确 ✅
- createTime 和 updateTime 自动填充 ✅
- DELETE 后 GET 返回 `"数据不存在"` ✅
- DELETE 后列表为空 ✅

---

## 三、异常用例详细结果

| # | 用例 | 方法 | 路径 | 请求体 | 响应 msg | 结果 |
|---|------|------|------|--------|----------|------|
| 7 | POST 空 body | POST | `/admin/base-bom` | `{}` | "数据操作冲突，可能存在关联数据约束" | ✅ |
| 8 | POST FK不存在 | POST | `/admin/base-bom` | `{itemId:99999, bomCode:"fk-test", version:"v1", detailsJson:"{}", status:"1"}` | "数据操作冲突，可能存在关联数据约束" | ✅ |
| 9 | PUT 不存在ID | PUT | `/admin/base-bom/99999` | 正常 DTO | "数据不存在" | ✅ |
| 10 | DELETE 不存在ID | DELETE | `/admin/base-bom/99999` | - | "数据不存在" | ✅ |
| 11 | 无 token | GET | `/admin/base-bom/list` | - | "token无效" | ✅ |

**异常处理路径分析**:
- 用例 7（空 body）: `item_id` NOT NULL → `DataIntegrityViolationException` → 通用错误消息
- 用例 8（FK 不存在）: FK constraint `fk_base_bom_item_id` 失败 → `DataIntegrityViolationException` → 通用错误消息
- 用例 9、10: Service 层主动检查 → `BaseException` → `"数据不存在"`
- 用例 11: `JwtTokenAdminInterceptor` 拦截 → HTTP 401 + `"token无效"`

---

## 四、DTO 校验缺失分析 ⚠️

### 4.1 当前状态

`BaseBomDTO` 类 **无任何 Jakarta Validation 注解**：

```java
@Data
public class BaseBomDTO implements Serializable {
    private Long bomId;         // 无校验
    private Long itemId;        // 无 @NotNull
    private String bomCode;     // 无 @NotBlank
    private String version;     // 无校验
    private String detailsJson; // 无校验
    private String status;      // 无 @Size
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
```

`BaseBomController` 类 **无 @Validated 注解**：

```java
@RestController
@RequestMapping("/admin/base-bom")
public class BaseBomController {
    @PostMapping
    public Result<BaseBomVO> save(@RequestBody BaseBomDTO dto) {  // 缺少 @Validated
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

### 4.3 建议修复清单

| 优先级 | 字段 | 建议注解 | 原因 |
|--------|------|----------|------|
| 🔴 P0 | `itemId` | `@NotNull(message = "成品物料ID不能为空")` | 当前空值到 DB 层才报错，消息不友好 |
| 🔴 P0 | `bomCode` | `@NotBlank(message = "BOM编码不能为空")` | 同上 |
| 🔴 P0 | `detailsJson` | `@NotBlank(message = "子件明细不能为空")` | DB 列 NOT NULL，当前空值报通用错误 |
| 🟡 P1 | `status` | `@Size(max = 1)` | CHAR(1)，缺少长度校验 |
| 🟡 P1 | `version` | `@NotBlank(message = "版本不能为空")` | 虽然 DB 有 DEFAULT，但业务上应要求 |
| 🟡 P1 | Controller | 添加 `@Validated` | 使校验生效 |
| 🟢 P2 | Service | `saveBom()` 加 FK 检查 | 比 DB 层报错更友好 |
| 🟢 P2 | Service | `saveBom()` 加 bomCode 重复检查 | 当前复用全局 `DuplicateKeyException`，消息为 "数据已存在" |

---

## 五、接口契约清单

### 前端 API (已验证一致)

| 前端调用 (baseBom.ts) | 后端 Controller | 路径一致 |
|------------------------|----------------|----------|
| `request.get('/admin/base-bom/list')` | `@GetMapping("/list")` | ✅ |
| `request.get('/admin/base-bom/${id}')` | `@GetMapping("/{id}")` | ✅ |
| `request.post('/admin/base-bom', data)` | `@PostMapping` | ✅ |
| `request.put('/admin/base-bom/${id}', data)` | `@PutMapping("/{id}")` | ✅ |
| `request.delete('/admin/base-bom/${id}')` | `@DeleteMapping("/{id}")` | ✅ |

### 已验证接口清单

| 接口 | 方法 | 路径 | 认证 | 状态 |
|------|------|------|------|------|
| 查询BOM列表 | GET | `/admin/base-bom/list` | JWT | ✅ |
| 查询BOM详情 | GET | `/admin/base-bom/{id}` | JWT | ✅ |
| 新增BOM | POST | `/admin/base-bom` | JWT | ✅ |
| 修改BOM | PUT | `/admin/base-bom/{id}` | JWT | ✅ |
| 删除BOM | DELETE | `/admin/base-bom/{id}` | JWT | ✅ |

---

## 六、数据库表结构

```sql
CREATE TABLE `base_bom` (
  `bom_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'BOM ID',
  `item_id` BIGINT NOT NULL COMMENT '成品物料ID',
  `bom_code` VARCHAR(64) NOT NULL COMMENT 'BOM编码',
  `version` VARCHAR(32) NOT NULL DEFAULT 'V1.0' COMMENT '版本',
  `details_json` JSON NOT NULL COMMENT '子件明细JSON',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`bom_id`),
  UNIQUE KEY `uk_base_bom_bom_code` (`bom_code`),
  CONSTRAINT `fk_base_bom_item_id` FOREIGN KEY (`item_id`) REFERENCES `base_item` (`item_id`)
);
```

---

## 七、遗留风险

1. **无参数校验层**: 所有非法输入直接穿透到数据库层，用户看到的错误消息不友好
2. **无 FK 业务校验**: 不存在的 itemId 只在 DB 层被拦截，前端无法区分"物料不存在"和"其他约束冲突"
3. **无重复 bomCode 业务校验**: 依赖 DB unique key，无法在业务层给出精确提示

---

## 八、数据清理确认

| 数据 | 清理状态 |
|------|----------|
| base-bom: bomId=1 (apifox_p3b_bom_001) | ✅ 已通过 DELETE 删除 |
| base-item: itemId=6 (apifox_p3b_item_001) | ✅ 已通过 DELETE 删除 |
| base-bom 列表 | ✅ 确认为空 |
| base-item 列表 | ✅ 确认为空 |

---

**结论**: base-bom 模块 CRUD 功能和异常处理均正常工作。DTO 校验缺失为已知缺陷，建议后续统一修复，但当前不影响核心功能。
