# Outline 前端锚点证据（Quire Docs）

检索日期：2026-12-08。证据等级按 docs/WriteUp/SOURCE-LEDGER.md：O/源码。

## 已回访来源
- Outline 官方仓库 README：https://raw.githubusercontent.com/outline/outline/main/README.md
- Outline 侧栏组件源码：https://raw.githubusercontent.com/outline/outline/main/app/components/Sidebar/Sidebar.tsx
- Outline 主题源码：https://raw.githubusercontent.com/outline/outline/main/shared/styles/theme.ts

## 界面锚点（源码可读，未取到官方可引用截图）
- 布局：左侧可折叠文档树侧栏 + 右侧正文；侧栏宽度默认 260px、最小 240px、可拖动调整；移动端可收起。
- 浅色主题色值（来自 shared/styles/theme.ts）：
  - sidebarBackground: hsl(212 31% 95% / 1)
  - sidebarHoverBackground: hsl(212 31% 90% / 1)
  - sidebarActiveBackground: hsl(212 31% 85% / 1)
  - sidebarText: rgb(78, 92, 110)
  - background: #FFFFFF
  - backgroundSecondary: hsl(212 31% 95% / 1)
  - text: #111319
  - textSecondary: #394351
  - textTertiary: #66778F
  - accent: #0366d6
  - divider: #DAE1E9
  - inputBorder: #DAE1E9
  - inputBackground: hsl(212 31% 95% / 1)
  - fontFamily: -apple-system, BlinkMacSystemFont, Inter, 'Segoe UI', Roboto, Oxygen, sans-serif
  - fontFamilyMono: 'SFMono-Regular', Consolas, 'Liberation Mono', Menlo, Courier, monospace
- 业务模型：空间（Collection）→ 文档树 → 文档（附件、导入、导出、版本）→ 备份。上传出现在导入、附件、备份恢复、预览。

## 缺口
- 未找到 Outline 官方公开可直接引用的后台截图；页面按源码结构与色值自建，不称为截图复刻。
