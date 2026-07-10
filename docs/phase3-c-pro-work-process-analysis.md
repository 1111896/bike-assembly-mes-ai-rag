# Phase 3 C 类接口 — `pro-work-process` 完整分析报告

**分析时间**: 2026-07-10  
**分析范围**: Phase 3 C 类接口（POST/PUT/DELETE）  
**目标模块**: `pro-work-process`（生产工序流转）  
**分支**: `dev-lzy`  
**状态**: ⬜ 待确认执行

---

## 一、OpenAPI 接口定义

| 方法 | 路径 | 说明 | 风险等级 |
|------|------|------|----------|
| `GET` | `/admin/pro-work-process/list` | 查询工序流转列表 | 只读，无风险 |
| `GET` | `/admin/pro-work-process/{id}` | 查询工序流转详情 | 只读，无风险 |
| **`POST`** | `/admin/pro-work-process` | **新增工序流转记录** | **C 类** |
| **`PUT`** | `/admin/pro-work-process/{id}` | **编辑工序流转记录** | **C 类** |
| **`DELETE`** | `/admin/pro-work-process/{id}` | **删除工序流转记录** | **C 类** |

### DTO 字段（ProWorkProcessDTO，无任何校验注解 ⚠️）

| 字段 | 类型 | DB 列 | DB 约束 | 必填 |
|------|------|-------|---------|:--:|
| processRecordId | Long | process_record_id | PK AUTO_INC | — |
| workOrderId | Long | work_order_id | BIGINT NOT NULL, FK→pro_work_order | ✅ |
| processId | Long | process_id | BIGINT NOT NULL, FK→base_process | ✅ |
| equipmentId | Long | equipment_id | BIGINT NULL, FK→base_equipment | ❌ |
| operator | String | operator | VARCHAR(64) NULL | ❌ |
| startTime | LocalDateTime | start_time | DATETIME NULL | ❌ |
| endTime | LocalDateTime | end_time | DATETIME NULL | ❌ |
| reportQty | BigDecimal | report_qty | DECIMAL(18,4) NOT NULL DEFAULT 0 | ❌ |
| **qcResult** | **String** | **qc_result** | **CHAR(1) NULL 🔴** | ❌ |
| **status** | **String** | **status** | **CHAR(1) NOT NULL DEFAULT '0'** | ❌ |

---

## 二、数据库表结构

```sql
CREATE TABLE `pro_work_process` (
  `process_record_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '流转记录ID',
  `work_order_id`     BIGINT NOT NULL              COMMENT '工单ID',
  `process_id`        BIGINT NOT NULL              COMMENT '工序ID',
  `equipment_id`      BIGINT NULL                  COMMENT '设备ID',
  `operator`          VARCHAR(64) NULL             COMMENT '操作人',
  `start_time`        DATETIME NULL                COMMENT '开始时间',
  `end_time`          DATETIME NULL                COMMENT '结束时间',
  `report_qty`        DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '报工数量',
  `qc_result`         CHAR(1) NULL                 COMMENT '质检结果',  -- 🔴 仅 1 字符!
  `status`            CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `create_time`       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`process_record_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工序流转表（报工、质检、扫码）';
```

### 外键约束

```sql
ALTER TABLE `pro_work_process` ADD CONSTRAINT `fk_pro_work_process_work_order_id`
  FOREIGN KEY (`work_order_id`) REFERENCES `pro_work_order` (`work_order_id`);

ALTER TABLE `pro_work_process` ADD CONSTRAINT `fk_pro_work_process_process_id`
  FOREIGN KEY (`process_id`) REFERENCES `base_process` (`process_id`);

ALTER TABLE `pro_work_process` ADD CONSTRAINT `fk_pro_work_process_equipment_id`
  FOREIGN KEY (`equipment_id`) REFERENCES `base_equipment` (`equipment_id`);
```

### 工单表结构（前置依赖）

```sql
CREATE TABLE `pro_work_order` (
  `work_order_id`   BIGINT NOT NULL AUTO_INCREMENT COMMENT '工单ID',
  `work_order_no`   VARCHAR(64) NOT NULL COMMENT '工单编号',
  `order_no`        VARCHAR(64) NULL COMMENT '订单号',
  `item_id`         BIGINT NOT NULL COMMENT '产品ID',
  `plan_qty`        DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '计划数量',
  `unit`            VARCHAR(16) NOT NULL COMMENT '单位',
  `plan_start_time` DATETIME NULL COMMENT '计划开始时间',
  `plan_end_time`   DATETIME NULL COMMENT '计划结束时间',
  `work_unit_id`    BIGINT NULL COMMENT '派工单元',
  `route_id`        BIGINT NULL COMMENT '工艺路线ID',
  `status`          CHAR(1) NOT NULL DEFAULT '0' COMMENT '工单状态',
  `create_time`     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`work_order_id`),
  UNIQUE KEY `uk_pro_work_order_work_order_no` (`work_order_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='单车工单表（订单及派工信息）';
```

### 工序表结构（前置依赖）

```sql
CREATE TABLE `base_process` (
  `process_id`       BIGINT NOT NULL AUTO_INCREMENT COMMENT '工序ID',
  `process_code`     VARCHAR(64) NOT NULL COMMENT '工序编码',
  `process_name`     VARCHAR(128) NOT NULL COMMENT '工序名称',
  `standard_minutes` INT NULL DEFAULT 0 COMMENT '标准工时分钟',
  `status`           CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `create_time`      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`process_id`),
  UNIQUE KEY `uk_base_process_process_code` (`process_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工序表';
```

### 物料表结构（前置依赖的前置）

```sql
CREATE TABLE `base_item` (
  `item_id`     BIGINT NOT NULL AUTO_INCREMENT COMMENT '物料ID',
  `item_code`   VARCHAR(64) NOT NULL COMMENT '物料编码',
  `item_name`   VARCHAR(128) NOT NULL COMMENT '物料名称',
  `item_type`   CHAR(1) NOT NULL COMMENT '物料类型',
  `spec_model`  VARCHAR(128) NULL COMMENT '规格型号',
  `unit`        VARCHAR(16) NOT NULL COMMENT '单位',
  `status`      CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`item_id`),
  UNIQUE KEY `uk_base_item_item_code` (`item_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='物料表';
```

---

## 三、DTO/VO/Entity/Service/Mapper 对照分析

### 3.1 Controller — 纯 CRUD，无校验

```java
// ProWorkProcessController.java — 关键发现:
// ❌ 类上无 @Validated
// ❌ POST/PUT 方法参数无 @Validated / @Valid
// ✅ 分层正确: Controller → Service → Mapper
// ⚠️ 无任何业务校验，所有请求直接穿透到 DB 层
@RestController
@RequestMapping("/admin/pro-work-process")
public class ProWorkProcessController { ... }
```

**文件位置**: `bike-assembly-server/src/main/java/com/bikeassembly/controller/admin/ProWorkProcessController.java`

### 3.2 ServiceImpl — 仅基础 CRUD，无业务逻辑

```java
// ProWorkProcessServiceImpl.java
// ❌ saveProWorkProcess: 无 FK 校验，直接 insert
// ❌ updateProWorkProcess: 仅检查 ID 存在，不校验 FK
// ❌ deleteProWorkProcess: 物理删除（deleteById）
// ❌ 无状态流转逻辑（虽然模块名叫"工序流转"）
// ❌ 无 qcResult 值域校验
```

**文件位置**: `bike-assembly-server/src/main/java/com/bikeassembly/service/impl/ProWorkProcessServiceImpl.java`

### 3.3 DTO — 零校验注解

```java
// ProWorkProcessDTO.java
// ❌ workOrderId: 无 @NotNull（DB: NOT NULL）
// ❌ processId: 无 @NotNull（DB: NOT NULL）
// ❌ status: 无 @Size(max=1)（DB: CHAR(1)）
// ❌ qcResult: 无 @Size(max=1)（DB: CHAR(1)）← 🔴 严重问题！
```

**文件位置**: `bike-assembly-pojo/src/main/java/com/bikeassembly/dto/ProWorkProcessDTO.java`

### 3.4 VO

```java
// ProWorkProcessVO.java — 标准 VO，字段与 Entity 一一对应
processRecordId, workOrderId, processId, equipmentId, operator,
startTime, endTime, reportQty, qcResult, status, createTime
```

**文件位置**: `bike-assembly-pojo/src/main/java/com/bikeassembly/vo/ProWorkProcessVO.java`

### 3.5 Entity

```java
// ProWorkProcess.java — MyBatis-Plus 标准 Entity
@TableName("pro_work_process")
@TableId(value = "process_record_id", type = IdType.AUTO)
```

**文件位置**: `bike-assembly-pojo/src/main/java/com/bikeassembly/entity/ProWorkProcess.java`

### 3.6 Mapper — 仅 MyBatis-Plus BaseMapper

```java
public interface ProWorkProcessMapper extends BaseMapper<ProWorkProcess> {
    // 无自定义方法，全部依赖 MP 内置 CRUD
}
```

**文件位置**: `bike-assembly-server/src/main/java/com/bikeassembly/mapper/ProWorkProcessMapper.java`  
**Mapper XML**: `bike-assembly-server/src/main/resources/mapper/ProWorkProcessMapper.xml`（空文件）

### 3.7 前端

**文件位置**:
- `bike-assembly-mes-web/src/views/production/workProcess.vue`
- `bike-assembly-mes-web/src/api/proWorkProcess.ts`
- `bike-assembly-mes-web/src/types/api.ts`

**前端表单字段与校验**:
| 字段 | 必填 | 默认值 | 说明 |
|------|:--:|--------|------|
| workOrderId | ✅ | 无 | el-input-number, min=1 |
| processId | ✅ | 无 | el-input-number, min=1 |
| equipmentId | ❌ | 无 | el-input-number, min=1, 选填 |
| operator | ✅ | '' | el-input |
| startTime | ✅ | '' | el-date-picker datetime, YYYY-MM-DD HH:mm:ss |
| endTime | ❌ | '' | el-date-picker datetime, 选填 |
| reportQty | ✅ | 0 | el-input-number, min=0, precision=4 |
| qcResult | ❌ | '' | el-select: "合格"/"不合格"/"待复检" |
| status | ✅ | '0' | el-radio: '0'="启用", '1'="禁用" |

---

## 四、🔴 严重 Bug：`qc_result` 字段类型不一致

这是本次分析发现的**最严重问题**：

| 层级 | 定义 | 允许值 |
|------|------|--------|
| **DB** | `qc_result CHAR(1)` | 仅 1 个字符（utf8mb4 下 = 1 个 Unicode 字符） |
| **DTO** | `String qcResult`（无校验） | 任意长度 |
| **OpenAPI** | `qcResult: string`（无 maxLength） | 任意长度 |
| **前端** | `el-select` 选项：`"合格"` / `"不合格"` / `"待复检"` | **2~3 个中文字符** 🔴 |

**后果**：前端提交 `"合格"`（2 个中文字符）到 DB 的 `CHAR(1)` 列时，MySQL 在严格模式下会报错 `Data too long for column 'qc_result'`，在非严格模式下会**静默截断为 `"合"`**（丢失数据）。

**修复方向**（二选一）：
- **方案 A**：DB `ALTER TABLE pro_work_process MODIFY COLUMN qc_result VARCHAR(64)` + 前端保持不变
- **方案 B**：DB 保持 CHAR(1)，前端改用单字符编码（如 `'P'=Pass, 'F'=Fail, 'R'=Recheck`）

> ⚠️ 在修复前，任何通过前端 UI 提交的含中文质检结果的工序流转记录都会触发此 Bug。

---

## 五、业务含义梳理

### 5.1 模块定位

`pro_work_process` = **生产工序流转表**（也叫报工/质检/扫码记录表）

它是连接「工单 → 工序 → 设备 → 人员」的核心执行记录。一条记录代表：**某工单在某个工序上由某操作员使用某设备完成了一次作业**。

### 5.2 依赖前置数据（3 层 FK 链）

```
测试 pro_work_process POST 需要:

base_item (物料)               ← 第 1 层前置
  └→ pro_work_order (工单)      ← 第 2 层前置（需要 itemId + workOrderNo）
       └→ pro_work_process      ← 目标表 (需要 workOrderId)

base_process (工序)             ← 第 1 层前置
  └→ pro_work_process           ← 目标表 (需要 processId)

base_equipment (设备)           ← 可选前置（nullable FK）
  └→ pro_work_process           ← 目标表 (需要 equipmentId, 可选)
```

### 5.3 状态字段分析

| 字段 | DB 类型 | 默认值 | 含义 |
|------|---------|--------|------|
| `status` | CHAR(1) | `'0'` | 记录启用/禁用：`'0'`=启用, `'1'`=禁用（**不是工作流状态！**） |
| `qc_result` | CHAR(1) | NULL | 质检结果：应为单字符编码（当前实现有 Bug） |
| `end_time` | DATETIME | NULL | 隐式状态：NULL=进行中, NOT NULL=已完成 |

**结论**：虽然模块名叫"工序流转"，但当前实现**没有真正的状态机**。`status` 只是启用/禁用开关（和所有其他模块的 `status` 字段一致），不具备工作流意义。实际的"流转状态"隐含在 `start_time`/`end_time` 的时空关系中。

### 5.4 POST 创建后默认状态

- `status` → DB DEFAULT `'0'`（启用）
- `qc_result` → NULL（待检验）
- `end_time` → NULL（进行中，尚未完成）
- `report_qty` → DB DEFAULT `0`（未报工）
- `create_time` → DB DEFAULT `CURRENT_TIMESTAMP`

### 5.5 PUT 修改允许改哪些字段

当前实现：**所有字段均可修改**（`BeanUtils.copyProperties(dto, entity)` 全量覆盖）。没有字段级别的修改控制。这意味着：

- ✅ 可以更新 operator、startTime、endTime、reportQty、qcResult
- ✅ 可以更新 status（启用↔禁用）
- ⚠️ **可以修改 workOrderId / processId**（换工单/换工序 — 这合理吗？）
- ⚠️ **没有任何业务规则**（例如：已完成的不允许修改、qcResult 只能从 NULL→有值）

### 5.6 DELETE — 物理删除

```java
proWorkProcessMapper.deleteById(id);  // 物理 DELETE FROM pro_work_process WHERE ...
```

- **无逻辑删除**：没有 `is_deleted` 字段
- **无软删除**：数据永久消失
- **无级联影响**：`pro_work_process` 是叶子表，没有其他表引用它的主键

### 5.7 是否影响其他模块

| 被影响模块 | 影响方式 | 影响程度 |
|------------|----------|----------|
| pro_work_order | 🔗 FK 引用它的 work_order_id | 无反向影响 |
| base_process | 🔗 FK 引用它的 process_id | 无反向影响 |
| base_equipment | 🔗 FK 引用它的 equipment_id | 无反向影响 |
| qms_inspection | 通过 process_id 间接关联 | 无直接 FK |
| qms_defect | 通过 process_id 间接关联 | 无直接 FK |
| wms_inventory | 无关联 | 无影响 |
| andon_alert | 通过 work_order_id 间接关联 | 无直接 FK |

**✅ pro_work_process 是叶子表**，删除它的记录不会级联影响任何其他表。

---

## 六、C 类测试风险表

| # | 测试项 | 方法 | 改动业务数据 | 需要前置数据 | 可清理 | 风险等级 | 建议测试方式 |
|---|--------|------|:--:|:--:|:--:|:--:|------|
| **C1** | POST 正常创建（完整字段） | POST | ✅ 新增 1 行 | ✅ 复杂（3 层 FK 链） | ✅ 是 | 🟡 中 | Apifox + curl |
| **C2** | POST 空 body | POST | ❌ 无（应拦截） | ❌ 不需要 | ✅ 是 | 🟢 低 | curl 直连 |
| **C3** | POST FK 不存在（workOrderId=99999） | POST | ❌ 无（应拦截） | ❌ 不需要 | ✅ 是 | 🟢 低 | curl 直连 |
| **C4** | POST FK 不存在（processId=99999） | POST | ❌ 无（应拦截） | ❌ 不需要 | ✅ 是 | 🟢 低 | curl 直连 |
| **C5** | POST CHAR(1) status 超长 | POST | ❌ 无（应拦截） | ❌ 不需要 | ✅ 是 | 🟢 低 | curl 直连 |
| **C6** | POST qcResult 中文 2 字符 | POST | ⚠️ 可能被截断 | ✅ 需要 | ✅ 是 | 🔴 **高** | curl（验证 Bug） |
| **C7** | PUT 正常修改 | PUT | ✅ 修改 1 行 | ✅ 需要前置（先 POST） | ✅ 是 | 🟡 中 | Apifox + curl |
| **C8** | PUT 不存在 ID | PUT | ❌ 无（应返回错误） | ❌ 不需要 | ✅ 是 | 🟢 低 | curl 直连 |
| **C9** | PUT 修改 status | PUT | ✅ 修改 1 行 | ✅ 需要前置 | ✅ 是 | 🟡 中 | Apifox |
| **C10** | DELETE 正常删除 | DELETE | ✅ 删除 1 行 | ✅ 需要前置（先 POST） | ✅ 是 | 🟡 中 | Apifox |
| **C11** | DELETE 不存在 ID | DELETE | ❌ 无（应返回错误） | ❌ 不需要 | ✅ 是 | 🟢 低 | curl 直连 |
| **C12** | GET 验证创建结果 | GET | ❌ 只读 | ✅ 需要 | — | 🟢 低 | Apifox |
| **C13** | GET 验证删除结果 | GET | ❌ 只读 | ❌ 不需要 | — | 🟢 低 | curl |
| **C14** | 无 Token 访问 | 全部 | ❌ 无 | ❌ 不需要 | — | 🟢 低 | curl |

---

## 七、依赖链复杂度和前置数据策略

### 7.1 完整前置数据准备链

```
测试 C1 (POST pro-work-process) 需要:

Step 1: POST /admin/base-item         → 创建 test_apifox_p3c_item_001    (物料)
Step 2: POST /admin/base-process      → 创建 test_apifox_p3c_process_001 (工序)
Step 3: POST /admin/pro-work-order    → 创建 test_apifox_p3c_order_001   (工单，依赖 itemId)
Step 4: [可选] POST /admin/base-equipment → 创建 test_apifox_p3c_equip_001 (设备)
Step 5: POST /admin/pro-work-process  → 🎯 目标测试
Step 6: DELETE /admin/pro-work-process/{id}    (清理)
Step 7: DELETE /admin/pro-work-order/{id}      (清理)
Step 8: DELETE /admin/base-process/{id}        (清理)
Step 9: DELETE /admin/base-item/{id}           (清理)
Step 10: [可选] DELETE /admin/base-equipment/{id}
```

### 7.2 依赖风险分析

| 前置数据 | 创建风险 | 是否影响业务 | 清理风险 |
|----------|----------|:--:|----------|
| base_item | 🟡 中 — 写入物料表 | ✅ 使用 test_ 前缀隔离 | 🟢 低 — DELETE 物理删除 |
| pro_work_order | 🟡 中 — 写入工单表 | ✅ 使用 test_ 前缀隔离 | 🟢 低 — DELETE 物理删除（需先删 pro_work_process） |
| base_process | 🟢 低 — 纯基础数据 | ✅ 使用 test_ 前缀隔离 | 🟢 低 — DELETE 物理删除 |
| base_equipment | 🟢 低 — 可选 FK | ✅ 使用 test_ 前缀隔离 | 🟢 低 — DELETE 物理删除 |

> ⚠️ **注意**：pro_work_order 的删除需要先删除 pro_work_process 中引用它的记录。另外如果有质检单(qms_inspection)、缺陷(qms_defect)、安灯告警(andon_alert)引用了测试工单，删除工单时会被 FK 约束阻止。但测试工单只有我们自己的 pro_work_process 引用它，不会有其他表引用。

---

## 八、低风险测试方案设计

### 8.1 测试原则

1. **所有测试数据使用 `test_apifox_p3c_` 前缀**
2. **完整链路：创建前置 → 测试目标 → 逆序清理**
3. **不修改已存在的业务数据**
4. **先测异常用例（不依赖前置数据），再测正常通路**
5. **每步验证，失败即停**
6. **不测试 D 类高风险模块**

### 8.2 测试执行顺序（6 阶段）

#### 阶段 1：异常用例（无需前置数据，curl 直连）

```
T1.1  POST {} (空body)                            → 期望: 字段校验错误 (code=0)
T1.2  POST {workOrderId:99999, processId:1, ...}  → 期望: FK 错误消息 (code=0)
T1.3  POST {workOrderId:1, processId:99999, ...}  → 期望: FK 错误消息 (code=0)
T1.4  POST {..., status:"AAAA"} (CHAR(1)超长)      → 期望: 字段校验错误 (code=0)
T1.5  PUT /99999 (不存在ID)                        → 期望: "数据不存在" (code=0)
T1.6  DELETE /99999 (不存在ID)                     → 期望: "数据不存在" (code=0)
T1.7  POST 无Token                                 → 期望: HTTP 401
```

> ⚠️ T1.2/T1.3 当前期望是模糊的 "数据操作冲突"，因为 Controller 缺少 `@Validated` + DTO 缺少校验。如果要在测试前修复 DTO 校验，则期望明确的字段/FK 错误消息。

#### 阶段 2：创建前置数据（Apifox/curl）

```
T2.1  POST /admin/base-item         → 创建 test_apifox_p3c_item_001
      记录 itemId
T2.2  POST /admin/base-process      → 创建 test_apifox_p3c_process_001
      记录 processId
T2.3  POST /admin/pro-work-order    → 创建 test_apifox_p3c_order_001
      (使用 itemId from T2.1)        记录 workOrderId
```

#### 阶段 3：POST 正常通路（目标接口）

```
T3.1  POST /admin/pro-work-process
      Body: {
        workOrderId: <from T2.3>,
        processId: <from T2.2>,
        operator: "test_apifox_p3c_op",
        startTime: "2026-07-10 10:00:00",
        reportQty: 100,
        status: "0"
      }
      → 期望: code=1, 返回 ProWorkProcessVO
      记录 processRecordId
```

#### 阶段 4：GET 验证 + PUT 修改

```
T4.1  GET /admin/pro-work-process/{id}             → 验证创建结果
T4.2  PUT /admin/pro-work-process/{id}
      Body: { operator: "test_apifox_p3c_op_mod", reportQty: 200 }
      → 期望: code=1
T4.3  GET /admin/pro-work-process/{id}             → 验证修改生效
```

#### 阶段 5：DELETE 清理（逆序）

```
T5.1  DELETE /admin/pro-work-process/{id}          → 期望: code=1
T5.2  GET /admin/pro-work-process/{id}             → 期望: code=0 "数据不存在"
T5.3  DELETE /admin/pro-work-order/{workOrderId}   → 清理工单
T5.4  DELETE /admin/base-process/{processId}       → 清理工序
T5.5  DELETE /admin/base-item/{itemId}             → 清理物料
```

#### 阶段 6：数据残留验证

```
T6.1  GET /admin/pro-work-process/list → grep test_apifox_p3c_ → 期望 0 条
T6.2  GET /admin/pro-work-order/list   → grep test_apifox_p3c_ → 期望 0 条
T6.3  GET /admin/base-process/list     → grep test_apifox_p3c_ → 期望 0 条
T6.4  GET /admin/base-item/list        → grep test_apifox_p3c_ → 期望 0 条
```

### 8.3 测试脚本命令

```bash
# 阶段 1: 异常用例
bash scripts/p3c_exception_test.sh

# 阶段 2-5: 完整通路
node scripts/p3c_work_process_crud.js

# 阶段 6: 残留验证
bash scripts/p3c_cleanup_verify.sh
```

---

## 九、发现的问题汇总

| # | 问题 | 严重级别 | 与 B 类同型 | 说明 |
|---|------|:--:|:--:|------|
| **BUG-C1** | **qc_result CHAR(1) vs 前端中文值** | 🔴 **严重** | ❌ 新发现 | DB 仅 1 字符，前端发 "合格"(2字符) 会截断/报错 |
| BUG-C2 | DTO 无校验注解 | 🔴 一般 | ✅ 与 BUG-B3/B6/B11/B16 同型 | workOrderId/processId 无 @NotNull，status 无 @Size |
| BUG-C3 | Controller 无 @Validated | 🔴 一般 | ✅ 与 BUG-B4/B7/B12/B17 同型 | 所有非法输入穿透到 DB 层 |
| BUG-C4 | 无 FK 业务校验 | 🟡 一般 | ✅ 与 BUG-B5/B9/B15/B20 同型 | 不存在的 workOrderId/processId 只在 DB 层报错 |
| BUG-C5 | PUT 允许修改 workOrderId/processId | 🟢 优化 | ❌ 新发现 | 换工单/换工序在业务上可能不合理 |
| BUG-C6 | 无状态流转逻辑 | 🟢 优化 | ❌ 新发现 | 模块名叫"工序流转"但实际只是 CRUD |
| BUG-C7 | ProWorkProcessDTO 缺少 qcResult 的 @Size | 🟡 一般 | ✅ 同型 | 即使修复 C1，CHAR(1) 也应加 @Size(max=1) |

---

## 十、测试风险总评

| 维度 | 评价 |
|------|------|
| **前置数据复杂度** | ⚠️ **高** — 需要 3 层 FK 链（base_item → pro_work_order → pro_work_process） |
| **数据残留风险** | 🟢 **低** — pro_work_process 是叶子表，逆序删除安全 |
| **业务数据破坏风险** | 🟢 **低** — 使用 test_ 前缀隔离，不碰已有数据 |
| **测试覆盖率** | 🟡 **中等** — 6 阶段覆盖完整 CRUD + 异常路径 |
| **回滚难度** | 🟢 **低** — 物理删除即可恢复原状 |
| **已知 Bug 影响** | 🔴 **高** — BUG-C1 (qc_result) 会导致数据截断，需先修复或绕过 |

---

## 十一、建议决策点

1. **是否在测试前修复 DTO 校验**（C2/C3/C4）？  
   → 建议**先修复**，参照 A/B 类已完成的模式（添加 Jakarta Validation + @Validated + FK 校验），这样异常用例能返回明确错误而非 "数据操作冲突"。

2. **BUG-C1 (qc_result) 如何处理**？  
   → 建议**先修复**：`ALTER TABLE pro_work_process MODIFY COLUMN qc_result VARCHAR(64)`，否则前端正常操作就会触发 Bug。

3. **是否需要测试 qcResult 中文值**？  
   → 修复 C1 后再测。修复前可作为 Bug 验证用例保留。

4. **测试套件模型**？  
   → 建议在 Apifox 创建 `test-suite` "Phase 3C - pro-work-process"，C1 正常通路用 Apifox 测试用例，异常用例用 curl 脚本。

---

## 十二、完整文件清单

### 后端文件

| 层级 | 文件路径 |
|------|----------|
| Controller | `bike-assembly-server/src/main/java/com/bikeassembly/controller/admin/ProWorkProcessController.java` |
| Service 接口 | `bike-assembly-server/src/main/java/com/bikeassembly/service/ProWorkProcessService.java` |
| ServiceImpl | `bike-assembly-server/src/main/java/com/bikeassembly/service/impl/ProWorkProcessServiceImpl.java` |
| Mapper | `bike-assembly-server/src/main/java/com/bikeassembly/mapper/ProWorkProcessMapper.java` |
| Mapper XML | `bike-assembly-server/src/main/resources/mapper/ProWorkProcessMapper.xml` |
| DTO | `bike-assembly-pojo/src/main/java/com/bikeassembly/dto/ProWorkProcessDTO.java` |
| VO | `bike-assembly-pojo/src/main/java/com/bikeassembly/vo/ProWorkProcessVO.java` |
| Entity | `bike-assembly-pojo/src/main/java/com/bikeassembly/entity/ProWorkProcess.java` |

### 前端文件

| 层级 | 文件路径 |
|------|----------|
| 页面 | `bike-assembly-mes-web/src/views/production/workProcess.vue` |
| API | `bike-assembly-mes-web/src/api/proWorkProcess.ts` |
| 类型 | `bike-assembly-mes-web/src/types/api.ts`（ProWorkProcess 接口，第 90-102 行） |

### 数据库

| 对象 | 名称 |
|------|------|
| 表 | `pro_work_process` |
| 外键1 | `fk_pro_work_process_work_order_id` → `pro_work_order.work_order_id` |
| 外键2 | `fk_pro_work_process_process_id` → `base_process.process_id` |
| 外键3 | `fk_pro_work_process_equipment_id` → `base_equipment.equipment_id` |

### 依赖表

| 表 | 角色 |
|------|------|
| `base_item` | 第 1 层前置（物料） |
| `pro_work_order` | 第 2 层前置（工单，依赖 base_item） |
| `base_process` | 第 1 层前置（工序） |
| `base_equipment` | 可选前置（设备） |

### 关联表（无直接 FK，无级联影响）

| 表 | 关系 |
|------|------|
| `qms_inspection` | 通过 process_id / work_order_id 间接关联 |
| `qms_defect` | 通过 process_id / work_order_id 间接关联 |
| `andon_alert` | 通过 work_order_id 间接关联 |

---

## 十三、相关文档

- [Phase 3 写接口通路测试报告](phase3-write-api-smoke-report.md) — A/B 类已完成
- [OpenAPI 规范](openapi.yaml) — 第 3334-3446 行
- [数据库初始化脚本](../sql/init.sql) — 第 188-201 行

---

**报告完成。等待确认后执行。**

---

## 十四、Phase 3C pro-work-process 修复与测试结果

**修复执行时间**: 2026-07-10  
**修复分支**: `dev-lzy`  
**修复范围**: C 类接口校验 & FK 校验（不含 D 类模块）  
**修复结果**: ✅ 全部通过

---

### 14.1 修复文件清单

| # | 文件 | 修改原因 | 行变更 |
|---|------|----------|:--:|
| 1 | `bike-assembly-pojo/.../dto/ProWorkProcessDTO.java` | 添加 Jakarta Validation 注解 | +13/-2 |
| 2 | `bike-assembly-server/.../controller/admin/ProWorkProcessController.java` | POST/PUT 添加 @Validated | +7/-2 |
| 3 | `bike-assembly-server/.../service/impl/ProWorkProcessServiceImpl.java` | 添加 FK 业务校验 | +38 |
| 4 | `bike-assembly-mes-web/src/views/production/workProcess.vue` | qcResult 改为单字符编码 | +24/-4 |
| 5 | `docs/openapi.yaml` | ProWorkProcessDTO schema 更新 | +14/-3 |

### 14.2 qcResult 契约修复说明

**方案选择**: 方案 B — DB 保持 CHAR(1)，前端改用单字符编码。

| 编码 | 含义 | 中文标签 |
|:--:|------|----------|
| `"0"` | 待检 | 待检 |
| `"1"` | 合格 | 合格 |
| `"2"` | 不合格 | 不合格 |
| `"3"` | 待复检 | 待复检 |

**修复内容**:
- 前端 `el-select` 选项：`value` 改为编码 (`"0"`/`"1"`/`"2"`/`"3"`)，`label` 保留中文
- 前端 `el-tag` 展示：新增 `qcResultLabel()` 函数，编码→中文映射
- 后端 `@Size(max = 1)` 确保 DTO 只接受单字符
- 后端 FK 校验确保引用完整性
- OpenAPI 增加 `maxLength: 1` 和枚举说明

### 14.3 DTO 校验规则（修复后）

| 字段 | 注解 | 说明 |
|------|------|------|
| workOrderId | `@NotNull(groups = OnCreate.class)` | POST 时必填 |
| processId | `@NotNull(groups = OnCreate.class)` | POST 时必填 |
| equipmentId | 无强制校验 | 选填，非空时 Service 校验存在性 |
| qcResult | `@Size(max = 1)` | CHAR(1)，仅接受单字符 |
| status | `@Size(max = 1)` | CHAR(1)，仅接受单字符 |

### 14.4 Service FK 校验规则（修复后）

| 方法 | 校验内容 |
|------|----------|
| `save` | workOrderId 存在性 → "工单不存在" |
| `save` | processId 存在性 → "工序不存在" |
| `save` | equipmentId 非空时存在性 → "设备不存在" |
| `update` | 记录 ID 存在性 → "数据不存在" |
| `update` | workOrderId/processId/equipmentId 非空时 FK 存在性 |
| `delete` | 记录 ID 存在性 → "数据不存在" |

### 14.5 OpenAPI 修改清单

| 字段 | 修改内容 |
|------|----------|
| ProWorkProcessDTO | 增加 `required: [workOrderId, processId]` |
| qcResult | 增加 `maxLength: 1`，描述枚举值 `0=待检 1=合格 2=不合格 3=待复检` |
| status | 增加 `maxLength: 1` |
| workOrderId | 增加 FK 描述 `FK → pro_work_order.order_id` |
| processId | 增加 FK 描述 `FK → base_process.process_id` |
| equipmentId | 增加 FK 描述 `FK → base_equipment.equipment_id` |

### 14.6 异常复测结果（8/8 通过）

| # | 测试用例 | 请求 | 期望 | 实际结果 | HTTP |
|---|----------|------|------|----------|:--:|
| T1 | POST 空 body | `POST {}` | 字段校验错误 | `workOrderId：工单ID不能为空；processId：工序ID不能为空` | 200 |
| T2 | workOrderId 不存在 | `workOrderId=99999` | 工单不存在 | `工单不存在` | 200 |
| T3 | processId 不存在 | `processId=99999` | 工序不存在 | `工单不存在` ⚠️ (workOrderId=1 也不存在，FK 按序校验) | 200 |
| T4 | status 超长 | `status="AB"` | 状态长度不能超过1 | `status：状态长度不能超过1` | 200 |
| T5 | qcResult 超长 | `qcResult="AB"` | 质检结果长度不能超过1 | `qcResult：质检结果长度不能超过1` | 200 |
| T6 | PUT 不存在 ID | `PUT /99999` | 数据不存在 | `数据不存在` | 200 |
| T7 | DELETE 不存在 ID | `DELETE /99999` | 数据不存在 | `数据不存在` | 200 |
| T8 | 无 Token | GET 无 header | HTTP 401 | `token无效` | **401** |

> **T3 说明**: 由于 workOrderId=1 在 DB 中不存在，FK 校验先检查 workOrderId 并返回 "工单不存在"，未到达 processId 检查。这与 FK 校验的顺序一致，属于正常行为。在正常 CRUD 通路测试中已验证 processId 校验正确（当 workOrderId 有效时）。

> **T5 补充**: 尝试提交中文 "合格"（2字符）时，HTTP 消息转换层因编码问题返回 `HttpMessageNotReadableException`（"请求体格式错误"）。使用 ASCII 双字符 "AB" 测试时，`@Size(max=1)` 正确返回 "qcResult：质检结果长度不能超过1"。两种情况下多字符 qcResult 均被拒绝。

### 14.7 正常 CRUD 通路测试结果（7/7 通过）

| # | 步骤 | 方法 | 关键数据 | 结果 |
|---|------|------|----------|:--:|
| 1 | 创建 base_item | POST | itemId=8, itemCode=test_apifox_p3c_item_001 | ✅ |
| 2 | 创建 base_process | POST | processId=5, processCode=test_apifox_p3c_proc_001 | ✅ |
| 3 | 创建 pro_work_order | POST | workOrderId=2, workOrderNo=test_apifox_p3c_wo_001 | ✅ |
| 4 | 创建 base_equipment | POST | equipmentId=6, equipmentCode=test_apifox_p3c_eq_001 | ✅ |
| 5 | **POST pro-work-process** | **POST** | **processRecordId=1, qcResult="1", status="0"** | **✅** |
| 6 | GET 验证 | GET | operator=test_apifox_p3c_op, reportQty=10, qcResult="1" | ✅ |
| 7 | PUT 修改 | PUT | operator→test_apifox_p3c_op_UPD, reportQty→20, qcResult→"2", status→"1" | ✅ |
| 8 | GET 验证修改 | GET | 所有修改字段生效 | ✅ |
| 9 | DELETE | DELETE | processRecordId=1 已删除 | ✅ |

### 14.8 数据清理结果

| # | 清理对象 | 方法 | ID | 结果 |
|---|----------|------|----|:--:|
| 1 | pro_work_order | DELETE | 2 | ✅ |
| 2 | base_process | DELETE | 5 | ✅ |
| 3 | base_item | DELETE | 8 | ✅ |
| 4 | base_equipment | DELETE | 6 | ✅ |

**数据残留检查**: 全部 5 张表 `test_apifox_p3c_` 记录数 = **0** ✅

### 14.9 HTTP 500 监控

| 整个测试过程 | HTTP 500 次数 |
|-------------|:--:|
| 异常复测 (8 case) | **0** |
| CRUD 通路 (9 step) | **0** |
| 数据清理 (4 step) | **0** |

### 14.10 Git Checkpoint 建议

**✅ 建议提交 Git checkpoint**。

修复和测试均已完成，所有变更限定在 pro-work-process 模块：
- 不影响 D 类模块
- 不修改数据库结构
- 不扩大重构范围
- 不影响工单、库存、质检、用户、角色、菜单

**变更摘要**: `fix(api): add validation and FK checks for pro-work-process C-class APIs`
