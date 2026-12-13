# Parse Dashboard 界面证据（Lantern Cloud 锚点）

检索日期：2026-12-07。目标仓库：`parse-community/parse-dashboard`，默认分支 `alpha`，GitHub API 返回的最近推送时间 `2026-12-07T04:20:44Z`。本文件只记录可回访的源码证据；没有取得可用的后台真实截图，因此 Lantern 的页面是**按源码中的布局与色值自建**，不是产品截图复刻。

## 来源

| 证据 | URL | 取到的内容 |
|---|---|---|
| 仓库元数据 | https://api.github.com/repos/parse-community/parse-dashboard | 默认分支 `alpha`，最近推送 2026-12-07T04:20:44Z |
| 侧栏布局 | https://raw.githubusercontent.com/parse-community/parse-dashboard/alpha/src/components/Sidebar/Sidebar.scss | `.sidebar` 固定宽 300px、`background:#0c5582`、`color:#fff`；头部 48px；底部 `#05283c` |
| 内容区 | https://raw.githubusercontent.com/parse-community/parse-dashboard/alpha/src/dashboard/Dashboard.scss | `.content{margin-left:300px}`；空状态深蓝 `#1e3b4d` |
| 数据浏览表格 | https://raw.githubusercontent.com/parse-community/parse-dashboard/alpha/src/dashboard/TableView.scss | 表头 `#66637A`、行 `#fdfafb`、斑马纹 `#f4f5f7`；表头行高 30px |
| 浏览器页 | https://raw.githubusercontent.com/parse-community/parse-dashboard/alpha/src/dashboard/Data/Browser/Browser.scss | 内容起点 `left:300px; top:96px`；工具栏与表格分离 |
| README | https://github.com/parse-community/parse-dashboard | 产品定位：Parse Server 的 Web 管理台；应用切换、数据浏览、Cloud Code、Jobs、Logs 等模块 |

## 提取的设计令牌

| 令牌 | 值 | 依据 |
|---|---|---|
| 侧栏宽 | 300px | Sidebar.scss |
| 侧栏底色 | `#0c5582` | Sidebar.scss |
| 侧栏底栏 | `#05283c` | Sidebar.scss |
| 侧栏头部高 | 48px | Sidebar.scss `$headerHeight` |
| 内容左边距 | 300px | Dashboard.scss |
| 表头底色 | `#66637a` | TableView.scss |
| 表格行 | `#fdfafb` / `#f4f5f7` | TableView.scss |
| 字体 | Dosis（标题）/ Noto Sans（正文） | Sidebar/TableView 的 mixin 引用 |

## 自建界面时的取舍

- 保留：300px 蓝色侧栏、48px 侧栏头部、浅色内容区、灰色表头 + 斑马纹数据表、等宽对象 ID、顶部应用切换与面包屑。
- 不复制：Parse 商标、Logo、官方文案、图标资源；品牌名使用题面虚构的 Lantern Cloud。
- 未取得：可核实的 Parse Dashboard 后台截图。因此不把自建页面称为“Parse 后台截图复刻”，只称“按 Parse Dashboard 源码中的布局与色值自建的同构界面”。
- 业务字段（应用、Class、对象 ID、文件、配置、Jobs）参考 README 与源码目录结构；具体文案与流程为本靶场原创。

## 使用本证据的关卡

08、10、11、12、13、14、32、44。每关只替换业务模块，共用 `systems/lantern-cloud/shell/`。
