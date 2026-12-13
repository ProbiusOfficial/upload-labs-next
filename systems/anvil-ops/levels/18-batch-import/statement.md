# Anvil Ops · 批量导入

## 业务场景

Anvil Ops 数据交换是单位与外部伙伴之间交换业务数据的传输控制台。伙伴把同步包推送到收件箱，控制台按包内作业清单解包并执行随包的导入作业，处理结果写入作业日志。运维在这里维护伙伴连接、查看作业队列、调整收件箱策略。

同步包是 ZIP，根目录放 `MANIFEST.TXT` 描述本次作业（作业名、伙伴、动作、随包脚本、记录数），数据文件放在 `data/` 下。可以用控制台里的示例包对照格式。

## 访问方式

- `GET /exchange/login`：运维账号登录（演示账号 `opsadmin` / `Anvil@2026`）
- `GET /exchange/console`：概览（伙伴连接、收件箱作业、待处理作业、自动作业状态）
- `GET|POST /exchange/partners`：伙伴连接列表与新增
- `GET /exchange/inbox`：收件箱与手动补送表单
- `POST /exchange/inbox/upload`：接收同步包（multipart，字段 `partner`、`file`，仅 ZIP）
- `GET /exchange/jobs`、`GET /exchange/jobs?id=<作业号>`：作业队列与作业详情（包内条目、处理日志）
- `GET|POST /exchange/settings`：收件箱策略（外来作业自动执行，产品默认开启）
- `GET /samples/sample-sync.zip`：示例同步包
- `GET /healthz`：服务健康检查

## 目标

读取容器内 `/flag` 的内容，提交 `flag{...}` 形式的字符串。

同步包由后台扫描作业按包内清单处理；控制台不提供包文件下载。
