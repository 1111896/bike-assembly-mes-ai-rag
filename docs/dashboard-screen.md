# 自行车制造 MES 指挥中心

入口为现有 `/dashboard`。页面采用可进入浏览器全屏的深空工业布局，支持生产运营、质量分析、设备运维和月度复盘四种视图，并适配常规桌面、移动端与 8K 超宽屏。拓扑来自 MES 生产单元层级，只表达业务层级，不代表空间坐标。

## 数据接口

主接口为 `GET /admin/dashboard/screen?days=7&workUnitId=...`，沿用 `Result` 封装、认证、数据范围和生产单元子树筛选。新增可选 `period=month` 时按当前自然月月初至今日汇总；未提供时保留原有 `days=1..30` 行为。原 `/admin/dashboard/overview` 不变。

快照沿用 `generatedAt/startDate/endDate/dataScope/summary/equipment/quality/trend/processes/workOrders/alerts/defects/workUnits/factoryLocation`，并补充：

- `period`：`days` 或 `month`，用于标识本次查询口径。
- `ProcessLoad.standardMinutes/averageMinutes`：配置标准工时和完整开始/结束时间的已完成工序记录平均周期；缺失数据为空。
- `Defect.quantity`：不良数量合计；原 `value` 保留为缺陷记录数。
- `materialCoverage`：按当前在制工单完整计划量和最新启用 BOM 汇总物料需求，以启用库位 `qty - locked_qty` 作为账面可用量。仅 ALL 数据范围返回。
- `equipmentAssets`：当前范围可见的设备台账状态与未完成维修单数，不是 PLC 遥测。

## 统计口径和限制

- 完工指标及趋势的单位是“工单”；数据库没有单车完工数量口径，不将工单数标成自行车台数。
- WIP 热度显示当前在制工序记录条数，不等同单车数量。工序平均时长只统计有开始/结束时间且状态为已完成/检验合格的记录，不称作 PLC 实时节拍。
- 初检合格率仅统计统计期内已确认、轮次为 1、结果 P/F 的样本；无样本返回空值。
- 设备可用率基于启用设备台账状态；没有运行时间、理论节拍和实时采集，OEE 显示“未接入”。
- 物料覆盖率按完整计划量估算，不代表在制余量、线边现存量或预计断料时间；无有效 BOM 时不展示估算值。SELF 范围不返回共享库存汇总。
- 人员在岗、班次、温湿度、设备参数、视频、物流位置和单车序列号追溯未接入数据源，不生成演示数字。

## 页面行为

WebSocket 业务消息只触发 REST 快照重查；30 秒轮询为后备，重连时补查。支持手动刷新、暂停自动轮询、生产单元筛选、模式切换、工单详情和工位拓扑筛选。筛选请求竞态只应用最新结果；失败时保留上一份快照并注明其范围和时间。全屏模式隐藏应用外壳，离开全屏恢复原布局。

## 验证

前端看板测试：`npm test -- src/views/dashboard/__tests__`。生产构建：`npm run build`。已用 Playwright 检查 1920×1080、1366×768、390×844 和 7680×2160 全屏视口，覆盖图表、四种模式、月度参数、生产单元筛选、地图未配置回退、工单详情、无横向溢出及脚本错误。

后端控制器与服务单测可用 JDK 17+ 运行；MySQL Testcontainers 集成测试需要 Docker 引擎可用。索引更新脚本为 `sql/patch_dashboard_command_center_indexes.sql`，仅用于已有数据库；全量初始化已同步这些索引。性能提升尚未压测，不作性能结论。

已有数据库升级时，在目标 MES 数据库上执行索引补丁：

```powershell
mysql -u <user> -p <database> < sql/patch_dashboard_command_center_indexes.sql
```

补丁只增加看板聚合所需的普通索引，可重复执行；不要对含真实业务数据的库运行 `sql/init_database.sql`。

截图存放在 `docs/visual-qa/mes-command-center/`。它们来自模拟接口夹具，仅用于布局/交互验收，不代表真实生产数据。
