# 应用系统与前端锚点

> 2026-12-07 用户决定：涉及 Windows 的关卡暂缓，包括语义模拟替代。暂缓场景：04、05、16、17B、33、34；详见 `docs/windows-pause.md`。本文件保留其锚点与研究材料，恢复时继续使用。

44 个关卡归入 11 个应用系统。同一系统共享一套前端与业务流程；每个关卡只替换业务模块。

字段说明：**证据** 为「已取 / 部分 / 待取」。按公约第 1 条，证据为「待取」的系统不得开始写页面。

## 1. Folio CMS — 内容管理系统

- 关卡：01 媒体库、02 主题市场、03 插件配置、06 素材秒传、07 封面裁剪、09 反馈表单、15 静态资源、19 链接导入、25 目录同步、38 断点续传、39 版本更新、41 缓存预热（12 关）
- 栈：PHP 8.3 / Apache 2.4（个别关叠加 Nginx、GD、OPcache）
- 前端锚点：WordPress 6.x 后台（`wp-admin`）
- 证据：**已取**，见 `docs/evidence/wordpress-admin.md`（menu.php、common.css、media-new.php、buttons.css，含配色频次表）
- 视觉要点：顶部管理条 32px #1d2327；左侧菜单 160px #1d2327，当前项 #2271b1；内容区 #f0f0f1，卡片 #fff + 1px #c3c4c7；主按钮 #3858e9；正文 13px 系统 UI 字体
- 业务模型：站点仪表盘 → 媒体库（网格/列表、上传、批量删除）→ 主题（安装、启用、市场）→ 插件（安装、配置、编辑）→ 用户/设置。每关从这条主干截取一段
- 容器基座：`docker.m.daocloud.io/library/php:8.3.35-apache`（本地已有）

## 2. Lantern Cloud — 对象存储与 CDN 控制台

- 关卡：08 配置导入、10 头像上传、11 文件托管、12 多文件上传、13 大文件分片、14 CDN 回源、32 元数据同步、44 缩略图生成（8 关）
- 栈：Node.js（Express/Nest 风格）/ Nginx；11/12 的「站点运行时」另用真实 `php:8.3.35-apache` 容器（`systems/lantern-cloud/edge/`），应用本身仍是 Node.js
- 前端锚点：Parse Dashboard（`parse-community/parse-dashboard`，开源控制台）
- 证据：**源码已取，后台截图缺**，见 `docs/evidence/parse-dashboard.md`（`alpha` 分支 Sidebar/Dashboard/TableView SCSS：300px 蓝色侧栏 #0c5582、48px 头部、表头 #66637a、斑马纹 #fdfafb/#f4f5f7）。没有取得可核实的后台截图，页面按源码布局与色值自建，不称截图复刻。
- 视觉要点（待核对）：深色侧栏 + 顶部应用切换；数据浏览表格；CRUD 右侧抽屉；等宽字体展示对象 ID
- 业务模型：应用列表 → 存储桶 → 文件浏览器（上传、分片、CDN 地址、缩略图）→ 设置（CORS、回源、元数据）。每关对应其中一个动作
- 容器基座：`node:22-alpine`（本地已有）

## 3. Pivot Portal — 政企门户（Windows 栈）

- 关卡：04 文件名重命名、05 附件中心、33 站点迁移、34 供应商资质（4 关）。**2026-12-08 用户决定：全部暂缓（Windows），不实施真实环境或语义模拟。**
- **状态：04/05/33/34 全部暂缓（Windows，用户决定），不做语义模拟版。** 恢复入口见 `docs/windows-pause.md`。
- 栈：Windows / IIS / ASP.NET WebForms
- 前端锚点：IIS 管理器（管理端）+ 经典 ASP.NET 门户（业务端）
- 证据：**待取**。取证路径：微软官方文档中的 IIS 管理器截图、ASP.NET WebForms 模板页结构；IIS 10 命名语义依据 NTFS 文档
- 已知硬约束：本机是 Linux，**无法运行 Windows 容器**。四关的页面按 IIS 语义模拟实现（尾点/尾空格/分号/::$DATA 的处理顺序在应用层等价复刻），WP 必须声明「按 IIS 命名语义模拟，非真实 IIS 容器」
- 容器基座：`debian:bookworm-slim` + 模拟层（或 ASP.NET Core on Linux，仅作 HTTP 层，不冒充 IIS）

## 4. Anvil Ops — 协同办公 OA

- 关卡：17 工单附件（A 未认证 / B 已认证）、18 批量导入、20 应用部署、21 自定义映射、22 会话管理、40 连接器（6 关，17 拆两问）。**17B 为 IIS/ASPX，2026-12-08 用户决定暂缓；17A 仍按 Java 致远 OA 方向保留。**
- **17B 状态：暂缓（Windows，用户决定）**。17B 是 VeraCore 的 IIS/ASPX 场景，不得复用 17A 的 Java 致远 OA 实现；恢复入口见 `docs/windows-pause.md`。17A、18、20–22、40 继续按非 Windows 栈实施。
- 栈：Java / Tomcat 9
- 前端锚点：致远 OA（A8）协同办公后台
- 证据：**部分已取（2026-12-07）**，见 `docs/evidence/seeyon-oa-a8.md`：CVE-2025-34040 原始记录已回访；A8 真实界面 2 张（578×336 营销页内嵌：网页版工作台、组织模型管理），另有移动端 2 张与公文流转示意图 1 张。**没有全分辨率官方后台截图、没有登录页、没有产品源码**，色值为缩放图取样近似值。布局事实：顶部深色模块条 `#32323A` + 快捷动作条 `#F7FAFF` + 灰底 `#E7EAF3` 白卡片 + 表头 `#C5DBF0`；管理页为图标竖条 + 树形导航 + 工具栏（新建/修改/删除）+ 字段表
- 视觉要点（按证据第 3–4 节实现）：深色模块条 + 浅色快捷动作条 + 浅灰工作区白卡片 + 表头浅蓝；管理页为图标竖条 + 树形导航 + 工具栏
- 业务模型：登录 → 工作台（待办/已办/通知）→ 新建协同（课题/部门/审批人/附件）→ 提交审批 → 已办结 → 公文归档。上传出现在「新建协同附件」「批量导入」「应用部署」
- **22/40 机制取证**：22 见 `docs/evidence/anvil-session.md`（`StandardManager` 快照写入/读回删除、运行期 `setPathname`/`setReloadable`/`setAppBase`、reload 失败才留存、序列化文件被当 JSP 编译执行）；40 见 `docs/evidence/anvil-filter.md`（`filterConfigs` 注入、宿主 context 卸载后仍驻留、重启后消失）。两关都是自建控制台，机制在 Tomcat 9.0.120 上实测，不称产品漏洞复现。
- 容器基座：`docker.m.daocloud.io/library/tomcat:9.0-jdk17-temurin`（本地已有）
- **20–22/40 的前端锚点：Tomcat Manager 原生页面**，证据 `docs/evidence/tomcat-manager.md`（2026-12-08 实测 Tomcat 9.0.120）：Tahoma/Arial、标题白字 `#525D76`、表头 `#FFDC75`、运行中行 `#C3F3C3`、停止行 `#FFFFFF`；应用表列 Path/Display Name/Running/Sessions/Commands，命令列为 Stop/Reload/Undeploy/Expire 四个 inline POST 表单。**实测命名语义**：WAR 名 `foo#bar` → context `/foo/bar`；`foo##bar` → `/foo` 的并行版本 `bar`；`foo2#..#bar` 被容器判为非法并忽略（`#` 不是穿越手段）。

## 5. Quire Docs — 文档与知识库

- 关卡：23 批量导入、24 备份恢复、26 格式转换包、29 素材打包、30 文件列表、36 PDF 预览（6 关）
- 栈：Python / Flask、tarfile、patool、Ghostscript
- 前端锚点：Outline（`outline/outline`，开源团队知识库）
- 证据：**部分**（README 已取）；需取 `app/` 侧栏与文档列表的组件结构与配色
- 视觉要点（待核对）：左侧文档树 + 右侧正文 + 顶部面包屑；深色/浅色双主题；行内工具栏
- 业务模型：空间 → 文档树 → 文档（附件、导入、导出、版本）→ 备份。上传出现在导入、附件、备份恢复、预览
- 容器基座：`python:3.12-slim`（本地已有）

## 6. Loom Files — 团队文件共享（Go）

- 关卡：16 归档下载、31 配置快照（2 关）。**16 依赖 Windows 路径语义，2026-12-08 用户决定暂缓；31 继续。**
- **16 状态：暂缓（Windows，用户决定）**，机制依赖 Windows `filepath.Join` 反斜杠语义；31 继续按 Linux Go 实施。恢复入口见 `docs/windows-pause.md`。
- 栈：Go（net/http、filepath）
- 前端锚点：Filebrowser（`filebrowser/filebrowser`，开源 Go 文件管理器）
- 证据：**源码已取，后台截图缺**，见 `docs/evidence/filebrowser.md`（v2.32.0 Sidebar、Breadcrumbs、variables/header CSS；固定 #2196f3 蓝色、4em 顶部条与侧栏业务动作）
- 业务模型：目录列表 → 上传 → 分享链接 → 下载/打包下载
- 容器基座：`golang:1.25-alpine`（本地已有）+ 编译产物

## 7. Ingot Repo — 制品仓库（Rust）

- 关卡：27 入库扫描、28 索引重建（2 关）
- 栈：Rust（tokio-tar / tar-rs）
- 前端锚点：Sonatype Nexus Repository 风格仓库管理台
- 证据：**待取**（README 已取 3 KB）；需取 Nexus 管理端截图或用开源前端（`nexus-public` 的 UI 资源）
- 业务模型：仓库列表 → 组件列表 → 上传制品 → 扫描结果 → 索引重建
- 容器基座：需拉取 `rust:1-slim`（本机无 cargo，走 mirrors.0e7.cn，首次较慢）

## 8. Darkroom Studio — 图片处理工作台（Ruby）

- 关卡：35 滤镜模板（1 关）
- 栈：Ruby on Rails / ImageMagick
- 前端锚点：暗色图片编辑工作台（参考 ImageMagick 官方示例页与开源照片编辑器的暗色布局）
- 证据：**待取**
- 业务模型：上传底片 → 选滤镜模板 → 生成预览 → 下载成品

## 9. Prism Delivery — 对外分享页

- 关卡：37 对外分享（1 关）
- 栈：多宿主（同一份文件打到多个下游应用）
- 前端锚点：WeTransfer 类文件分享页（简洁单页 + 大标题 + 下载按钮）
- 证据：**待取**
- 业务模型：上传 → 生成分享链接 → 收件人下载/预览

## 10. Nightshift Agent — 主机运维代理

- 关卡：42 定时任务（1 关）
- 栈：Linux / cron / systemd
- 前端锚点：Cronicle（`jhuckaby/Cronicle`，开源任务调度台，README 已取）→ 任务列表 + 时间线 + 日志面板
- 证据：**部分**（README 已取，UI 截图待取）
- 业务模型：代理注册 → 任务列表 → 上传运维脚本 → 定时执行 → 日志

## 11. Arena — 综合考核台

- 关卡：43 综合考核（1 关）
- 栈：多组件（PHP/Node/Go 组合）
- 前端锚点：无外部产品，自建「考核控制台」：四个检查点面板 + 进度
- 证据：不适用（自建），但必须与 1–10 的视觉语言有明确区分，显得是另一套系统

## 环境约束（2026-12-07 核实）

| 项 | 结论 |
|---|---|
| docker | 27.3.1，可用；镜像源 `https://mirrors.0e7.cn`，拉取慢但可用 |
| 宿主运行时 | 只有 node、python3、gs、convert；php/java/go/rust/ruby 均无 → 全部进容器 |
| Windows 容器 | 不支持（Linux 宿主）→ 04/05/33/34 按语义模拟，WP 必须声明 |
| 本地可用基座 | php:8.3.35-apache、tomcat:9.0-jdk17-temurin、node:22-alpine、python:3.12/3.13-slim、golang:1.25-alpine、ruby:3.3-alpine、debian:bookworm-slim、alpine |
| 待拉取 | rust:1-slim（27/28） |
| 端口 | 每关一容器，绑定 127.0.0.1，8081 起递增 |
