# Windows 关卡暂缓记录

**决定日期**：2026-12-07（用户决定，2026-12-08 收到执行通知）

**决定内容**：所有涉及 Windows 的关卡暂缓实施，包括真实 Windows/IIS 运行环境及其语义模拟替代。保留关卡编号、研究材料与后续恢复入口；不删除考点，不计为完成。

## 暂缓范围（6 个验收场景）

| 编号 | 系统 | 题面 | 栈 | 暂缓理由 | 恢复时必须满足 |
|---|---|---|---|---|---|
| 04 | Pivot Portal | 文件名重命名 | Windows / IIS | 依赖 NTFS 尾点、尾空格、大小写与 IIS 命名规范化 | 真实 Windows 主机或 Windows 容器；按 `LEVEL-SPECS.md` 第 04 行逐项记录输入名/磁盘名/访问名 |
| 05 | Pivot Portal | 附件中心 | IIS / ASP.NET | 依赖 IIS 处理映射、分号截断、`::$DATA` 数据流 | 真实 IIS 版本；三个样例与安全对照逐项实测 |
| 16 | Loom Files | 归档下载 | Go (Windows) | 机制成立依赖 Windows `filepath.Join` 对反斜杠的处理；Linux 构建不能复现 | Windows 上的 Go 运行时；原样 URL 与规范化 URL 对照，记录 Go 版本 |
| 17B | Anvil Ops（VeraCore） | 工单附件（已认证） | IIS / ASPX | VeraCore 是 ASP.NET/IIS 应用，不能用 17A 的 Java OA 替代 | 独立 ASPX 应用与 IIS（或经用户批准的真实 ASPX 运行环境）；不得与 17A 共用实现 |
| 33 | Pivot Portal | 站点迁移 | IIS / ASP.NET | `.shtml` SSI 读 `web.config` → ViewState 签名链依赖 IIS/ASP.NET | 真实 ASP.NET WebForms + IIS；两阶段链路分别验收 |
| 34 | Pivot Portal | 供应商资质 | ASP.NET / Telerik | RadAsyncUpload 填充预言机与 .NET 类型解析依赖 ASP.NET/Telerik | 锁定 Telerik UI for ASP.NET AJAX <2026.2.708 与真实 IIS；oracle 请求预算与默认密钥负例 |

## 复核结论

逐关复核 45 个场景后，只有上表 6 个场景以 Windows 语义为成立前提。以下关卡虽使用“Windows 风格”的叙述，但机制在 Linux 上可真实成立，不暂缓：

- 02 的 `.shtml`/SSI 与 `.php5` 解析发生在 Linux Apache，机制不依赖 Windows。
- 07、09、19、25 的 PHP/WordPress/Nginx/归档机制在 Linux 上成立。
- 17A 是 Java/Tomcat 的致远 OA 场景，与 17B 的 ASPX 实现分离。
- 18、20–22、40 是 Java/Tomcat，跨平台。
- 23、24、26、29、30、36 是 Python/Linux；35、37、42、43、44 同样不依赖 Windows。
- 27、28 的 tar 解析在 Linux 上成立；31 的 Go gob 在 Linux 上成立。

## 研究材料（保留，不删除）

- 原始计划与逐关机制：`docs/reference/PLAN.md` 第 04/05/16/17/33/34 行。
- 逐关验收矩阵：`docs/WriteUp/LEVEL-SPECS.md` 对应行（来源、界面、业务流程、正常/预期/负对照/重置要求）。
- 来源台账：`docs/WriteUp/SOURCE-LEDGER.md` 的 Pivot、Loom、VeraCore、Telerik 条目。
- CVE 原始 JSON：`docs/reference/cve/` 中 CVE-2021-41773 之外的相关记录（VeraCore CVE-2024-57968、Telerik CVE-2026-13181/13182 等）。
- 现有 Folio/其他系统实现不因本决定删除或回退。

## 恢复入口

1. 用户确认可提供真实 Windows/IIS（或明确批准经标注的语义模拟）后，按 `docs/level-index.md` 对应行恢复。
2. 先读 `docs/WriteUp/LEVEL-SPECS.md` 对应行的验收要求，再按 `docs/conventions.md` 写 `systems/<system>/levels/<NN>-<slug>/`。
3. 17B 必须新建 `systems/anvil-ops/levels/17b-veracore/`（或等价 ASPX 系统）并从 17A 的 Java 实现中彻底分离；禁止复用 17A 的 JSP/Servlet 代码。
4. 04/05/33/34 的恢复前提是 Windows 运行环境；若仍无环境，状态保持“暂缓（Windows，用户决定）”，不得用 Linux 容器冒充。
5. 恢复后仍需通过 `infra/test.sh`，并在 `docs/level-index.md` 将状态改为“已测试”，不得提前计为完成。

## 状态口径

- `docs/level-index.md` 中这 6 行统一写：**暂缓（Windows，用户决定）**。
- 不计入已完成数量；`README.md` 的完成统计只列已测试关卡。
- 本文件是恢复入口；删除或改写本文件需用户再次确认。
