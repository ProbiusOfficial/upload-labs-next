# 实施前证据台账

检索日期：2026-12-07。原始附件保存在 [PLAN](../reference/PLAN.md) 和 [研究报告](../reference/文件上传漏洞进化史研究报告.md)。本台账记录的是**可回访证据**，并不意味着靶场已经运行或漏洞已复现。页面名 Folio、Lantern、Pivot、Anvil、Quire、Loom、Ingot 等均为题目虚构品牌；不能据此声称已找到品牌源码或截图。

## 等级与复核办法

- **O**：对应产品的官方可读源码、官方页面图或 CVE 原始记录已回访；不同证据类型分别注明。**O/CVE 不能充当 O/界面**。
- **W**：附件提供的原始赛题题解链接，正文/源码在本轮未完整独立取证；未取到赛事官方源码或比赛截图。下文“题解含源码”仅沿用附件描述，不代表本轮逐行核验。使用原题交互作借鉴，不冒充厂商页面。
- **D**：只有用户附件或文献链接，具体页面/源码未独立核实。色值、布局均属于待验证设计提案。
- **S**：自建机制，无对应产品源码；应标“自建模拟”。
- 访问记录：GitHub API、CVE 官方 JSON 用 curl 获取 HTTP 200；网页抓取器在本轮返回 SCRAPE_TIMEOUT / EXTRACT_FAILED，因此单纯出现在原报告中的链接不写“已核实图片”。每次正式实施须保存目标 tag/commit、截图原始 URL、访问日期和截图；当前默认分支会变更，不等于脆弱版本。

## 应用族、源码和图片入口

| 族 / 对应关 | 已回访来源与版本 | 可查看图片 | 显示和业务锚点 | 状态 / 缺口 |
|---|---|---|---|---|
| Folio CMS：01–03、06、09、19、25、38、41 | [upload-labs 源码](https://github.com/c0ny1/upload-labs)；README 记录 PHP 5.2.17、Windows、Apache 模块模式，原靶场 20 关。19 对应 [WordPress 源码](https://github.com/WordPress/WordPress)、[插件记录](https://cveawg.mitre.org/api/cve/CVE-2025-12171) | [upload-labs 首页](https://github.com/c0ny1/upload-labs/blob/master/doc/index.jpg)、[Pass 页面](https://github.com/c0ny1/upload-labs/blob/master/doc/pass.jpg)（README 列出的真实靶场截图）；WordPress 媒体库截图待补 | CMS 应有文章、媒体库、主题、插件、反馈、媒体处理状态。WordPress 插件同步应在文章/内容订阅中呈现，不应只换主题色。原靶场截图仅说明教学原型，不能称为 Folio 品牌。 | O/代码，O/原型图；Folio 无真实源码或官方图，须明写“自建 CMS” |
| Folio CMS：39（研究关） | php-src [php-8.5.11](https://github.com/php/php-src/tree/php-8.5.11) / [php-8.5.12](https://github.com/php/php-src/tree/php-8.5.12)；[GHSA-w8hw-w9fx-j79w](https://github.com/php/php-src/security/advisories/GHSA-w8hw-w9fx-j79w)（CVE-2026-109618）、[GHSA-6wmf-4rv5-p3rp](https://github.com/php/php-src/security/advisories/GHSA-6wmf-4rv5-p3rp)（CVE-2026-109619） | 无产品截图；Folio 为自建后台 | 版本清单、diff 查看、测试原文、接口对照、评估记录；材料为真实源码/测试，含字节数与 SHA256；8.5.11/8.5.12 镜像实测不可得（Docker Hub 与 daocloud 四个 tag 均 no），页面只呈现源码级材料 | O/源码+公告；运行未复现；页面按 Folio 自建后台，不称 WordPress 截图 |
| Pivot Portal：04–05、33 | [HITCON 原始题解](https://cyku.tw/ctf-hitcon-2018-why-so-serials)、[Windows/IIS 语义参考](https://hello-ctf.com/hc-skill/web/windows) | 无已验证的 HITCON 原题截图；Windows 文件管理类页面图待补 | IIS/ASP.NET 站点迁移、附件列表、配置导入、Windows 风格管理页；ASP.NET ViewState 页与 SSI 交互相连 | W/D；04/05 自建，不能声称是 HITCON 原题截图 |
| Lantern Cloud：08、10–14、32、44 | [Parse Server 官方源码](https://github.com/parse-community/parse-server)、[Parse Dashboard 官方源码](https://github.com/parse-community/parse-dashboard)；08/10 官方 [CVE 记录](https://cveawg.mitre.org/api/cve/CVE-2026-32728)，受影响 <8.6.41、<9.6.0-alpha.15；32 [UTCTF 题解](https://ribombalt.github.io/ctf-writeup/2024/04/02/UTCTF2024) | Dashboard README 的 [官方仓库头图](https://user-images.githubusercontent.com/5673677/138276825-9b430df8-b1f6-41d7-af32-4852a8fbc143.png) **只是横幅，不能作后台截图**；实际 Dashboard 截图未找到 | Parse 管理台的数据浏览器、对象列、文件对象、用户角色和控制台导航。11–14 只是 WAF/代理/自建场景，不能叫 Parse 漏洞；44 是自建 XML 解析配置，不能叫 Parse 官方漏洞 | O/源码，D/界面；44 的 libxmljs noent 实例未找到对应 CVE |
| Anvil Java：17A、18、20–22、40 | 17A [致远 OA 官方网站](https://www.seeyon.com/)仅为**2026 营销站，非 A8 后台**；[CVE-2025-34040](https://cveawg.mitre.org/api/cve/CVE-2025-34040)。18 [Cleo CVE-2024-55956](https://cveawg.mitre.org/api/cve/CVE-2024-55956)；20–22、40 [Tomcat 官方源码](https://github.com/apache/tomcat)和 [DesperateCat 题解](http://hackerqwq.github.io/2023/02/23/Despercate-Cat-带来的Tomcat利用思路/) | 致远官网资源 [官方徽标](https://www.seeyon.com/Public/Home/index2026/images/common/logo-2.svg)，**不是 OA 界面**；A8 工单/协同页、Cleo 操作台图仍待取得 | 17A 必须有协同工作台、待办/发起流程、附件与审批流，且未登录入口可达；18 必须呈现 Cleo 类传输任务/同步配置/autorun 状态，不能做 OA 工单；20–22 是 Tomcat Manager/应用部署，40 是容器连接器管理 | 17A CVE O、界面 D、专有源码不可得；18/20–22/40 多处仅机制/题解，实测未做 |
| VeraCore：17B | [官方 CVE 原始记录](https://cveawg.mitre.org/api/cve/CVE-2024-57968)，影响 <2024.4.2.1，已认证使用 upload.aspx | 暂无可核实产品后台截图 | 订单履约/仓储管理的客户、订单、出库、附件表格；Windows IIS/ASPX。必须登录，禁止沿用 17A Java OA | O/CVE、D/界面和专有源码；真实镜像未找到 |
| Quire Docs：23–24、26、29–30、36 | [Snyk Zip Slip](https://security.snyk.io/research/zip-slip-vulnerability)、[justCTF 笔记](https://sechub.in/view/2569427)、[n00bz 原题解含源码](https://vhxuu.xyz/blog/n00bz24/file-sharing-portal)、[Ghostscript 官方源码](https://github.com/ArtifexSoftware/ghostpdl) | 无 Quire 产品图，属于虚构文档系统；原题图片尚待核验 | 文档列表、上传版本、备份恢复、转换作业、预览与下载；PDF 预览明确是转换队列，不是“上传即执行” | W/S；36 CVE 有记录，但脆弱镜像、样本和真实触发未验证 |
| Loom Files：16、31 | [justCTF 2022 GoBucket 题解含代码](https://sechub.in/view/2569427)、[VNCTF 2023 题解](https://c1oudfl0w0.github.io/blog/2023/02/26/VNCTF2023) | 无官方原题截图 | 桶列表、对象目录、配置快照与恢复；16 的 Windows 路径语义在 Windows Go 实测前不算复现 | W；16 与 CVE-2022-29804 不是同一漏洞 |
| Ingot Repo：27–28 | [tokio-tar CVE](https://cveawg.mitre.org/api/cve/CVE-2025-62518) <0.5.6；[tar-rs CVE](https://cveawg.mitre.org/api/cve/CVE-2026-33055) <0.4.45；[GlacierCTF 题解](https://kore.one/?p=895) | 无原题或厂商真实界面图 | 包仓库/制品页：项目、版本、提交者、扫描状态、索引重建、下载日志；不能与文档站共用外壳 | O/CVE、W/赛题、D/界面 |
| Telerik 供应商资质：34 | [两条 CVE](https://cveawg.mitre.org/api/cve/CVE-2026-13182) / [13181](https://cveawg.mitre.org/api/cve/CVE-2026-13181)，Telerik UI for ASP.NET AJAX <2026.2.708 | 未取得官方控件截图 | .NET 供应商登记、资质表单、RadAsyncUpload 文件条目及状态 | O/CVE、D/界面；非默认密钥和 oracle 实测缺失 |
| Darkroom Studio：35 | [Rails Active Storage CVE](https://cveawg.mitre.org/api/cve/CVE-2026-122006)、[Rails 源码](https://github.com/rails/rails)，影响 activestorage <8.0.5.2 或 8.1–<8.1.4.1 | 无已验证 Rails 图像业务截图 | 摄影作品、滤镜预设、附件处理/缩略图状态；原漏洞条件是 Active Storage + mini_magick + ImageMagick 策略，不可仅放 Ruby 上传框 | O/源码+CVE、D/图；脆弱处理链尚未跑 |
| Prism Delivery：37 | [Upload2Shell 研究原文](https://pwn.ai/upload2shell)、[Ghostscript CVE](https://cveawg.mitre.org/api/cve/CVE-2026-125396)、[WordPress CVE](https://cveawg.mitre.org/api/cve/CVE-2026-65640) | CUPS/Roundcube/MediaWiki/Gradio 四个原始界面截图均待补 | 四个独立宿主入口，打印任务、邮件附件、Wiki 文件页、模型文件预览各有流程；共享底层 GS 测试矩阵但界面不能合并 | O/CVE、研究者 W、自建组合 S；不能声称 19 条路径都已复现 |
| Nightshift Agent：42；Arena：43 | [systemd timer 官方手册](https://www.freedesktop.org/software/systemd/man/latest/systemd.timer.html)、[cron 手册](https://man7.org/linux/man-pages/man5/crontab.5.html)；43 分别引用 11/27/35/36/40 来源 | 无真实应用截图（设计任务）；须明确自建 | 42 是主机任务控制台，43 是多系统工单/制品/转换/服务健康综合场景 | S，生命周期/容器权限测试未做 |

## 更正与风险（所有重要机制仅写入 docs/WriteUp）

1. **18：附件写 CVE-2024-5596 少一位。** [该编号](https://cveawg.mitre.org/api/cve/CVE-2024-5596) 属 WordPress ARMember；Cleo autorun 应引用 [CVE-2024-55956](https://cveawg.mitre.org/api/cve/CVE-2024-55956)，<5.8.0.24。Cleo [50623](https://cveawg.mitre.org/api/cve/CVE-2024-50623) 是前置文件读写，不能混为同一修复。
2. **44：CVE-2026-11112 属 Chrome Chromoting，而非 SVG/Grav。** [CVE-2026-56701](https://cveawg.mitre.org/api/cve/CVE-2026-56701) 属 Grav 的 SVG XXE，且机制描述为 PHP simplexml_load_string；不能当 Node libxmljs noent 现成 PoC。44 应标“自建 XML 解析机制”，逐条验证真实 libxmljs 版本和实体展开配置。
3. **07：PolyShell [CVE-2026-48356](https://cveawg.mitre.org/api/cve/CVE-2026-48356) 对应 Adobe Commerce 购物车自定义选项 base64 file_info 和 getimagesizefromstring，官方 CVE 还写需用户交互；附件“GD 重绘后仍可执行”未找到与该 CVE 同一因果的证据。应改为商城商品定制图片/购物车，不称 GD 重绘复现。
4. **08/10：Parse CVE-2026-32728 是存储型 XSS。** 增加 XML 派生类型缺口和 MIME 参数两种条件；要有管理员同源预览才构成链路，Node.js 本身不会执行 PHP。
5. **11/12：** Coraza <3.8.1 [CVE-2026-114101](https://cveawg.mitre.org/api/cve/CVE-2026-114101) 解析 filename* charset；@hapi/content <6.0.2 [CVE-2026-44974](https://cveawg.mitre.org/api/cve/CVE-2026-44974) 重复参数取末值。**已实施**：11 按 Coraza 语义固定入口检查 + PHP 8.3 站点执行，30 项断言；12 用真实 `busboy@1.6.0`（取首）与 `@hapi/content@6.0.0`（取末）组合，31 项断言。两端解析行为由 `solve.sh` 日志断言与 WP 实测记录，不声称运行了 Coraza 本体。
6. **34：** 两项 Telerik 官方 CVE 的影响范围是 2010.1.309–<2026.2.708；非默认密钥及 127000 次请求来自二手报告，需单独可复现基线和查询预算。
7. **36：** [CVE-2026-125396](https://cveawg.mitre.org/api/cve/CVE-2026-125396) 官方描述 Ghostscript <10.08.0；没有真实漏洞样本、受影响二进制构建和沙箱实测前仅写“待复现”。
8. **38/39：** [109618](https://cveawg.mitre.org/api/cve/CVE-2026-109618)、[109619](https://cveawg.mitre.org/api/cve/CVE-2026-109619) 有 CVE 原始记录。39 已按研究关实施：官方 GHSA 与 php-src 8.5.11/8.5.12 源码、`Zend/tests/oom_request_parsing.phpt` 已回访并记录字节数/SHA256；结论限于「FPM 请求启动路径未被新增 CGI 测试覆盖，仅源码分析」，证据链见关卡 WP。8.5.11/8.5.12 镜像实测不可得，禁止已复现/可利用承诺。
9. **04/05：** Windows IIS 与 PHP %00 截断属于不同运行时，%00 只放历史注脚；Windows 专属语义必须在 Windows/IIS 测试，Linux 文件名兼容器不得冒充。
10. **29：** 原计划把“255 字节长路径截断”归于 Python tarfile，缺具体版本与代码证据；压缩比资源耗尽与长路径异常分开验收，不把后者当已证实的 Python 标准行为。
11. **可用镜像状态：** 已确认 [upload-labs 原项目 Docker 说明](https://github.com/c0ny1/upload-labs/blob/master/README.md)；其余专有 OA/VeraCore/Cleo/Telerik 未找到合法可访问的脆弱镜像；开源库的 git tag/npm/crates.io 包来源可定位，但下载、哈希、构建、容器运行和真实复现**均未执行**。版本锁定与 SBOM 必须由实现阶段记录。

图片使用规则：原报告的文章链接不是图片；必须明确图片 URL、原作者、访问日、是否实际显示应用界面。未找到图时以已核验源码中的导航和字段设计**自建界面**，并在源状态写缺失；不得画“真实截图”的假图。
