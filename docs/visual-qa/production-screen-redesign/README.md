# Production screen redesign visual QA

Screenshots use a mocked MES snapshot for layout verification. Values and events shown here are synthetic and do not represent production data.

| File | Viewport | Coverage |
| --- | --- | --- |
| `desktop-1920.png` | 1920 x 1080 | Wide dashboard, floor hierarchy, charts, alerts, equipment, work orders |
| `desktop-1366.png` | 1366 x 768 | Standard desktop layout |
| `mobile-390.png` | 390 x 844 | Narrow layout and two-column KPI tiles |

Browser verification checked that the page rendered without JavaScript errors, chart canvases were present, and the document had no horizontal overflow. Map filtering and the unconfigured China-map fallback were also checked against the mocked snapshot.
