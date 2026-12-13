# 证据：WordPress 6.x 后台（Folio CMS 的界面锚点）

- 来源仓库：`WordPress/WordPress`（GPLv2+），master 分支，检索时间 2026-12-07
- 取证文件：
  - `wp-admin/menu.php` — 后台菜单注册，决定左侧导航结构与文案
  - `wp-admin/css/common.css` — 后台基础样式（配色、布局尺寸）
  - `wp-admin/media-new.php` — 「添加新媒体」页的真实表单逻辑（`media_handle_upload`、`plupload`）
  - `wp-includes/css/buttons.css` — 按钮控件配色

## 从源码读出的事实（不是印象）

`common.css` 中出现频次最高的色值（前 15）：

| 色值 | 次数 | 用途（按 CSS 上下文） |
|---|---|---|
| #fff | 37 | 卡片、输入框底色 |
| #c3c4c7 | 24 | 边框 |
| #dcdcde | 22 | 分割线、缩略图占位 |
| #f6f7f7 | 17 | 列表行交替底色 |
| #646970 | 14 | 次要文字 |
| #3858e9 | 12 | 主按钮（6.x 品牌蓝） |
| #1d2327 | 11 | 侧栏 / 顶部条底色 |
| #f0f0f1 | 10 | 页面背景 |
| #50575e | 10 | 次级文字 |
| #2c3338 | 8 | 侧栏悬停 |
| #d63638 | 7 | 错误提示红 |
| #2271b1 | 5 | 旧版主按钮蓝（5.x 及以前） |

`buttons.css` 主色为 `#3858e9`，悬停 `#183ad6`，危险动作 `#d63638`。

## 菜单文案（menu.php 注册顺序，去重）

Dashboard / Home / My Sites / Media / Add Media File / Links / Comments / Appearance / Themes / Add Theme / Fonts / Customize / Menus / Plugins / Installed Plugins / Add Plugin / Plugin File Editor / Users / Profile / Tools / Settings …

## 布局事实

- 三区：顶部管理条（admin bar，32px 高）+ 左侧竖向菜单（约 160px）+ 主内容区。
- 主内容区标题为 23px 常规字重；卡片白底、1px #c3c4c7 边框、无圆角（6.x 为 4px）。
- 媒体库两种视图：网格缩略图与列表；上传入口在列表页顶部按钮与「添加新媒体」页。
- `media-new.php` 的上传是真表单提交（`html-upload`）+ 异步 plupload 双通道，服务端在 `media_handle_upload` 里做类型判定。

## 在 Folio CMS 里的用法

Folio CMS 是一个虚构品牌的 CMS 后台，界面语言按上表实现：配色、三区布局、菜单命名习惯、卡片与按钮样式对齐 WP 后台；文案与代码全部原创，不使用 WordPress 商标、Logo 与原始文案。第 01 关的「媒体库 → 添加新媒体」页面即按 `media-new.php` 的交互形态实现（拖拽区 + 文件选择 + 单次表单提交）。
