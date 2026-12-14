# MES command center visual QA

These screenshots use mocked API fixtures for layout checks. The values and events are synthetic and do not represent production data or a live factory.

| File | Viewport | Check |
| --- | --- | --- |
| `desktop-1920.png` | 1920 x 1080 | Dashboard panels, charts and real-data labels |
| `desktop-1366.png` | 1366 x 768 | Standard desktop composition |
| `mobile-390.png` | 390 x 844 | Narrow-screen navigation, KPI grid and stacked sections |
| `ultrawide-8k.png` | 7680 x 2160 | Fullscreen ultrawide layout |

Playwright verified chart canvases, no page-level horizontal overflow, no JavaScript errors, month mode request, quality mode, production-unit filtering, map-service fallback, fullscreen and work-order details. The backend MySQL Testcontainers integration suite could not start because Docker Desktop's Linux engine was unavailable during this run.
