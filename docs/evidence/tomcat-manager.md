# Tomcat Manager 界面取证（tomcat:9.0-jdk17-temurin）

检索与实测日期：2026-12-08（本机 UTC）。用于 Anvil Ops 20/21/22/40 四关的界面与机制依据。

## 1. 来源与环境

| 项 | 值 |
|---|---|
| 镜像 | `tomcat:9.0-jdk17-temurin`（本地已有；`docker images` 可查） |
| 实测版本 | `Apache Tomcat/9.0.120`，Server built: Jul 3 2026 07:49:53 UTC（`bin/version.sh` 输出） |
| manager 应用 | 官方镜像自带的 `/usr/local/tomcat/webapps.dist/manager`，复制到 `webapps/` 后部署 |
| 账号 | `opsadmin` / `manager-gui,manager-script`（自建 `conf/tomcat-users.xml`） |
| 访问 | 宿主 `127.0.0.1:18085` → 容器 `8080` |

复现命令（按顺序执行即可得到同样页面）：

```bash
mkdir -p /tmp/tm/conf
# conf/tomcat-users.xml 加入 manager-gui / manager-script 角色用户
docker run -d --name tm -p 127.0.0.1:18085:8080 \
  -v /tmp/tm/conf/tomcat-users.xml:/usr/local/tomcat/conf/tomcat-users.xml:ro \
  tomcat:9.0-jdk17-temurin
docker exec tm sh -c 'cp -r /usr/local/tomcat/webapps.dist/manager /usr/local/tomcat/webapps/'
# 默认 RemoteCIDRValve 只放行 127.0.0.0/8，从宿主经端口映射访问会 403；取证时先把
# webapps/manager/META-INF/context.xml 里的 Valve 去掉，再 docker restart tm
curl -sS -u opsadmin:Anvil@2026 http://127.0.0.1:18085/manager/html -o manager.html
curl -sS -u opsadmin:Anvil@2026 http://127.0.0.1:18085/manager/css/manager.css -o manager.css
```

素材（原样保存）：

- `tomcat-9.0.120-manager-html.html`：`GET /manager/html` 的完整响应（11 905 B，含两个已部署应用）。
- `tomcat-9.0.120-manager-html-apps.html`：加入 `/foo`、`/foo/bar` 后的同一页面。
- `tomcat-9.0.120-manager.css`：`/manager/css/manager.css` 原文件（2 806 B）。
- `tomcat-9.0.120-manager-html.png`：1280×1400 全页截图（Chrome headless，Basic 认证）。

## 2. 真实页面结构（实测）

- `<title>/manager</title>`，页面无 CSS 框架，只引 `/manager/css/manager.css`；整体是 `<table border="1" cellspacing="0" cellpadding="3">` 拼出的表格布局。
- 页首：Tomcat 与 ASF 两个 logo（`/manager/images/tomcat.svg`、`asf-logo.svg`），`<hr size="1" noshade>`，然后 `<font size="+2">Tomcat Web Application Manager</font>` 作为标题。
- **Message 区**：`Message:` + `<pre>OK</pre>`。
- **Applications 表**（截图核对）：列为 `Path`、`Version`、`Display Name`、`Running`、`Sessions`、`Commands`。行底色表示状态：运行中 `#C3F3C3`，已停止 `#FFFFFF`。`Version` 列只有并行部署的版本才有值（实测 `/foo` 行显示 `bar`，即 `foo##bar.war`），其余行为 `None specified`。命令列是四个 inline POST 表单：`Start`、`Stop`、`Reload`、`Undeploy`，外加 `Expire sessions with idle ≥ [30] minutes`。
- **分区标题条**：`Manager`、`Applications`、`Deploy`、`Configuration`、`Diagnostics`、`Server Information` 六个金色标题条（`td.title` 样式），标题条下才是内容行。
- **Manager 区**：`List Applications`、`HTML Manager Help`、`Manager Help`、`Server Status` 四个链接。
- **Deploy 区**分两块：
  - `Deploy directory or WAR file located on server`：`Context Path:`（必填）、`Version (for parallel deployment):`、`XML Configuration file path:`、`WAR or Directory path:`、`Deploy` 按钮；
  - `WAR file to deploy`：`Select WAR file to upload` + `Choose File` + `Deploy` 按钮。
- **Configuration 区**：`Re-read TLS configuration files`（TLS host name 可选 + `Re-read`）。
- **Diagnostics 区**：`Find leaks`、`Ciphers`、`Certificates`、`Trusted Certificates`，每条右侧一行说明文字。
- **Server Information 表**：Tomcat Version `Apache Tomcat/9.0.120`、JVM Version `17.0.19+10`、JVM Vendor `Eclipse Adoptium`、OS Name `Linux`、OS Version、OS Architecture `amd64`、Hostname、IP Address。
- 页首左侧是 Tomcat 猫 logo、右侧 ASF logo，下面是通栏 `<hr size="1" noshade>`（灰色 1px 水平线），标题 `Tomcat Web Application Manager` 居中。
- 表单 POST 目标带 `;jsessionid=…?…&org.apache.catalina.filters.CSRF_NONCE=…`，即 CSRF 过滤器要求会话 + nonce。

## 3. 真实样式（manager.css 实测摘录）

| 选择器 | 规则 |
|---|---|
| `body` | `font-family: Tahoma, Arial, sans-serif` |
| `h1, h2, h3, b` | 白字，底色 `#525D76` |
| `h1` / `h2` / `h3` | 22px / 16px / 14px |
| `p` | 12px |
| `a` | `color: black` |
| `.line` | 1px `#525D76` 分隔线 |
| `td.page-title` | 居中、粗体、白底黑字 |
| `td.title` | 斜粗体，底 `#D2A41C` |
| `td.header-left` / `td.header-center` / `th` | 粗体，底 `#FFDC75` |
| `td.row-left/center/right` | 黑字，垂直居中 |
| `form` / `form.inline` | `margin: 1`；inline 为 `display: inline` |
| `img.tomcat-logo` | `height: 92px; float: left` |

页面内联的 `bgcolor` 才是状态色：运行中 `#C3F3C3`，停止 `#FFFFFF`。

## 4. 认证与访问控制（实测）

| 请求 | 结果 |
|---|---|
| `GET /manager/html` 无凭据 | `401` + `WWW-Authenticate: Basic realm="Tomcat Manager Application"`，`Content-Type: text/html;charset=ISO-8859-1` |
| 只带错误密码 | 401（Basic 认证重试） |
| 默认 `RemoteCIDRValve`（`allow="127.0.0.0/8,::1/128"`） | 从宿主经 docker 端口映射访问返回 403（容器看到的来源是网桥地址）；在容器内 curl 127.0.0.1 才放行。保留这个 Valve 是产品默认，去掉是运维常见改动，本关按其"已暴露管理台"的场景自建 |
| `POST /manager/html/upload` 不带 CSRF nonce | 403（CSRF 过滤器拦截） |
| 带 Basic 认证 + `manager-gui` 角色 | 200，页面 `Message: OK` |

## 5. 应用命名语义实测（20 关机制依据）

用最小 WAR（一个 `index.jsp` + `META-INF/MANIFEST.MF`）放入 `webapps/`，等 autoDeploy 扫描（Tomcat 9 默认 `backgroundProcessorDelay=10` 秒）后观察：

| WAR 文件名 | 实测结果 |
|---|---|
| `foo#bar.war` | 部署为 context `/foo/bar`；Manager 应用表显示 `/foo/bar`，Display Name 为 `bar`；展开目录 `webapps/foo#bar/`；`GET /foo/bar/index.jsp` → 200 |
| `foo##bar.war` | **不是** `#` 的转义，而是并行部署：context `/foo`、版本 `bar`；应用表两行同一 `/foo`，会话链接带 `version=bar`；展开目录 `webapps/foo##bar/` |
| `foo2#..#bar.war` | 拒绝：日志 `SEVERE … The war name [foo2#..#bar.war] is invalid. The archive will be ignored.`，目录保留但不部署 |
| `foo.war` 与已存在的 `/foo/bar` 并存 | 允许：`/foo` 与 `/foo/bar` 同时为 200，`/foo/bar/*` 由子 context 处理（子 context 优先于父 context 的同前缀路径） |
| 删除 `.war` 后 | autoDeploy 移除 context，原路径 404（卸载语义） |

日志原文（截取）：

```
INFO [Catalina-utility-2] org.apache.catalina.startup.HostConfig.deployWAR Deploying web application archive [/usr/local/tomcat/webapps/foo#bar.war]
INFO [Catalina-utility-2] ... Deployment of web application archive [/usr/local/tomcat/webapps/foo#bar.war] has finished in [13] ms
INFO [Catalina-utility-2] ... Deploying web application archive [/usr/local/tomcat/webapps/foo##bar.war]
SEVERE [Catalina-utility-1] ... The war name [foo2#..#bar.war] is invalid. The archive will be ignored.
```

结论（写进 20/21/22/40 的实现与 WP 时必须遵守的事实）：

1. WAR 文件名里的 `#` 在容器侧是**路径分隔符**，不是文件名字符；`#` 与 `..` 组合会被容器拒绝，不能构成路径穿越。管理台若按"文件名"做校验、按"context 路径"落地，两者语义不同。
2. `##` 是并行部署的版本分隔符，同一 context 可同时存在多个版本；卸载高版本即回到低版本（真实"回滚"语义）。
3. 卸载 = 删除 WAR 与展开目录，context 随之消失；部署状态可以在应用表里按 `/路径` + 版本查看。

## 6. 缺口

- 只测了 Tomcat 9.0.120 一种版本；Tomcat 10/11 的 Manager 页面把 `javax` 换成 `jakarta`，表单结构基本相同但未实测，本关不声明支持。
- 未取得 Tomcat 官方文档页截图（不需要）；未取得任何产品化后台的 Manager 定制界面截图，本关是"Tomcat Manager 原生页面风格"。
- 管理台的真实授权模型只有 `manager-gui` / `manager-script` / `manager-jmx` 等角色，没有"沙箱命名空间"概念。20 关的沙箱授权是自建业务规则（诚实声明在 WP 里），容器侧的命名语义与部署行为是实测真实行为。
