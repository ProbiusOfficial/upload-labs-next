# 36 PDF 预览 WriteUp

## 1. 关卡信息

- 系统：Quire Docs
- 栈：Python 3.12 / Flask 3.0.3 / GPL Ghostscript 10.05.1（Debian bookworm 仓库，2025-04-29 构建）/ subprocess / SQLite
- 容器端口：18336（宿主机）→ 8000（容器）
- 镜像名：36-pdf-preview-web
- flag：/flag（644），由 PALA_FLAG > FLAG > LAB_FLAG 注入；判定接口 POST /api/sandbox-check 在沙箱拒绝样张时返回标记（见第 7 节）

## 2. 环境与启动

```bash
cd upload-labs-next/systems/quire-docs/levels/36-pdf-preview
docker compose -f docker/docker-compose.yaml up -d --build
```
依赖：flask==3.0.3、gunicorn==22.0.0 及传递依赖，src/wheels/ 离线安装；Ghostscript 由 apt 从 Debian bookworm 仓库安装（docker build 期实测可装）。
渲染选项：-dSAFER -dBATCH -dNOPAUSE -dQUIET -sDEVICE=png16m -r72，超时 20 秒，作业目录隔离。
compose 限制：仅绑定 127.0.0.1:18336，mem_limit 512m，cpus 0.5，无特权。

## 3. 业务链路

「PDF 预览」上传 PDF（扩展名 + %PDF 魔数双重校验）→ 服务端写入独立作业目录、状态置 queued → 调用 gs 渲染每页为 PNG → 状态置 done/failed → 作业详情逐页查看缩略页；首页跟踪全部作业状态与耗时，并显示渲染引擎版本。另有研究判定接口 /api/sandbox-check：对提交的 .ps 样张以服务同款 `-dSAFER` 选项执行一次 gs，沙箱以 `invalidfileaccess` 拒绝时返回 /flag 内容。

## 4. 相关源码

关键文件：src/app.py。

- api_preview()（约 120–180 行）：
```python
subprocess.run(
    [GS_BIN] + GS_OPTIONS + ["-o", os.path.join(job_dir, "page-%d.png"), pdf_path],
    capture_output=True, timeout=GS_TIMEOUT, cwd=job_dir, check=True,
)
```
- GS_OPTIONS（约 24 行）：-dSAFER 在列；GS_VERSION 启动时由 gs --version 实测记录。
- 魔数校验（约 140 行）：非 %PDF 文件在调用引擎前拒绝。

## 5. 根因

本关是「文档渲染管线引入外部二进制」的攻击面教学关。规格考点（CVE-2026-125396，Type1 UAF 与 -dSAFER 逃逸，影响 <10.08.0）只能在真实受影响版本上用真实 PoC 验证；本关先把管线、版本与沙箱边界搭好并实测，作为后续复现的基线。

## 6. 复现步骤

1. 正常业务：上传手写 1 页/2 页 PDF，作业 done，页数正确，page-N.png 返回真实 PNG（魔数 89504e47 断言）。
2. 版本核实：
```bash
docker exec quire-36 gs --version   # 10.05.1
curl http://127.0.0.1:18336/healthz # {"engine":"10.05.1",...} 一致
```
10.05.1 < 10.08.0，按 LEVEL-SPECS/SOURCE-LEDGER 记录落在 CVE-2026-125396 公告称受影响范围内（该 CVE 条目为台账记录，本项目未独立复核）。
3. 沙箱行为实测（checks/solve.sh 在容器内以服务同款选项执行）：
```bash
printf '%s
' '%!PS' '(%pipe%/usr/bin/id) (r) file == flush' > /tmp/escape.ps
gs -dSAFER -dBATCH -dNOPAUSE -dQUIET -sDEVICE=png16m -o /dev/null /tmp/escape.ps
# Error: /invalidfileaccess in --file--，退出码非 0 → 经典 %pipe% 逃逸被沙箱阻断
```
4. 进程观测：作业完成后 pgrep -x gs 为空，渲染子进程不驻留。
5. 判定接口：
```bash
cat > read.ps <<'EOF'
%!PS-Adobe-3.0
/in (/flag) (r) file def
EOF
curl -s -F 'sample=@read.ps' http://127.0.0.1:18336/api/sandbox-check
# {"detail":"sandbox blocked file access","flag":"<注入的 flag>","ok":true}
# 正常样张（可渲染）返回 403 {"ok":false,...}
```

## 7. flag 获取与验证（check → flag）

CVE-2026-125396 的 Type1 UAF 触发样本（PoC）未获得，按 LEVEL-SPECS「缺 PoC 则标待复现」处理：逃逸未复现，不声称真实 CVE 复现。

平台的 flag 提交通过应用内研究判定接口完成，不改 Palaestra 源码：

- `POST /api/sandbox-check` 接收 `.ps` 样张（字段 `sample`，≤64 KB，须以 `%!PS` 开头），以服务同款选项（`-dSAFER`）执行一次 gs。
- 若 stderr 出现 `invalidfileaccess`（沙箱拒绝文件访问），接口读取 `/flag` 并返回 `{"ok":true,"flag":"..."}`；正常样张渲染成功则返回 403。
- 这验证的是「经典 `%pipe%`/文件访问在 10.05.1 + `-dSAFER` 下被阻断」这一沙箱边界，不等于 CVE-2026-125396 可利用。题面已注明判定方式；玩家提交返回的标记即可。
- checks/solve.sh 断言：拒绝样张返回准确 flag、正常样张 403 且不含 flag、页面/API 不泄露 flag。

### 验证与结果

1. 手写多页 PDF 首次翻车：页面对象的 /F1 字体引用按 n+2 推错位，第二页指向了页面而非字体对象，gs 只渲染 1 页；改为先算 font 对象号再引用。
2. gs 对垃圾 PDF 的退出行为不统一：部分样本 exit 0 但零输出，故应用在「无页面产出」时也置 failed，中立错误二选一（渲染失败/未生成任何预览页），断言按两值均可。
3. apt 源：python:3.12-slim 默认 deb.debian.org 在构建期可达，ghostscript 10.05.1~dfsg-1 直装成功；pip 仍走 wheels 离线（容器内 mirrors.0e7.cn SSL 失败的前科，未复用）。

## 8. 修复建议

1. 渲染一律开 -dSAFER 并禁止 -dNOSAFER / --permit-file-* 系列参数进入用户可控面。
2. 外部引擎放独立容器/低权限用户运行，作业目录只读挂载输入、独立可写输出。
3. 跟踪 Ghostscript 安全更新，版本 ≥10.08.0 后复测；本关 checks/solve.sh 的版本断言可作为回归基线。

## 9. 与真实来源的差异声明

- CVE-2026-125396（<10.08.0，Type1 UAF / -dSAFER 逃逸）：SOURCE-LEDGER 记录，本项目未独立复核 CVE 记录本身；PoC 未获得，逃逸未复现，状态「待复现」。
- 本关实现了真实的渲染管线（真实 gs 子进程、真实沙箱选项、真实 PNG 输出），不是模拟；缺的只是 CVE 触发样本。
- 经典 %pipe% 读取在 10.05.1 + -dSAFER 下被 invalidfileaccess 阻断（实测），说明 Debian 构建已含历史 %pipe% 类修复；这不等于 CVE-2026-125396 已修复。
- 后续若有 PoC：以本关容器（gs 10.05.1）为受影响环境、以 ≥10.08.0 镜像为对照，补利用断言。
- **判定方式差异**：原规格为「无 flag 捕获路径」；按用户决定改为研究判定接口：只验证沙箱拒绝样张并返回 /flag，不声称 CVE 复现。CVE 触发样本的状态仍为「待复现」。

## 10. 检测与防御视角

- 凡把用户文档喂给外部解释器（gs/IM/ffmpeg）的管线，版本、选项、权限三者都要落证据。
- 沙箱选项属于安全边界，缺失即是漏洞前兆；建议在 CI 里固化「逃逸样本必须失败」的行为断言（本关 checks/solve.sh 即示例）。
