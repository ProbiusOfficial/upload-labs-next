# 关卡总表（44 关）

> 2026-12-08：39 个非 Windows 关卡已迁入 Ktesis 六件套结构（`meta.yaml`、`statement.md`、十节 `writeup.md`、`docker/`、`src/`、`checks/`），目录仍保留在 `systems/<system>/levels/`，通过 `challenges/jeopardy/upload-labs-next/` 的相对软链接挂入工作区。状态列沿用迁移前的实测断言数；迁移后已复跑 01/02/03/06/08/09 六关。
>
> 2026-12-08 复核：01=23、02=18、03=17、06=17、08=29、41=25；单容器变体 09=15、11=30、12=31、13=37、14=27、15=18、19=26、37=50、43=64；29/36 改为 check→flag（29=54、36=47）。
>
> 2026-12-08 复核：39 个非 Windows 关卡逐题实跑并判定，39/39 通过；29/36 经各自 check 接口取 flag 后判对；43 使用 `arena-43-single:1` 单容器变体。迁移后 solve.sh 抽查 01=23、08=29、17A=53、41=25、37-single=50、29=54，均 0 失败。Windows 6 关未导入。
>
> 2026-12-07 用户决定：所有涉及 Windows 的关卡暂缓，包括语义模拟替代。暂缓关卡保留编号、研究材料与恢复入口，见 [windows-pause.md](windows-pause.md)；状态统一记为「暂缓（Windows，用户决定）」，不计完成。

| 关 | 系统 | 题目 | 栈 | 前端锚点 | 状态 |
|---|---|---|---|---|---|
| 01 | Folio CMS | 媒体库 | PHP 8.3 / Apache | WordPress 后台 | **已测试**（参考实现，23 项断言） |
| 02 | Folio CMS | 主题市场 | PHP / Apache | WordPress 后台 | **已测试**（18 项断言） |
| 03 | Folio CMS | 插件配置 | PHP / Apache | WordPress 后台 | **已测试**（17 项断言） |
| 04 | Pivot Portal | 文件名重命名 | Windows / IIS | IIS 管理器 | **暂缓（Windows，用户决定）** |
| 05 | Pivot Portal | 附件中心 | IIS / ASP.NET | 经典 ASP.NET 门户 | **暂缓（Windows，用户决定）** |
| 06 | Folio CMS | 素材秒传 | PHP / Apache | WordPress 后台 | **已测试**（17 项断言，迁移后复跑） |
| 07 | Folio CMS | 封面裁剪 | PHP / GD | WordPress 后台 | **已测试**（11 项断言） |
| 08 | Lantern Cloud | 配置导入 | Node.js | Parse Dashboard | **已测试**（29 项断言） |
| 09 | Folio CMS | 反馈表单 | PHP / Nginx | WordPress 后台 | **已测试**（15 项断言） |
| 10 | Lantern Cloud | 头像上传 | Node.js | Parse Dashboard | **已测试**（21 项断言） |
| 11 | Lantern Cloud | 文件托管 | Node.js / PHP 站点 | Parse Dashboard | **已测试**（30 项断言） |
| 12 | Lantern Cloud | 多文件上传 | Node.js / PHP 站点 | Parse Dashboard | **已测试**（31 项断言） |
| 13 | Lantern Cloud | 大文件分片 | Node.js / Nginx (njs) | Parse Dashboard | **已测试**（37 项断言） |
| 14 | Lantern Cloud | CDN 回源 | Node.js / Nginx | Parse Dashboard | **已测试**（30 项断言） |
| 15 | Folio CMS | 静态资源 | Apache / CGI | WordPress 后台 | **已测试**（21 项断言，真实 2.4.49 + 2.4.51 对照） |
| 16 | Loom Files | 归档下载 | Go (Windows) | Filebrowser | **暂缓（Windows，用户决定）** |
| 17A | Anvil Ops | 工单附件 | Java / Tomcat 9 | 致远 OA（A8 取证） | **已测试**（53 项断言） |
| 17B | Anvil Ops | 工单附件（已认证） | IIS / ASPX | VeraCore | **暂缓（Windows，用户决定）** |
| 18 | Anvil Ops | 批量导入 | Java / Tomcat 9 | 传输控制台（按 Cleo 语义自建） | **已测试**（58 项断言） |
| 19 | Folio CMS | 链接导入 | PHP / WordPress | WordPress 后台 | **已测试**（24 项断言） |
| 20 | Anvil Ops | 应用部署 | Java / Tomcat 9 | Tomcat Manager（实测 9.0.120） | **已测试**（81 项断言） |
| 21 | Anvil Ops | 自定义映射 | Java / Tomcat 9 | Tomcat Manager（实测 9.0.120） | **已测试**（80 项断言） |
| 22 | Anvil Ops | 会话与刷新 | Java / Tomcat 9 | Tomcat Manager（实测 9.0.120） | **已测试**（65 项断言） |
| 23 | Quire Docs | 批量导入 | Python | Outline | **已测试**（61 项断言） |
| 24 | Quire Docs | 备份恢复 | Python | Outline | **已测试**（49 项断言） |
| 25 | Folio CMS | 目录同步 | PHP / Python | WordPress 后台 | **已测试**（27 项断言，两段式 tar symlink） |
| 26 | Quire Docs | 格式转换包 | Python / patool | Outline | **已测试**（55 项断言） |
| 27 | Ingot Repo | 入库扫描 | Rust | Nexus | **已测试**（46 项断言） |
| 28 | Ingot Repo | 索引重建 | Rust | Nexus | **已测试**（56 项断言） |
| 29 | Quire Docs | 素材打包 | Python / tarfile | Outline | **已测试**（54 项断言，资源耗尽按特殊标准；check→flag） |
| 30 | Quire Docs | 文件列表 | Python / Flask | Outline | **已测试**（51 项断言） |
| 31 | Loom Files | 配置快照 | Go | Filebrowser | **已测试**（37 项断言） |
| 32 | Lantern Cloud | 元数据同步 | Node.js | Parse Dashboard | **已测试**（21 项断言） |
| 33 | Pivot Portal | 站点迁移 | IIS / ASP.NET | 经典 ASP.NET 门户 | **暂缓（Windows，用户决定）** |
| 34 | Pivot Portal | 供应商资质 | ASP.NET | 经典 ASP.NET 门户 | **暂缓（Windows，用户决定）** |
| 35 | Darkroom Studio | 滤镜模板 | Ruby / ImageMagick | 暗色图片工作台 | **已测试**（58 项断言） |
| 36 | Quire Docs | PDF 预览 | Python / Ghostscript | Outline | **已测试**（47 项断言，CVE 待复现，版本与沙箱已核实；check→flag） |
| 37 | Prism Delivery | 对外分享 | 多宿主 | WeTransfer 类分享页 | **已测试**（53 项断言，四宿主+对照） |
| 38 | Folio CMS | 断点续传 | PHP | WordPress 后台 | **已测试**（18 项断言） |
| 39 | Folio CMS | 版本更新 | PHP | WordPress 后台 | **已测试**（52 项断言，研究关） |
| 40 | Anvil Ops | 连接器管理 | Java / Tomcat 9 | Tomcat Manager（实测 9.0.120） | **已测试**（54 项断言） |
| 41 | Folio CMS | 缓存预热 | PHP / OPcache | WordPress 后台 | **已测试**（25 项断言） |
| 42 | Nightshift Agent | 定时任务 | Linux | Cronicle | **已测试**（51 项断言） |
| 43 | Arena | 综合考核 | 多组件 | 自建考核台 | **已测试**（64 项断言） |
| 44 | Lantern Cloud | 缩略图生成 | Node.js | Parse Dashboard | **已测试**（21 项断言） |

考点与机制只写在各自的 `writeup.md` 与 `statement.md` 的业务描述里，不进页面。

## 施工记录与恢复点

- 基线：`bash infra/test.sh` 跑过 01/02/03/06/07/09，共 6 关、失败 0；断言数分别为 23/18/17/13/11/15。
- 38 断点续传：`LAB_PORT=8138 bash systems/folio-cms/levels/38-resumable/checks/solve.sh`，18 项通过。机制是 upload_progress 先于业务代码写入会话文件；WP 明确声明不是 PHP2Shell 内存破坏复现。
- 15 静态资源：`LAB_PORT=8095 bash systems/folio-cms/levels/15-static-cgi/checks/solve.sh`，21 项通过。真实 `httpd:2.4.49` + PHP-FPM，`2.4.51` 对照容器在 18095；断言含 `/.%2e/` 穿越执行上传 CGI。
- 19 链接导入：`LAB_PORT=8119 bash systems/folio-cms/levels/19-link-import/checks/solve.sh`，24 项通过。Author 登录、合作图库 302、最终 `cover.php` 落盘执行；`18119` 为图库预览。
- 每关测试后执行 `docker compose -f <level>/compose.yaml down -v`，避免残留容器占用端口。
- 25 目录同步：`LAB_PORT=8125 bash systems/folio-cms/levels/25-directory-sync/checks/solve.sh`，27 项通过。PHP 页面 + Python 3.13 tarfile；两段式 symlink（`shared -> /var/www/html`，再写 `shared/uploads/shell.php`）。
- 41 缓存预热：`LAB_PORT=8141 bash systems/folio-cms/levels/41-opcache/checks/solve.sh`，25 项通过。PHP + OPcache file_cache；缓存目录在 Web 根内，预热 `private/admin.php` 后从 `.bin` 提取 flag；Apache `Require all denied` 阻止直接执行，不阻止编译。WP 已声明只读泄露、非字节码注入 RCE。
- 08 配置导入：`LAB_PORT=18108 bash systems/lantern-cloud/levels/08-config-import/checks/solve.sh`，29 项通过。Node 22 原生 `http` + `vm`；扩展名策略放行 `.xsd` 等 XML 派生类型，管理员审核器同源执行预览脚本并回传 `/admin/flag`。界面按 Parse Dashboard `alpha` 源码的 300px 蓝色侧栏/灰色表头/斑马纹表格自建，证据在 `docs/evidence/parse-dashboard.md`；WP 声明不是 Parse Server 源码复现，审核器不是完整浏览器。
- 32 元数据同步：`LAB_PORT=18132 bash systems/lantern-cloud/levels/32-metadata-sync/checks/solve.sh`，21 项通过。Node 22 自建 `merge` 只遍历自有键，但仍把 JSON 自有 `__proto__` 写入 `Object.prototype`；作业从配置原型链读取 `secret.cmd` 并 `exec`。WP 声明是 UTCTF Easy Mergers 场景改编，原题无文件上传。
- 10 头像上传：`LAB_PORT=18110 bash systems/lantern-cloud/levels/10-avatar-upload/checks/solve.sh`，21 项通过。MIME 精确匹配只认无参数值，`image/jpeg;charset=utf-8` 触发扩展名回退 `.html`；审核预览以管理员身份取回头像并执行脚本。WP 声明不是 Parse Server 复现。
- 44 缩略图生成：`LAB_PORT=18144 bash systems/lantern-cloud/levels/44-svg-thumb/checks/solve.sh`，21 项通过。SVG 缩略图解析器展开外部实体读 `/flag`，`?safe=1` 为不展开的负对照。WP 声明非 libxmljs/Grav 复现。
- 11 文件托管：`LAB_PORT=18111 LAB_EDGE_PORT=19111 bash systems/lantern-cloud/levels/11-file-hosting/checks/solve.sh`，30 项通过。入口网关按 Go `mime.ParseMediaType`/Coraza CVE-2026-114101（GHSA-3wr7-993q-jrff）语义只解码 UTF-8 的 `filename*`，入库按 RFC 5987 接受 `iso-8859-1`；发布到真实 PHP 8.3.35/Apache 分享站点后执行。两端日志用 `docker compose logs` 断言。
- 12 批量上传：`LAB_PORT=18112 LAB_EDGE_PORT=19112 bash systems/lantern-cloud/levels/12-multi-upload/checks/solve.sh`，31 项通过。面板用真实 `busboy@1.6.0`（重复 `filename` 取首），入库用真实 `@hapi/content@6.0.0`（取末，对应 CVE-2026-44974）；批次直接发布到 PHP 交付站点。两个依赖版本写进 `package.json`/`package-lock.json`。
- 11/12 共用 `systems/lantern-cloud/edge/` 的 PHP 8.3.35/Apache 站点镜像与命名卷 `sites`；站点容器只挂载站点卷，flag 只在站点容器内。
- 13 大文件分片：`LAB_PORT=18113 LAB_EDGE_PORT=19113 bash systems/lantern-cloud/levels/13-chunked-upload/checks/solve.sh`，37 项通过。真实 Nginx 1.31.8 + njs 0.9.9 作为分片网关（`js_content` + `r.subrequest`），Node 上传服务按 RFC 2046 解析引号 boundary；网关朴素正则把引号算进 boundary 导致 0 部件 fail-open，Node 切出 1 个部件并落盘 `probe.php`。测试用原始 socket 发送 `Transfer-Encoding: chunked`，两侧日志分别断言 `parts=0` / `parts=1`；合并首片名后由 PHP 8.3.35 站点执行。
- 14 CDN 回源：`LAB_PORT=18114 LAB_CDN_PORT=19214 LAB_STRICT_PORT=19314 bash systems/lantern-cloud/levels/14-cdn-origin/checks/solve.sh`，30 项通过。真实 Nginx `location /cdn` + `alias /srv/cache/`，`/cdn../private/flag` 目录拼接读边缘节点 flag；同镜像 `location ^~ /cdn/` 严格模式 404 对照；控制台源站副本按两段路由 404。命中计数用真实 `mirror` 子请求。
- 13/14 均声明为自建机制、无 CVE 锚点；14 的 `nginx:alpine` 实测 nginx/1.31.8，13 的 njs 实测 0.9.9。file_cache 写入在请求收尾，预热后立即列目录有竞态，测试用 0.5s 级轮询；`opcache.file_update_protection=2` 会跳过启动时新写的文件，入口脚本用 `touch -t` 回拨 mtime。
- 39 版本更新（研究关）：`LAB_PORT=18139 bash systems/folio-cms/levels/39-version-research/checks/solve.sh`，52 项通过。验收标准先落盘在关卡 `ACCEPTANCE.md`。材料为 php-src 8.5.11/8.5.12 真实源码与测试（字节数、SHA256 可回查），diff 保留上游 `@@` 行号；新增测试 `Zend/tests/oom_request_parsing.phpt` 由 php-cgi 驱动，FPM 的 `php_request_startup()==FAILURE` 分支两版字节一致（8.5.12 第 1838–1842 行返回 `FPM_EXIT_SOFTWARE`）。正确记录为 `test_sapi=cgi`、`target_sapi=fpm`、`verdict=source-only`，证据含 phpt 与 `fpm_main.c`，校验和为 phpt SHA256 前 12 位。8.5.11/8.5.12 镜像实测不可得（Docker Hub 与 daocloud 四个 tag 均 no），WP 明确声明不声称复现 CVE-2026-109618/109619。
- 17A 工单附件：`LAB_PORT=18217 bash systems/anvil-ops/levels/17A-ticket-attach/checks/solve.sh`，53 项通过。Java 17 + Tomcat 9，前端按 `docs/evidence/seeyon-oa-a8.md` 的 A8 工作台布局自建；未认证 `/seeyon/wpsAssistServlet` 让 `realFileType=office_jsp` 决定扩展名、`fileId=../webapps/ROOT/…` 决定落盘位置，JSP 执行读 `/flag`。WP 声明不是致远 A8 真实复现，CVE-2025-34040 只作语义依据。
- 18 批量导入：`LAB_PORT=18218 bash systems/anvil-ops/levels/18-batch-import/checks/solve.sh`，58 项通过。收件箱接收 ZIP 同步包，后台扫描作业按包内 `MANIFEST.TXT` 的 `script=` 执行随包脚本，结果写作业日志；`autorun` 策略默认开启，关闭后同一包只进人工队列。包体在 `/var/anvil/inbound`，HTTP 取不到（404）。WP 声明按 CVE-2024-55956 语义模拟，非 Cleo 复现。
- Anvil Ops 共享外壳在 `systems/anvil-ops/shell/`（`assets/anvil.css`、`assets/anvil.js`、`java/com/anvil/shell/Shell.java`）；各关 Dockerfile 以 `systems/anvil-ops` 为构建上下文，`javac` 编译外壳与关卡源码到 `webapps/ROOT/WEB-INF/classes`。17A/18 测后均已 `down -v`，无残留容器。
- Anvil Ops 恢复点与下一步见 `docs/progress-anvil.md`。
- 20 应用部署：`LAB_PORT=18220 bash systems/anvil-ops/levels/20-app-deploy/checks/solve.sh`，81 项通过。Tomcat 9 + 自建部署台（deploy.* servlet），应用表按容器目录实时生成；发布 = 把 WAR 放进 `webapps`，容器 autoDeploy（Host 扫描 1 秒）展开；停止/启动/重载/卸载通过移出/移回/删展开目录实现，卸载后 context 消失。发布路径由文件名按容器命名规则推导（`#`→`/`、`##`→版本），沙箱规则限定 `/sandbox/` 前缀。WP 声明不是 Tomcat Manager 本身、无 CVE 锚点。
- Tomcat Manager 取证：`docs/evidence/tomcat-manager.md` + `assets/tomcat-manager/`（原始 HTML、CSS、1280×1400 截图）。实测要点：`foo#bar.war`→`/foo/bar`；`foo##bar.war`→`/foo` 版本 `bar`；`foo2#..#bar.war` 被容器判非法忽略；`/foo` 与 `/foo/bar` 可并存且子 context 优先；无凭据 401、默认 RemoteCIDRValve 只放行 127.0.0.0/8、POST 需 CSRF nonce。
- Anvil Ops 剩余：21 自定义映射、22 会话管理、40 连接器（恢复点见 `docs/progress-anvil.md`）。
- 21 自定义映射：`LAB_PORT=18221 bash systems/anvil-ops/levels/21-custom-mapping/checks/solve.sh`，80 项通过。组件管理台把组件发布到 `/apps/`，发布前审计 ZIP 条目只拦 `.jsp/.jspx/.jspf`；组件自己的 `WEB-INF/web.xml` 把 `*.txt` 映射到 `org.apache.jasper.servlet.JspServlet` 后，被放行的 `.txt` 按页面执行读 `/flag`。负对照：同内容无映射时返回原文、含 `.jsp` 的包被审计拒绝且不落地。部署描述页把映射表（url-pattern → servlet 名 → servlet 类）渲染出来。
- 22 会话与刷新：`LAB_PORT=18222 bash systems/anvil-ops/levels/22-session-refresh/checks/solve.sh`，65 项通过。控制台的「刷新策略」把快照文件名、自动刷新、应用目录三项直接写到运行中的容器上下文；快照文件名只能在 `/var/anvil/snapshots` 内，应用目录却可以指到这个目录的上级，于是快照目录被当作应用部署；上传一个后缀 `.jar`、内容非 ZIP 的扩展包触发一次失败的刷新，会话快照留在磁盘上，`GET /snapshots/session.jsp` 把会话里的备注按页面编译执行读 `/flag`。负对照：未启用快照时刷新后会话丢失、自动刷新关闭时扩展包不触发刷新、应用目录未改时快照不可访问。
- 40 连接器管理：`LAB_PORT=18240 bash systems/anvil-ops/levels/40-connector-console/checks/solve.sh`，54 项通过。探针页面（`.jsp`，只校验后缀）被放进控制台探针目录并以内部请求执行一次，随后删除；页面用反射把 `FilterDef`/`FilterMap`/`ApplicationFilterConfig` 装进控制台上下文，过滤器在探针文件删除后仍拦截请求，`GET /manager/html?probe_ok=1` 返回 `/flag`；容器重启后过滤链回到内置项。负对照：非 jsp 探针 403 不落盘、普通探针不加过滤器、重启后取不到内容。
- 下一步：本人范围（Lantern 11–14、Folio 39）已完成并通过本轮复跑；其余系统按并行任务分工推进。

### 2026-12-08 单容器变体与 check→flag（#12 第二阶段）

- 9 个 singleContainer 变体全部建成并实测：09=15、11=30、12=31、13=37、14=27、15=18、19=26、37=50、43=64 项断言，均 PASS 0 FAIL，测后无容器/数据卷残留。目录为 `systems/<system>/levels/<NN>-<slug>-singleContainer/`，镜像名 `<system>-<NN>-single` 或 `platform-*`，端口 180xx。
- 37 单容器：四站点同容器四进程（8081–8084），`docker/gateway.py` 在 8080 按 `/print`、`/mail`、`/wiki`、`/lab` 前缀转发并剥前缀；页面链接与 POST 303 通过 `BASE_PATH` 加前缀。原 37-print-safe 对照按约定不携带。
- 43 单容器：原关四组件本就是同一 `arena.py` 进程内的逻辑分区；变体独立打包（`arena-43-single:1`、18043、独立卷/服务名），业务代码逐行复用。
- 29 素材打包：按用户决定改为 check→flag。`GET /api/check` 在存在 `status=failed`、`written_size>=64MB`、压缩比>=100 的作业时返回 `/flag` 内容，否则 403；题面注明判定方式。资源耗尽量化口径不变，断言 49→54。
- 36 PDF 预览：按用户决定改为 check→flag。`POST /api/sandbox-check` 以服务同款 `-dSAFER` 选项执行 `.ps` 样张，stdout/stderr 出现 `invalidfileaccess` 时返回 `/flag`，正常样张 403；CVE-2026-125396 仍标待复现。断言 43→47。
- 30/36 的 solve.sh 迁移后 `LEVEL_DIR` 仍指向 `checks/`，已修正为 `checks/..` 并复跑（30 待复跑，36 已 47 项通过）。
- 复跑命令：`LAB_PORT=18037 bash systems/prism-delivery/levels/37-outbound-share-singleContainer/checks/solve.sh`；`LAB_PORT=18043 bash systems/arena/levels/43-final-exam-singleContainer/checks/solve.sh`；`LAB_PORT=18329 bash systems/quire-docs/levels/29-asset-pack/checks/solve.sh`；`LAB_PORT=18336 bash systems/quire-docs/levels/36-pdf-preview/checks/solve.sh`。
