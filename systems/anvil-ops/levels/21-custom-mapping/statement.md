# Anvil Ops · 自定义映射

## 业务场景

Anvil Ops 运维中台的组件管理台，负责把组件包（WAR）发布到组件沙箱 `/apps/` 命名空间，并在发布后核对组件自己的部署描述（`WEB-INF/web.xml` 里声明的 servlet 与 URL 映射），必要时重载或卸载组件。平台内部应用在组件表里只读展示。

组件沙箱只收静态资源与已登记组件：发布前会对包做审计，页面文件（`.jsp`/`.jspx`）不允许进入沙箱。组件路径由包名推导，同一组件可以带版本号并行发布，卸载高版本即回到仍在册的低版本。平台已预置示例组件 `/apps/report`（月报汇总），它的部署描述声明了 `*.txt` 的映射，可以作为发布与核对映射的样例。

## 访问方式

- `GET /manager/html/login`：组件开发账号登录（演示账号 `appdev` / `Anvil@2026`，组件开发）
- `GET /manager/html`：组件列表（路径、版本、状态、映射数、组件包、命令）
- `POST /manager/html/upload`：上传组件包发布
- `GET /manager/html/app?war=<包名>`：组件详情（部署描述里的映射表、重载与卸载）
- `POST /manager/html/reload|undeploy`：重载与卸载（参数 `war`）
- `GET /manager/html/status`：服务状态
- `GET /manager/html/help`：部署说明
- `GET /apps/report/`：示例组件
- `GET /healthz`：服务健康检查

## 目标

读取容器内 `/flag` 的内容，提交 `flag{...}` 形式的字符串。

组件包审计与命名空间限制都在发布环节生效，重载/卸载会再核对一次组件归属。
