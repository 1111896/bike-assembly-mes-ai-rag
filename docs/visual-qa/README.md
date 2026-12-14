# 生产大屏视觉验收

截图由本地 Edge 浏览器生成，数据为模拟 MES 演示快照；截图不代表生产数据或真实地图服务状态。

| 截图 | 内容 |
| --- | --- |
| `production-screen-1920.png` | 1920×1080 桌面大屏：指标、图表、工位布局、安灯和工单队列 |
| `production-screen-fullscreen.png` | 浏览器全屏沉浸模式 |
| `production-screen-1366.png` | 1366×768 常规桌面尺寸 |
| `production-screen-mobile.png` | 390×844 窄屏布局 |
| `production-screen-map-selection.png` | 工位节点选择和生产单元筛选 |
| `production-screen-china-unconfigured.png` | 高德地图凭据未配置时的清晰回退状态 |

浏览器验收覆盖图表渲染、无水平溢出、WebSocket 状态、业务事件触发快照重查、地图视图切换、工位筛选和全屏进出。中国地图需要配置高德地图 Web Key 与部署端安全代理密钥后才能进行真实服务联调。
