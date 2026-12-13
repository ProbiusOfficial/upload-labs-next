# Nexus Repository 取证（Ingot Repo 27/28 前端与业务锚点）

取证时间：2026-12-08（本机）。来源：`sonatype/nexus3:latest`（digest `sha256:88b503a63083c9b24c56de9f24b4fd991d7de4afe4c7bf6572835157e574e62b`），
响应头 `Server: Nexus/3.99.0-15 (COMMUNITY)`。容器在本机 127.0.0.1:18081 真实启动，登录后台后取证；截图与 CSS、REST 响应原件在 `docs/evidence/assets/nexus/`。

## 1. 已取证据清单

| 文件 | 内容 |
| --- | --- |
| index.html | 登录页原始 HTML（标题 "Sonatype Nexus Repository"，`_v=3.99.0-15&_e=COMMUNITY`） |
| nexus-coreui-bundle.css | React 新 UI 完整样式包 1.1 MB，含全套设计变量（gray/mauve/blue 1–12 阶） |
| nexus-home-anon.png | 未登录首页（跳转登录视图） |
| nexus-after-login.png | 新 Preview UI 仪表盘（System Health Check、Repositories by Format 表） |
| nexus-classic-browse.png | 经典 UI Browse 页：lab-raw 仓库目录树（releases/1.0.0/component.bin） |
| nexus-classic-admin-repos.png | 经典 UI 后台 Repositories 列表（8 个仓库） |
| rest-repositories.json | GET /service/rest/v1/repositories 原始响应 |
| rest-components-lab-raw.json | GET /service/rest/v1/components?repository=lab-raw 原始响应 |

实测操作（curl + Puppeteer 驱动 google-chrome 无头）：接受 EULA（POST /service/rest/v1/system/eula 需回显 disclaimer 原文）、
创建 RAW hosted 仓库 lab-raw（POST /service/rest/v1/repositories/raw/hosted）、PUT 上传组件到 /repository/lab-raw/releases/1.0.0/component.bin（201）、
组件列表查询（group=/releases/1.0.0）。Onboarding 向导用 `nexus.onboarding.enabled=false` 关闭后截得干净界面。

## 2. 界面结构（经典 UI，本实现按其风格建模）

- 顶栏：浅灰 `#F0F1EF`，左侧产品名「Sonatype Nexus Repository / Community Edition」，右侧搜索框与用户菜单。
- Browse 页：左侧仓库树面板（"Browse" 标题，树节点：仓库 → 目录 → 文件）；路径面包屑条为白底（`#FFF`），
  显示当前路径 `/lab-raw`，右侧操作「Upload component」「HTML View」「Advanced search...」。
- 内容区：浅灰 `#F4F4F4`，树节点表格（Name/Size 等列），选中行高亮。
- 后台（齿轮）：左侧白色导航分组 —— Repository（Repositories、Blob Stores、Data Store、Proprietary Repositories、Content Selectors、Cleanup Policies、Routing Rules）、Security（Privileges、Roles、Users、Anonymous Access、LDAP、Realms、SSL Certificates）、Support（Logging、Logs、Recovery Mode、Status、Support ZIP、System Information）、System（Capabilities、API、Nexus One UI、Email Server、HTTP、Licensing、Nodes、Tasks、IQ Server）。
- Repositories 表格列：Name、Type、Format、Blob Store、Status、URL、Health check、Firewall Report；状态文案如 `Online`、`Online - Ready to Connect`。
- 新 Preview UI（Nexus One UI）：左侧深色导航 Dashboard/Browse/Connect，仪表盘卡片 System Health Check、Repositories by Format（Format/Proxy/Hosted/Group/Total/Threats/Online-Offline 列）。

## 3. 色值与字体（nexus-coreui-bundle.css 变量 + 页面取样）

- 主蓝：`--blue-9:#0090ff`，悬停 `--blue-10:#0588f0`，文字蓝 `--blue-11:#0d74ce`，深蓝文字 `--blue-12:#113264`。
- 灰阶：`--gray-1:#fcfcfc` … `--gray-12:#202020`；页面内容区取样 `#F4F4F4`，面包屑条 `#FFFFFF`，顶栏 `#F0F1EF`，正文文字 rgb(80,80,73) / `#333`。
- 字体：Proxima Nova（表格/页签）、Open Sans（正文）、Inter Variable（按钮）；均为 16px 基准。
- 主要按钮（nx-btn--primary）用主蓝底白字；错误提示 nx-alert--error 红边框浅红底。

## 4. 业务模型（Ingot Repo 采用）

仓库列表 → 仓库内目录树/组件列表 → 上传制品（Upload component）→ 扫描/预检报告（27 关业务：入库扫描）→ 索引重建作业（28 关业务：选版本重建索引，差异日志）。
RAW 仓库语义：路径即组件坐标，PUT /repository/<repo>/<path> 上传，组件按 path 归组（group=/releases/1.0.0）。

## 5. 27/28 机制来源（本地 docs/reference/cve/*.json，CVE 官方记录已核实）

- CVE-2025-62518（astral-tokio-tar <0.5.6，TARmageddon）：PAX 扩展头声明 size 与 ustar 基头 size 不一致时，按 ustar（常为 0）推进流位置，把文件内容误判为后续 tar 头，可走私额外条目。修复 0.5.6，commit 22b3f884；GHSA-j5gw-2vrg-8fgx。GlacierCTF 2025 Repo Viewer Revenge 用 GNU tar 与 tokio-tar 差异走私 symlink（题解 https://kore.one/?p=895）。
- CVE-2026-33055（tar-rs ≤0.4.44）：与上相反方向——基头 size 非零时跳过 PAX size 覆盖，其他解析器（含 Go archive/tar）无条件采用 PAX size。修复 0.4.45，commit de1a5870；GHSA-gchp-q4r4-x4ff。
- 设计：27 = 预检（GNU tar 语义端）与入库扫描（tokio-tar 0.5.5 语义端）条目列表字节级差异 → 走私条目在扫描端落地；28 = 索引重建端 tar-rs 0.4.44 语义（基头非零跳过 PAX size），与下载端反向差异。

## 6. 缺口声明

- 无 GlacierCTF 原题应用源码或界面图；27/28 为「按 CVE 语义 + 真实 Nexus 3.99.0-15 界面风格」的原创实现，不声称复现原赛题或 Nexus 产品本身。
- 截图取自 Community Edition 默认实例（含默认 maven/nuget 仓库）；Ingot Repo 页面不复制 Sonatype 商标与文案，仅对齐信息架构与视觉语言。
