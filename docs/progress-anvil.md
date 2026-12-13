# Anvil Ops 施工恢复点（六关）

更新：2026-12-08（本机 UTC）。范围：17A、18、20、21、22、40；17B（VeraCore IIS/ASPX）按用户决定暂缓，不做语义模拟。**六关全部完成并测试。**

## 已完成并测试

| 关 | 目录 | 端口 | 镜像 | 断言 | 机制（只写在本文件与 WP） |
|---|---|---|---|---|---|
| 17A 工单附件（未认证） | `systems/anvil-ops/levels/17A-ticket-attach/` | 18217 | `upload-labs-next/anvil-17a:1` | 53 | 未认证 `/seeyon/wpsAssistServlet`：`realFileType` 决定扩展名、`fileId` 决定落盘路径，写入 `webapps/ROOT` 后 JSP 执行 |
| 18 批量导入 | `systems/anvil-ops/levels/18-batch-import/` | 18218 | `upload-labs-next/anvil-18:1` | 58 | 收件箱接收 ZIP，后台扫描作业按包内 `MANIFEST.TXT` 的 `script=` 执行随包脚本，结果从作业日志读回；`autorun` 默认开启 |
| 20 应用部署 | `systems/anvil-ops/levels/20-app-deploy/` | 18220 | `upload-labs-next/anvil-20:1` | 81 | 部署台把 WAR 放进 `webapps`，容器 autoDeploy（Host 扫描 1 秒）展开；文件名按容器规则推导路径（`#`→`/`、`##`→版本），沙箱限定 `/sandbox/` |
| 21 自定义映射 | `systems/anvil-ops/levels/21-custom-mapping/` | 18221 | `upload-labs-next/anvil-21:1` | 80 | 包审计只拦页面扩展名；组件 `web.xml` 把 `*.txt` 映射到 Jasper 的 `JspServlet` 后被放行的文件按页面执行 |
| 22 会话与刷新 | `systems/anvil-ops/levels/22-session-refresh/` | 18222 | `upload-labs-next/anvil-22:1` | 65 | 刷新策略三项（快照文件名 / 自动刷新 / 应用目录）直接写到运行中的 `StandardManager`/`StandardContext`/`Host`；应用目录指到快照目录上级后快照目录被当应用部署；非 ZIP 的 `.jar` 扩展包让刷新失败，`snapshots/session.jsp` 留存并按页面执行 |
| 40 连接器管理 | `systems/anvil-ops/levels/40-connector-console/` | 18240 | `upload-labs-next/anvil-40:1` | 54 | 探针页面（`.jsp` 只查后缀）放进控制台探针目录并以内部请求执行一次后删除；页面反射把 `FilterDef`/`FilterMap`/`ApplicationFilterConfig` 装进控制台上下文，过滤器在文件删除后仍生效，重启后消失 |

## 测试命令（复制即可复跑）

```bash
# 在仓库根目录执行
LAB_PORT=18217 bash systems/anvil-ops/levels/17A-ticket-attach/checks/solve.sh
LAB_PORT=18218 bash systems/anvil-ops/levels/18-batch-import/checks/solve.sh
LAB_PORT=18220 bash systems/anvil-ops/levels/20-app-deploy/checks/solve.sh
LAB_PORT=18221 bash systems/anvil-ops/levels/21-custom-mapping/checks/solve.sh
LAB_PORT=18222 bash systems/anvil-ops/levels/22-session-refresh/checks/solve.sh
LAB_PORT=18240 bash systems/anvil-ops/levels/40-connector-console/checks/solve.sh

# 每个 solve.sh 结束都会 docker compose down -v 并断言无残留容器
```

六关在 2026-12-08 复跑均为 0 失败：17A 53、18 58、20 81、21 80、22 65、40 54。`docker ps -a` 无 anvil 容器。

## 取证文档

| 文档 | 内容 |
|---|---|
| `docs/evidence/seeyon-oa-a8.md` | 17A：CVE-2025-34040 原始记录、A8 界面缺口与近似色值 |
| `docs/evidence/tomcat-manager.md` | 20/21/22/40 页面锚点：实测 Tomcat 9.0.120 Manager 页面、命名语义（`#`→`/`、`##`→版本）、401/CSRF |
| `docs/evidence/anvil-session.md` | 22：`StandardManager` 快照写入/读回删除、运行期 `setPathname`/`setReloadable`/`setAppBase`、失败 reload 才留存快照、序列化文件被当 JSP 执行 |
| `docs/evidence/anvil-filter.md` | 40：同 context 与跨 context 的 `filterConfigs` 注入、宿主 context 卸载后仍驻留、重启后消失、JSP 删除后仍可被请求 |

## 共享外壳（六关复用）

- `systems/anvil-ops/shell/assets/anvil.css`、`anvil.js`：OA 形态（17A/18）。
- `systems/anvil-ops/shell/assets/manager.css`：Tomcat Manager 形态（20/21/22/40）。
- `systems/anvil-ops/shell/java/com/anvil/shell/Shell.java`：`page(...)`、`loginPage(...)`、`card(...)`、`badge(...)`、`quick(...)`、`esc(...)`。
- 构建模式：Dockerfile 以 `systems/anvil-ops` 为上下文，`COPY shell/ /src/shell/` + `COPY levels/<关>/app/ /src/app/`，`javac -cp "$CATALINA_HOME/lib/*"` 输出到 `webapps/ROOT/WEB-INF/classes`；`app/web/` 覆盖 `webapps/ROOT`。
- 每关自带 `EncodingFilter`（`req.setCharacterEncoding("UTF-8")`）。
- 每关的 Host 都加 `backgroundProcessorDelay="1"`；22/40 依赖它让部署/刷新/清理在探测窗口内完成。
- compose 统一 `127.0.0.1:${LAB_PORT:-182xx}:8080`、`mem_limit 768m`、`no-new-privileges`。

## 已知坑

- `docker compose build` 的构建上下文是 `systems/anvil-ops`，Dockerfile 里的 `COPY` 路径必须以系统目录为根（`shell/`、`levels/xx/`）。
- 附件与包体必须落在 Web 根之外（`/opt/anvil/attachments`、`/var/anvil/inbound`）。
- 22：`StandardManager` 在 reload 成功时会读回并删除快照文件，**只有 reload 失败**（`WEB-INF/lib` 里放非法 jar）时快照才留存；`Host.setAppBase` 运行期生效，不需要重启；快照文件里的 `<% ... %>` 会被 Jasper 当脚本编译。
- 22/40 的 POST 表单要真的是 `<form>`：只写 `<input type=submit>` 不包 form，浏览器点击不会提交（截图时才暴露）。
- 40：把过滤器装进**别的** context 时，来源 context 一旦停止，类加载器被关闭，过滤器再解析任何新类都会抛 `NoClassDefFoundError`（连 `StringBuilder` 都不行）。所以本关把过滤器装在控制台自己的 context 里，探针页面用一次性随机文件名且不回显。
- 40：JSP 文件删除后的一段时间内 `GET /probes/<name>.jsp` 仍 200（Jasper 复用 work 下已编译的 wrapper），所以探针文件名必须随机且不展示。
- 传 JSP payload 给 curl 时用 `--data-urlencode name@文件`；把 payload 直接写在命令行里会被 quoting 吃掉引号（本轮踩过，属性里只剩 `Paths.get(/flag)`）。
- 22 的探针式断言要拿登录态：`code()` 不带 cookie，用 `code_auth()`，否则刷新后一律 302。
- 截图：`/tmp/shot/anvil.mjs` 的 `BASE`/`USER_NAME` 必须按关卡传（22/40 都是 `appdev`），否则会截到登录页。
- 文件权限：写文件后 `chmod 644`，脚本 `755`（宿主 umask 077）。
