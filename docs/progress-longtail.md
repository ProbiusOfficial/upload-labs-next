# 长尾七关施工进度

## 2026-12-07：31 配置快照（loom-files）

- 状态：完成并已测试。
- 目录：upload-labs-next/systems/loom-files/levels/31-config-snapshot/。
- 证据：upload-labs-next/docs/evidence/filebrowser.md。Filebrowser v2.32.0 Sidebar、Breadcrumbs、variables/header CSS 已取；官方后台截图未取，页面按源码锚点原创实现。
- 机制：ZIP 快照恢复目标 target=.. 覆盖 user.gob，Power 从 operator 变为 admin；随后 goeval 固定 commit 6a112934be240f8248928b32bf465bfc4455c667 的 import 拼接读取 /flag。不声称与原 VNCTF 镜像逐字节一致。
- 测试命令：LAB_PORT=18531 bash upload-labs-next/systems/loom-files/levels/31-config-snapshot/checks/solve.sh。
- 测试结果：PASS 37，FAIL 0。覆盖正常业务、直接 gob 拒绝、ZIP 条目穿越负对照、初始 403、两段利用、down -v 重置后复测、无剧透扫描、无残留容器。
- 构建注意：Go 模块走 Dockerfile 内 GOPROXY=https://mirrors.aliyun.com/goproxy/,direct；proxy.golang.org 在本机会超时。
- 页面注意：可见 CSS 类名不能使用 shell；无剧透扫描会命中该安全词。
- 下一关候选：Ingot 27/28 需拉 rust:1-slim；或继续 Darkroom 35（本地 ruby:3.3-alpine 可用）。

## 2026-12-08：27 入库扫描（ingot-repo）

- 状态：完成并已测试。
- 目录：upload-labs-next/systems/ingot-repo/levels/27-ingest-scan/。
- 机制：CVE-2025-62518（TARmageddon）语义。预检用 GNU tar（遵循 PAX size=2048 跳过数据区），入库扫描用 astral-tokio-tar =0.5.5（按基头 size=0 推进，把数据区解析出隐藏符号链接 docs/usage.txt → /flag 并落盘）；下载接口跟随链接读出 /flag。crate 版本在 Cargo.toml 锁定；容器内 ingot-refcheck 用 0.5.6 作负对照（只见公开条目）。
- 归档构造：seed/forge.py 字节级手工布局（PAX 声明 size 与 ustar 基头 size 不一致）；normal/link/crafted 三类。
- 测试命令：LAB_PORT=18427 bash upload-labs-next/systems/ingot-repo/levels/27-ingest-scan/checks/solve.sh。
- 测试结果：PASS 46，FAIL 0。覆盖正常业务、直接符号链接负对照（预检拒绝+409）、非 tar/无效归档/404/穿越 400、双视图利用、宿主 GNU tar 与 0.5.6 字节级对照、无剧透扫描、down -v 重置后复测、无残留容器与数据卷。
- 构建注意：rust:1-slim 已在本地；cargo 走 index.crates.io 稀疏索引可达，无需镜像。
- 下一关候选：28 索引重建（tar-rs <0.4.45 非零基头机制，方向与 27 相反，勿照搬）。

## 2026-12-08：28 索引重建（ingot-repo）

- 状态：完成并已测试。
- 目录：upload-labs-next/systems/ingot-repo/levels/28-index-rebuild/。
- 机制：tar-rs <0.4.45 基头 size 非零时忽略 PAX size（上游修复 commit de1a5870「Unconditionally honor PAX size」已核实）。归档布局与 27 相反：基头 size=8 + PAX 声明 2048，隐藏符号链接 docs/usage.txt → /flag 放在数据区第二块。准入组件 ingot-gate（tar-rs =0.4.45，独立二进制）只见 notes.txt 放行；索引组件（tar-rs =0.4.44，应用内联）解析出隐藏条目并落盘；下载跟随链接读 /flag。
- 工程注意：同一 crate 两个 semver 兼容版本不能共存于单一 crate 图（0.4.44/0.4.45 冲突），准入校验拆为独立 cargo 项目 gate/，应用子进程调用；27 的两版本也是靠 app/ 与 refcheck/ 两个项目分开构建。
- 工程注意 2：tar crate 的 header.entry_size() 返回基头原始值（8），不是 PAX 生效值（2048）；断言按 8 B 写。
- 测试命令：LAB_PORT=18428 bash upload-labs-next/systems/ingot-repo/levels/28-index-rebuild/checks/solve.sh。
- 测试结果：PASS 56，FAIL 0。覆盖正常业务（含索引搜索与作业日志）、直接符号链接负对照、无 PAX 反向对照（准入同样拒绝，证明 PAX 是隐藏原因）、三视图字节级对照（宿主 GNU tar / ingot-gate 0.4.45 / 索引 0.4.44）、无剧透扫描、down -v 重置后复测、无残留。
- 下一关候选：Darkroom 35（ruby:3.3-alpine 本地已有；需核实 ImageMagick policy 与 mini_magick 可用性）。

## 2026-12-08：35 滤镜模板（darkroom-studio）

- 状态：完成并已测试。
- 目录：upload-labs-next/systems/darkroom-studio/levels/35-filter-template/。
- 栈：debian:bookworm-slim + ruby 3.1 + mini_magick 5.4.1 + ImageMagick 6.9.11-60 + librsvg2-bin；两容器（主 18635 宽松策略 / 对照 18636 收紧策略）。
- 机制：IM 属性展开把 @<路径> 替换为文件内容——-annotate "@/flag" 把标记绘入预览图，-set label "@/flag" 把内容写入 PNG label 元数据；模板 JSON 字段未过滤直达这两个参数。对照容器靠 @* path 策略拦截。
- 实测排除的路线（勿再尝试）：Debian 6.9.11-60 已修补 MVG fill-url 命令执行；MVG image href 不走 label: coder；MSL 模块读取即崩溃；MAGICK_CONFIGURE_PATH 不能替代默认策略（IM 合并多位置 policy.xml），必须覆盖 /etc/ImageMagick-6/policy.xml；--no-install-recommends 会漏掉 librsvg2-bin 导致 SVG 转换报临时文件不存在。
- 应用注意：Ruby TCPServer.new 要分开传 host/port；解析 multipart 前必须先在 \r\n\r\n 处切开头部，否则部件内 Content-Type 会覆盖请求头 boundary。
- 测试命令：LAB_PORT=18635 LAB_TIGHT_PORT=18636 bash upload-labs-next/systems/darkroom-studio/levels/35-filter-template/checks/solve.sh。
- 测试结果：PASS 58，FAIL 0。覆盖正常业务（SVG 导入/渲染/署名元数据）、参数/格式/大小负对照、@/no/such 失败分支、元数据逐字符取回 + 像素 AE=0 双通道、@/etc/hostname 任意读佐证、对照容器失败 + 正常业务可用、无剧透扫描、down -v 重置后复测、无残留。
- 下一关候选：Nightshift 42（cron/systemd/日志注入三链任选，重启后存活断言）。

## 2026-12-08：42 定时任务（nightshift-agent）

- 状态：完成并已测试。
- 目录：upload-labs-next/systems/nightshift-agent/levels/42-cron-jobs/。
- 栈：python:3.13-slim + cronie（apt cron）；root 跑 cron 守护 + syncd.sh 调度代理（每 2 秒把 /data 卷上的任务配置装到 /etc/cron.d，root 644），面板以 nightshift 用户运行（Python 3.13 标准库 ThreadingHTTPServer）。
- 机制：任务配置（.cron 键值文件 / 表单）写入 → 调度代理安装 /etc/cron.d 条目（周期 root 执行）→ 报告目录回读 /flag；配置在数据卷上，容器重启后代理重装（真实持久化）。
- 实测注意：crontab 命令字段未转义 % 会被替换为换行（首个测试任务因此未执行）；cronie 忽略文件名含点的 cron.d 文件（目标名用 nightshift-<名> 无后缀）；syncd 有 2 秒同步窗口，断言要轮询；systemd 链因隔离约束（无特权容器）未实现，日志注入链按规格维持待验证子题，均在 WP 声明。
- 测试命令：LAB_PORT=18842 bash upload-labs-next/systems/nightshift-agent/levels/42-cron-jobs/checks/solve.sh。
- 测试结果：PASS 51，FAIL 0。覆盖正常业务（表单/导入/详情/审计/报告）、参数负对照（扩展名/任务名/周期/缺字段/多行命令/穿越/404）、利用取 flag 逐字符、重启后存活（任务登记/调度重装/mtime 更新）、停用后失效（调度移除/审计/70 秒 mtime 不变）、无剧透扫描、down -v 重置后复测、无残留。
- 下一关候选：Prism 37（四宿主 GS 内核，工作量大）或 Arena 43（最后实施）。

## 2026-12-08：37 对外分享（prism-delivery）

- 状态：完成并已测试。
- 目录：upload-labs-next/systems/prism-delivery/levels/37-outbound-share/。
- 架构：单镜像五容器（print/mail/wiki/gradio 四宿主 GS_MODE=legacy=-dNOSAFER，print-safe 对照 =hardened=-dSAFER）；端口 18737–18741；Python 3.13 标准库 HTTP + Ghostscript 10.05.1。
- 机制：GS 自 9.50 默认 SAFER，历史脚本显式 -dNOSAFER → PostScript file/readstring/print 读 /flag 写 stdout → 转换日志回显带出。载荷要点：readstring 尾包返回 false，false 分支必须再 print 一次否则丢尾；末尾补 showpage 才有预览图。
- 实测注意：GS 10.05.1（bookworm）默认即 SAFER，所以 misconfig 必须是显式 -dNOSAFER（题设：历史转换脚本）；任务 id 要带 HOST_TYPE，否则四宿主同秒同 pid 同序号会撞 id；multipart 文件名正则 ([^"]*) 易写错（曾把引号包进捕获组）。
- 测试命令：LAB_PORT=18737 bash upload-labs-next/systems/prism-delivery/levels/37-outbound-share/checks/solve.sh。
- 测试结果：PASS 53，FAIL 0。覆盖四宿主品牌页面、正常转换（PNG 预览）、跨宿主隔离（任务不可见/预览日志 404）、格式/大小/穿越负对照、四站逐一取 flag + hostname 佐证、对照站 invalidfileaccess 且无 flag 且正常业务可用、无剧透扫描、down -v 重置后复测、无残留。
- 下一关候选：Arena 43 综合考核（最后实施）。

## 2026-12-08：43 综合考核（arena）

- 状态：完成并已测试。
- 目录：upload-labs-next/systems/arena/levels/43-final-exam/。
- 栈：python:3.13-slim + ghostscript 10.05.1 + GNU tar；单容器 18943，数据卷持久四站点状态。
- 四检查点：①文件分享 首/末 filename 解析分歧（网关取首校验类型、存储取末落盘，双 filename multipart 偷渡 render.ps）；②仓库入库 PAX 双视图（GNU tar 预检 vs 自建 parse_tar_buggy 按 tokio-tar 0.5.5 语义，隐藏条目 docs/stage2.txt 可下载）；③转换队列 gs -dNOSAFER 渲染分享存储里的 .ps，日志取 /flag（①→③ 串成 flag 链）；④容器健康 声明式请求过滤器驻留（注册命中 /probe-*、重启存活、注销 404）。
- 实测注意：solve.sh 里 `ARENA$RANDOM$BOUNDARY` 在 set -u 下会把 BOUNDARY 当未定义变量炸掉（必须 ${RANDOM}）；双 filename 的 multipart 用手工构造（curl -F 不支持同 part 双 filename）。
- 测试命令：LAB_PORT=18943 bash upload-labs-next/systems/arena/levels/43-final-exam/checks/solve.sh。
- 测试结果：PASS 64，FAIL 0。覆盖控制台四站点页面、四检查点正常与利用证据、每检查点失败隔离（网关拒直传/预检拒链接/未知来源 404/非探针路径 400/重复注册 409）、重启后持久（过滤器驻留 + 偷渡文件仍可取回）、无剧透扫描、down -v 重置后全链复现、无残留。
- 长尾六关（27/28/35/37/42/43）至此全部完成并测试通过。
