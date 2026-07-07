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
- RabbitMQ (Spring AMQP)
- JWT (jjwt 0.11.5)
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

## 登录认证

### 登录接口

```text
POST /admin/user/login
```

请求示例：

```json
{ "username": "admin", "password": "123456" }
```

响应示例：

```json
{
  "code": 1,
  "msg": "success",
  "data": {
    "id": 1,
    "username": "admin",
    "nickname": "系统管理员",
    "roleId": 1,
    "token": "eyJhbGciOiJIUzI1NiJ9..."
  }
}
```

### 后续请求携带 token

请求头加上：

```text
token: eyJhbGciOiJIUzI1NiJ9...
```

所有 `/admin/**` 接口（除 login/logout/health 外）都需要携带有效 token。

### 退出接口

```text
POST /admin/user/logout
```

---

## 消息队列

### RabbitMQ 默认配置

| 配置项 | 默认值 |
|--------|--------|
| host | localhost |
| port | 5672 |
| username | guest |
| password | guest |
| virtual-host | / |

可通过环境变量覆盖：
- `RABBITMQ_HOST`
- `RABBITMQ_PORT`
- `RABBITMQ_USERNAME`
- `RABBITMQ_PASSWORD`
- `RABBITMQ_VHOST`

### 交换机

**DirectExchange**：`bike.mes.exchange`

### 队列和路由键

| 队列 | RoutingKey | 用途 |
|------|-----------|------|
| `bike.mes.work.order.queue` | `bike.mes.work.order` | 工单通知 |
| `bike.mes.inventory.queue` | `bike.mes.inventory` | 库存变更 |
| `bike.mes.quality.queue` | `bike.mes.quality` | 质检异常 |
| `bike.mes.equipment.queue` | `bike.mes.equipment` | 设备维修 |
| `bike.mes.andon.queue` | `bike.mes.andon` | 安灯告警 |

消息体为 JSON 格式，通过 `Jackson2JsonMessageConverter` 自动序列化/反序列化。

### 本地启动 RabbitMQ

```bash
docker run -d --name rabbitmq \
  -p 5672:5672 \
  -p 15672:15672 \
  rabbitmq:3-management
```

启动后访问管理界面：http://localhost:15672（guest/guest）。

### 测试消息发送

先登录获取 token：

```bash
curl -X POST http://localhost:8080/admin/user/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"123456"}'
```

用返回的 token 调用测试接口：

```bash
TOKEN="your-token-here"

# 发送测试消息
curl -X POST http://localhost:8080/admin/message-test/work-order -H "token:$TOKEN"
curl -X POST http://localhost:8080/admin/message-test/inventory  -H "token:$TOKEN"
curl -X POST http://localhost:8080/admin/message-test/quality    -H "token:$TOKEN"
curl -X POST http://localhost:8080/admin/message-test/equipment  -H "token:$TOKEN"
curl -X POST http://localhost:8080/admin/message-test/andon      -H "token:$TOKEN"
```

消费者收到消息后会在控制台打印日志。

### 注意

- 项目启动时如果 RabbitMQ 未运行，Spring AMQP 默认会尝试重连，不会导致启动失败。
- 但如果重连持续失败，启动可能被阻塞。建议先启动 RabbitMQ，再启动应用。

---

## 报表模块

### 报表查询接口

所有报表接口均在 `/admin/report` 下，需要登录 token。

| 接口 | 说明 |
|------|------|
| `GET /admin/report/work-order` | 生产工单报表 |
| `GET /admin/report/inventory` | 库存报表 |
| `GET /admin/report/quality` | 质量检验报表 |
| `GET /admin/report/equipment-repair` | 设备维修报表 |
| `GET /admin/report/andon` | 安灯告警报表 |

查询参数（全部可选，不传则不过滤）：

**工单报表**：`startTime`, `endTime`, `status`, `itemId`
**库存报表**：`itemId`, `locationId`, `itemType`
**质检报表**：`startTime`, `endTime`, `result`, `workOrderId`
**设备维修报表**：`startTime`, `endTime`, `equipmentId`, `status`
**安灯告警报表**：`startTime`, `endTime`, `alertType`, `level`, `status`

### 报表导出接口

| 接口 | 说明 |
|------|------|
| `GET /admin/report/work-order/export` | 导出工单报表 Excel |
| `GET /admin/report/inventory/export` | 导 出库存报表 Excel |
| `GET /admin/report/quality/export` | 导出质检报表 Excel |
| `GET /admin/report/equipment-repair/export` | 导出设备维修报表 Excel |
| `GET /admin/report/andon/export` | 导出安灯告警报表 Excel |

导出直接返回 `.xlsx` 文件，浏览器自动下载。

### 积木报表集成

项目预留了积木报表（JimuReport）集成接口：

```text
GET /admin/report/jimu/url
```

返回积木报表前端 URL，可用于 iframe 嵌入。

如需启用完整积木报表功能，需要：
1. 添加 `jimureport-spring-boot3-starter-fastjson2` 依赖
2. 配置积木报表数据库表
3. 配置积木报表 Maven 仓库

---

## 前端说明

### 技术栈

- Vue 3 + TypeScript + Vite
- Element Plus + Element Plus Icons
- Pinia + Vue Router
- Axios

### 启动前端

```bash
cd bike-assembly-mes-web
npm install
npm run dev
```

访问：http://localhost:5173

### 页面结构

| 路径 | 页面 | 说明 |
|------|------|------|
| `/login` | 登录页 | 无需登录即可访问 |
| `/dashboard` | 首页 | 数据统计概览 |
| `/system/user` | 用户管理 | CRUD 操作 |
| `/system/config` | 参数配置 | CRUD 操作 |
| `/base/item` | 物料管理 | CRUD 操作 |
| `/base/equipment` | 设备台账 | CRUD 操作 |
| `/production/work-order` | 工单管理 | CRUD 操作 |
| `/warehouse/inventory` | 库存管理 | CRUD 操作 |
| `/quality/inspection` | 质检单 | CRUD 操作 |
| `/report/work-order` | 生产工单报表 | 查询 + 导出 |
| `/report/inventory` | 库存报表 | 查询 + 导出 |
| `/report/quality` | 质量检验报表 | 查询 + 导出 |
| `/report/equipment-repair` | 设备维修报表 | 查询 + 导出 |
| `/report/andon` | 安灯告警报表 | 查询 + 导出 |

### 接口封装

请求头 `token` 自动从 localStorage 携带，401 自动跳转登录页。

导出接口使用 `responseType: 'blob'`，前端从响应流下载文件。
