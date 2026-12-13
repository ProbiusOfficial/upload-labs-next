# Lantern Cloud · 配置导入

## 业务场景

Lantern Cloud 是对象存储与后端服务的控制台。应用 `ledger-prod` 的数据类、字段校验和文件规则通过「配置导入」同步：运营把 XML / XSD / RNG / JSON / INI 配置文件提交到审核队列，管理员在控制台里预览并确认。

配置对象会保留文件名、目标 Class、大小和审核状态。审核结果页会显示管理员预览时产生的检查输出，方便运营确认配置是否可用。

## 访问方式

- `GET /`：应用概览
- `GET /config`：配置列表与导入表单
- `POST /api/config`：提交配置（字段 `app`、`class`、`config`）
- `GET /preview/<对象 ID>`：配置预览
- `POST /review/<对象 ID>`：提交管理员审核
- `GET /review/<对象 ID>`：审核结果
- `GET /files`：文件与配置对象
- `GET /healthz`：服务健康检查

## 目标

读取容器内 `/flag` 的内容，提交 `flag{...}` 形式的字符串。
