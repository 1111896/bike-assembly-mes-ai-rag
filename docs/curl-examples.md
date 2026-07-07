# Curl examples

## Health

```bash
curl http://localhost:8080/admin/health
```

## List users

```bash
curl http://localhost:8080/admin/sys-user/list
```

## List config

```bash
curl http://localhost:8080/admin/sys-config/list
```

## Create config

```bash
curl -X POST http://localhost:8080/admin/sys-config \
  -H "Content-Type: application/json" \
  -d '{"configKey":"demo.key","configValue":"demo value","configName":"演示配置","configType":"demo","status":"0"}'
```
