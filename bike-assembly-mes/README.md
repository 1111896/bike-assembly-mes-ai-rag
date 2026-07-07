# bike-assembly-mes

这是按你新版 `数据库设计.xlsx` 生成的 **苍穹外卖风格** 后端基础骨架。

## 项目结构

```text
bike-assembly-mes
├── bike-assembly-common      # 通用返回、异常、常量、上下文
├── bike-assembly-pojo        # entity / dto / vo
├── bike-assembly-server      # controller / service / mapper / config
├── sql
│   └── init.sql
└── docs
```

## 技术栈

- Spring Boot 3.3.5
- Java 17
- MyBatis-Plus
- MySQL
- Lombok
- Maven 多模块

## 和“苍穹外卖”类似的地方

```text
Controller -> Service -> Mapper
Result<T> 统一返回
DTO 接收请求参数
VO 返回前端数据
Entity 对应数据库表
Mapper XML 文件预留复杂 SQL
```

## 数据库

默认数据库名：

```text
bike_assembly_mes
```

先执行：

```sql
source sql/init.sql;
```

或者用 Navicat / DataGrip / IDEA Database 打开 `sql/init.sql` 全选执行。

## 修改数据库账号密码

打开：

```text
bike-assembly-server/src/main/resources/application-dev.yml
```

默认配置：

```yaml
username: root
password: 123456
```

如果你本地 MySQL 密码不是 `123456`，改成自己的。

## 启动项目

用 IDEA 打开项目根目录 `bike-assembly-mes`，等 Maven 加载完成后运行：

```text
bike-assembly-server/src/main/java/com/bikeassembly/BikeAssemblyMesApplication.java
```

## 测试接口

健康检查：

```text
GET http://localhost:8080/admin/health
```

示例业务接口：

```text
GET http://localhost:8080/admin/sys-user/list
GET http://localhost:8080/admin/sys-config/list
```

## 基础 CRUD 规则

每张表默认生成这些接口：

```text
GET    /admin/表名转短横线/list
GET    /admin/表名转短横线/{id}
POST   /admin/表名转短横线
PUT    /admin/表名转短横线/{id}
DELETE /admin/表名转短横线/{id}
```

例如：

```text
GET    /admin/sys-user/list
POST   /admin/base-item
PUT    /admin/sys-config/1
DELETE /admin/sys-config/1
```

## 表清单

- `sys_user`：系统管理 / 用户信息表
- `sys_role`：系统管理 / 角色表
- `sys_menu`：系统管理 / 菜单权限表
- `sys_oper_log`：系统管理 / 操作日志表
- `base_item`：基础数据 / 统一物料/产品表
- `base_work_unit`：基础数据 / 生产单元表
- `base_process`：基础数据 / 工序表
- `base_bom`：基础数据 / BOM主表
- `base_route`：基础数据 / 工艺路线主表
- `base_equipment`：基础数据 / 设备台账表
- `pro_work_order`：生产执行 / 单车工单表
- `pro_work_process`：生产执行 / 工序流转表
- `wms_location`：物料库存 / 仓储位置表
- `wms_inventory`：物料库存 / 库存表
- `wms_stock_doc`：物料库存 / 库存单据主表
- `qms_inspection_item`：质量管理 / 质检项标准表
- `qms_inspection`：质量管理 / 质检单表
- `qms_defect`：质量管理 / 不合格品表
- `eqm_maintenance`：设备管理 / 设备维护表
- `eqm_repair_order`：设备管理 / 设备维修工单表
- `andon_alert`：安灯管理 / 安灯告警表
- `saf_safety_event`：安全管理 / 安全事件表
- `saf_training`：安全管理 / 培训活动表
- `erp_sync_log`：ERP同步 / ERP同步日志表
- `sys_config`：系统配置 / 系统参数配置表

## 部分接口

- `GET http://localhost:8080/admin/sys-user/list`
- `GET http://localhost:8080/admin/sys-role/list`
- `GET http://localhost:8080/admin/sys-menu/list`
- `GET http://localhost:8080/admin/sys-oper-log/list`
- `GET http://localhost:8080/admin/base-item/list`
- `GET http://localhost:8080/admin/base-work-unit/list`
- `GET http://localhost:8080/admin/base-process/list`
- `GET http://localhost:8080/admin/base-bom/list`
- `GET http://localhost:8080/admin/base-route/list`
- `GET http://localhost:8080/admin/base-equipment/list`

## 注意

这个版本是基础骨架，方便你们先跑通数据库和接口，然后 push 到 Gitee。
登录认证、权限、分页查询、复杂业务校验、前端联调接口，可以后续在自己的 feature 分支上继续写。
