# upload-labs-next · 计划

三部分：前言 · 研究报告 · 关卡列表（44 关）。

---

## 一、前言

长期以来，安全教学领域对文件上传漏洞的认知和训练，仍高度依赖以早期 PHP 环境为核心的传统靶场。
这类靶场在特定的历史阶段起到了极佳的启蒙作用，但其设计逻辑大多停留在前端校验、MIME 伪造、后缀黑白名单绕过、`%00` 截断、`.htaccess`/`.user.ini` 配置覆盖以及二次渲染等应用层表层技巧上，核心思路始终围绕“如何绕过过滤并直接落地一个可执行脚本”。
然而，近年来无论是在真实攻防对抗还是 CTF 赛题中，文件上传漏洞的形态已经发生了巨大的变化。
随着应用层基础防御的普遍加固，攻击面正持续向架构深处下沉，利用方式也由单点绕过演变为多层级协同的复合型威胁：
在中间件与运行时环境层面，编码路径穿越、语言标准库在路径规范化上的语义差异，以及容器生命周期与部署特性频频成为新的突破口；在组件与业务链条层面，围绕压缩包解压的攻击（如软链接跨目录读写、Polyglot 多态文件构造以及归档头解析器的语义分歧）逐渐常态化，上传点更常常作为入口与反序列化、模板注入（SSTI）或原型链污染形成跨漏洞联动；
在防御对抗层面，WAF 与后端服务器之间在字符集解码、重复参数取值、文件名规范化顺序上的细微差池，已成为绕过安全边界的关键；
而更前沿的威胁甚至已经彻底脱离了“上传恶意脚本”的传统范畴，转而通过合法格式的文件直接击穿下游图像处理库与文档转换组件（如 Ghostscript 沙箱逃逸、ImageMagick 策略绕过），乃至触发语言运行时本身的内存安全漏洞，并在后渗透阶段以无文件内存马的形式实现持久化驻留。
面对上述从应用表层向底层依赖、解析器差异与运行时机制的全面演进，仍停留在旧式 PHP 绕过范式的传统靶场，已难以还原现代 Web 架构下全链路、多组件的真实风险。
upload-labs-next的目的是消除“上传即传马”的惯性思维，将近年来面对的新问题系统性地纳入练习体系，希望这个靶场能帮到你。

---

## 二、研究报告

`../文件上传漏洞进化史研究报告.md`（同仓根目录，40 KB，含证据分级与参考来源）。

内容主线：2006–2026 攻击面持续下沉——应用层校验 → 中间件解析 → 配置与容器语义 → 组件链（归档 / 解析器差异）→ WAF 解析 → 应用端点大规模在野 → 语言运行时与上游组件 → 无文件内存马。附 CTF 题型与现实漏洞的对应关系、来源状态与不确定性说明。

每个关卡都应能回溯到报告中的一节；报告正文不复制进本文件，避免两份不一致。

---

## 三、关卡列表

> 「考点与机制」是剧透，只供设计与 writeup 使用，不进题面。

| 编号 | 题面 | 栈 | 年代 | 考点与机制 | 来源 / 参考 |
|---|---|---|---|---|---|
| 01 | Folio CMS / 媒体库 | PHP / Apache | 2019 | 前端 JS 拦扩展名，服务端只校验 Content-Type，改包即过 | upload-labs Pass-01 / 02（对照组） |
| 02 | Folio CMS / 主题市场 | PHP / Apache | 2018 | 黑名单漏 `.phtml`/`.php5`/`.shtml`，SSI `#include` 读配置 | HITCON CTF 2018 · Why so Serials?（入口段） |
| 03 | Folio CMS / 插件配置 | PHP / Apache | 2019 | 上传 `.htaccess` / `.user.ini` 改写同目录解析规则 | upload-labs Pass-04 / 05 |
| 04 | Pivot Portal / 文件名重命名 | Windows / IIS | 2006 | 尾点、尾空格、大小写规范化；`%00` 仅作历史注脚（PHP < 5.3.4） | NTFS + IIS 命名语义（自建） |
| 05 | Pivot Portal / 附件中心 | IIS / ASP.NET | 2010 | 分号截断 `x.asp;.jpg`、`::$DATA` 数据流、尾点被吃 | IIS 解析特性（自建） |
| 06 | Folio CMS / 素材秒传 | PHP / Apache | 2019 | 落盘 → 校验 → 删除之间的竞争窗口，并发抢执行 | upload-labs Pass-17 |
| 07 | Folio CMS / 封面裁剪 | PHP / GD | 2026 | GD 重绘后仍可执行，或 `getimagesizefromstring` 前缀校验 + base64 polyglot | Magento PolyShell · CVE-2026-48356 |
| 08 | Lantern Cloud / 配置导入 | Node.js | 2026 | 黑名单漏 XML 衍生后缀，返回时按 XML 渲染；管理员预览时脚本执行，读 `/admin/flag` 写回 | Parse Server · CVE-2026-32728（CWE-79 存储型 XSS） |
| 09 | Folio CMS / 反馈表单 | PHP / Nginx | 2026 | WAF 未规范化尾随空格，后端 `trim()` 后还原为脚本名（因果方向已按原文更正） | OWASP CRS · CVE-2026-33691 |
| 10 | Lantern Cloud / 头像上传 | Node.js | 2026 | `Content-Type: image/jpeg;charset=utf-8` 参数未剥离 → 扩展名/黑名单比对失效 | Parse Server · CVE-2026-32728（同 patch 的第二半） |
| 11 | Lantern Cloud / 文件托管 | Node.js / WAF | 2026 | `filename*=iso-8859-1''shell.php`：WAF 跳过非 UTF-8，后端正常解码 | Coraza · CVE-2026-114101（CVSS 4.0，定级已降为进阶） |
| 12 | Lantern Cloud / 多文件上传 | Node.js | 2026 | 重复 `filename`：前置校验取首个，后端解析取末个 | @hapi/content · CVE-2026-44974 |
| 13 | Lantern Cloud / 大文件分片 | Node.js / Nginx | 2023 | multipart boundary 畸形 + chunked，两边切出不同 part | 自建（无 CVE 锚点） |
| 14 | Lantern Cloud / CDN 回源 | Node.js / Nginx | 2019 | `location` 按静态规则放行，后端路由再判一次 | 自建 |
| 15 | Folio CMS / 静态资源 | Apache / CGI | 2021 | `/.%2e/` 单层编码穿越 + `mod_cgi` 直接执行 | CVE-2021-41773 / CVE-2021-42013 |
| 16 | Loom Files / 归档下载 | Go | 2022 | 反斜杠在 HTTP 路由与 `filepath.Join` 之间语义不一致，逃出存储目录 | justCTF 2022 · GoBucket（CVE-2022-29804 仅注脚） |
| 17 | Anvil Ops / 工单附件 | Java | 2025 | `fileId` / `realFileType` 客户端可控，写入非预期可访问目录。**拆 A/B 两问**：A 未认证（34040）、B 已认证（57968） | 致远 OA · CVE-2025-34040；VeraCore · CVE-2024-57968 |
| 18 | Anvil Ops / 批量导入 | Java | 2024 | 文件落进 autorun 目录即被后台读取评估，HTTP 不可达 | Cleo · CVE-2024-5596（50623 的补丁绕过，非轮询） |
| 19 | Folio CMS / 链接导入 | PHP / WordPress | 2025 | 服务端取回无类型校验；白名单可被 302 重定向绕过打内网 | CVE-2025-12171（需 Author 权限 + 站点白名单） |
| 20 | Anvil Ops / 应用部署 | Tomcat / Nginx | 2019 | war 文件名决定 context path（`foo#bar.war` → `/foo/bar`），部署即执行 | Tomcat Context 命名规则（原「`#`+`..` 穿越」说法已删） |
| 21 | Anvil Ops / 自定义映射 | Tomcat | 2019 | 覆盖 `web.xml` 把任意后缀映射到 `JspServlet`；或注册 `ContextListener` 部署即触发 | Tomcat 部署描述符（自建） |
| 22 | Anvil Ops / 会话管理 | Tomcat | 2022 | `reloadable=true` + EL 改 `appBase`/`pathname` → reload 时 Session 序列化写盘成 jsp | RWCTF 4th · DesperateCat |
| 23 | Quire Docs / 批量导入 | Python | 2018 | Zip Slip：条目名带 `../`，覆盖应用代码或定时任务 | Snyk · Zip Slip（2018） |
| 24 | Quire Docs / 备份恢复 | Python | 2023 | `zip -y` 保留 symlink，下载/打包时解引用读 `.env` | CyberSpace 2024 · Zip Zone；TFCCTF 2025 · SLIPPY（**赛事归属未独立核实**） |
| 25 | Folio CMS / 目录同步 | PHP / Python | 2025 | Tar symlink 两段式：第一包建链指向 Web 根，第二包穿链写 | 长城杯 2025 · EZ_upload |
| 26 | Quire Docs / 格式转换包 | Python / patool | 2022 | `is_zipfile()` 为真、`patool` 按 tar 解；构造双格式合法文件保留 symlink | justCTF 2022 · Symple Unzipper |
| 27 | Ingot Repo / 入库扫描 | Rust / GNU tar | 2025 | 外层 `tar -tvzf` 按 ustar `size=0` 放过，内层 tokio-tar 读 PAX `size=1024` 走私 | TARmageddon · CVE-2025-62518；GlacierCTF 2025 · Repo Viewer Revenge |
| 28 | Ingot Repo / 索引重建 | Rust tar-rs | 2026 | 反向：基头 `size` 非零时整段跳过 PAX 扩展头 | tar-rs · CVE-2026-33055 |
| 29 | Quire Docs / 素材打包 | Python / tarfile | 2024 | 高压缩比资源耗尽；超长路径 255 字节截断落到非预期目录 | 自建（报告未单列） |
| 30 | Quire Docs / 文件列表 | Python / Flask | 2024 | 解压出的文件名拼进 `render_template_string()`；进阶需借 `request.args` 绕关键词 | n00bzCTF 2024 · file sharing portal；GHCTF 2025 · upload SSTI! |
| 31 | Loom Files / 配置快照 | Go | 2023 | 覆盖 `user.gob` → 业务 `gob.Decode` → 越权/执行 | VNCTF 2023 |
| 32 | Lantern Cloud / 元数据同步 | Node.js | 2024 | 元数据 JSON 深层合并污染 `__proto__` → `secret.cmd` → `child_process` | UTCTF 2024 · Easy Mergers（场景改编：原题无文件上传） |
| 33 | Pivot Portal / 站点迁移 | IIS / ASP.NET | 2018 | `.shtml` → SSI 读 `web.config` → `validationKey` → ysoserial.net 签 ViewState | HITCON CTF 2018 · Why so Serials?（全链） |
| 34 | Pivot Portal / 供应商资质 | ASP.NET | 2026 | AES-CBC 无 MAC → padding oracle → 伪造 `UploadResult` → `AssemblyInstaller` 加载 DLL | Telerik · CVE-2026-13182 / 13181（需非默认 `ConfigurationEncryptionKey`） |
| 35 | Darkroom Studio / 滤镜模板 | Ruby / ImageMagick | 2026 | SVG 触发未限制的 ImageMagick 功能（MSL coder / 文件委托 / 伪协议）读写任意文件 | Rails Active Storage · CVE-2026-122006（原文未点名 MSL） |
| 36 | Quire Docs / PDF 预览 | Python / Ghostscript | 2026 | Type 1 字体加载器 UAF → `path_control_active=0` → `%pipe%` 执行 | Upload2Shell · CVE-2026-125396（< 10.08.0） |
| 37 | Prism Delivery / 对外分享 | 多宿主 | 2026 | 同一份文件打 CUPS / Roundcube / MediaWiki / Gradio，四种下场 | Upload2Shell · 19 条应用路径；WP Core · CVE-2026-65640 |
| 38 | Folio CMS / 断点续传 | PHP | 2026 | 业务代码拒绝一切上传，但 `session.upload_progress` 在用户代码前就跑完 | PHP2Shell · CVE-2026-109618 / 109619（8.5.11） |
| 39 | Folio CMS / 版本更新 | PHP | 2026 | **研究关**：对比 8.5.11 → 8.5.12 diff，找出未被覆盖的分支。原「`var_destroy` UAF / handler mismatch」两句查无来源，已删 | PHP 8.5.12 ChangeLog（无公开分析，不给 hint） |
| 40 | Anvil Ops / 连接器 | Tomcat / Java | 2022 | 上传目录每分钟清理且禁读静态文件；`ServletContext` 动态注册 Filter 内存马驻留 | 内存马实战分析（FreeBuf） |
| 41 | Folio CMS / 缓存预热 | PHP / OPcache | 2020 | Web 目录只读，但 `opcache.file_cache` 可写 → 投放预编译字节码，无源码持久化 | OPcache 文件缓存机制（自建） |
| 42 | Nightshift Agent / 定时任务 | Linux | 2020 | 无 webshell 落点：cron、systemd unit、日志注入三种驻留 | 后渗透持久化（自建） |
| 43 | Arena / 综合考核 | 多组件 | 2026 | 四检查点串联：解析分裂（WAF）→ 归档走私（PAX）→ 下游触发（GS/IM）→ 内存驻留 | 自建（组合前四阶段） |
| 44 | Lantern Cloud / 缩略图生成 | Node.js | 2026 | SVG 是图片也是 XML；服务端取尺寸时 `libxmljs` 开了 `noent:true`，实体展开读 `/flag` | libxmljs `noent` 陷阱（AWS 检测器条目）；同型 Grav CVE-2026-56701、CVE-2026-11112 |
