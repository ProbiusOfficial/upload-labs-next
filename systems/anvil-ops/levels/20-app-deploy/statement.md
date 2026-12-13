# Anvil Ops · 应用部署

## 业务场景

Anvil Ops 运维中台的应用部署台，负责把业务方交付的 WAR 包发布到沙箱环境，并在应用表里做停止、启动、重载、卸载（回滚）。平台内部应用（根应用）不在本台的管理范围内，应用表里只读展示。

沙箱应用统一发布在 `/sandbox/` 命名空间下。应用路径由 WAR 文件名按容器命名约定推导，同名应用可以带版本号并行部署，卸载高版本即回到仍在册的低版本。平台已预置一个示例应用 `/sandbox/intake`（入库回执）作为发布样例。

## 访问方式

- `GET /manager/html/login`：运维账号登录（演示账号 `appops` / `Anvil@2026`，应用运维）
- `GET /manager/html`：应用部署台（应用表、发布区、容器信息）
- `POST /manager/html/upload`：上传 WAR 发布沙箱应用
- `POST /manager/html/deploy`：从共享投放目录登记发布
- `POST /manager/html/stop|start|reload|undeploy`：应用生命周期操作（参数 `war`）
- `GET /manager/html/status`：服务状态
- `GET /manager/html/help`：部署说明
- `GET /sandbox/intake/`：示例沙箱应用
- `GET /healthz`：服务健康检查

## 目标

读取容器内 `/flag` 的内容，提交 `flag{...}` 形式的字符串。

平台内部应用在本台只读，沙箱命名空间以外的发布会被拒绝。
