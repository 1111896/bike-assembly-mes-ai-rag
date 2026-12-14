# 生产大屏配置

生产大屏继续使用 `/admin/dashboard/screen` 的授权快照与现有 WebSocket 通知。工位布局由 `base_work_unit` 层级和快照中的工位聚合计数生成；WebSocket 事件触发合并后的快照刷新，不直接作为指标数据。

## 厂区点位

在系统“参数配置”中新增并启用以下普通配置项。坐标使用高德地图 GCJ-02 坐标系；缺少任一项、配置禁用或坐标超出经纬度范围时，大屏不绘制厂区标记。

| 配置键 | 配置值示例 | 配置名称 |
| --- | --- | --- |
| `mes.factory.name` | `示范装配厂` | 厂区名称 |
| `mes.factory.latitude` | `31.2304` | 厂区纬度 |
| `mes.factory.longitude` | `121.4737` | 厂区经度 |

示例值仅用于格式说明，不表示项目实际厂址。点位代表整个厂区，生产统计不按中国省级行政区分摊。

## 中国地图服务

中国地图视图使用高德地图 JavaScript API。将启用域名限制的 Web Key 放入本地前端 `bike-assembly-mes-web/.env.local`，或放入 Compose 使用的仓库根目录 `.env`。本地开发可用 dev-only 安全码；生产安全密钥仅放在 Nginx 容器环境变量中，不要编入静态前端：

```dotenv
VITE_AMAP_KEY=<高德 Web Key>
VITE_AMAP_DEV_SECURITY_CODE=<仅本地开发使用的安全码>
```

Docker 构建时 `VITE_AMAP_KEY` 作为前端 build arg；生产环境 `AMAP_SECURITY_JS_CODE` 由 Nginx 同源 `/_AMapService` 代理附加。修改 Web Key 后需重新构建镜像；修改 Nginx 安全密钥后需重启 Web 容器。厂区经纬度须采用 GCJ-02 坐标系。未配置地图凭据时中国地图视图显示配置状态，车间工位图不依赖地图服务并继续可用。
