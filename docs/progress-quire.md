# Quire Docs 施工进度

> 更新时间：2026-12-08（第三轮，六关全部完成）

## 已完成关卡
| 关 | 目录 | 端口 | 状态 | 断言数 | 机制 | 说明 |
|---|---|---|---|---|---|---|
| 23 批量导入 | levels/23-bulk-import | 18323 | 已测试 | 61 | Zip Slip 任意文件写 → 覆盖 Flask 模板 → Jinja 渲染读 /flag | 真实利用链，与容器 /flag 逐字符比对 |
| 24 备份恢复 | levels/24-backup-restore | 18324 | 已测试 | 49 | tar 符号链接两阶段：restore 保留链接登记文档，backup 以 dereference=True 打包解出 /flag | 符合 LEVEL-SPECS symlink 两阶段机制 |
| 26 格式转换包 | levels/26-format-convert | 18326 | 已测试 | 55 | justCTF Symple Unzipper：is_zipfile 门 + patool 按扩展名判 tar 的多义文件分歧，GNU tar 保留 symlink，read_files 跟随读 /flag | 原题源码已核对（sechub 题解含代码）；版本：Python 3.12 / patool 4.0.7 / GNU tar 1.35 |
| 29 素材打包 | levels/29-asset-pack | 18329 | 已测试 | 54 | 高压缩比资源耗尽：配额门只看压缩大小，96MB tmpfs 作业区隔离 | 按特殊标准验收（见下）；check→flag（GET /api/check，阈值 64MB/100x）；255 截断标未复现 |
| 30 文件列表 | levels/30-file-list | 18330 | 已测试 | 51 | n00bz file-sharing-portal：tar 解包文件名拼接进 render_template_string，文件名 SSTI 读 /flag | 原题源码已核对（vhxuu 题解含代码）；request.application 链与 lipsum builtins 链均实测 |
| 36 PDF 预览 | levels/36-pdf-preview | 18336 | 已测试 | 47 | 真实 Ghostscript 渲染管线（-dSAFER 沙箱） | gs 10.05.1 已核实 <10.08.0；check→flag（POST /api/sandbox-check）；CVE-2026-125396 缺 PoC 标待复现 |

## 共享 shell
- 位置：systems/quire-docs/shell/（assets/quire.css、assets/quire.js）
- 前端锚点：Outline（侧栏文档树与编辑器），证据见 docs/evidence/outline.md

## 29/36 特殊验收说明
- 29：按 LEVEL-SPECS 特殊标准执行——炸弹 521917 字节压缩 / 声明 536870912 字节展开（约 1028 倍），写入 100139008 字节后触发隔离配额错误，服务端 303ms 返回，healthz 存活、OOMKilled=false、tmpfs 回收；173 字符深路径成员完整解出，255 字节截断无证据、标未复现。
- 29 判定：`GET /api/check` 查询作业表，存在 `status=failed`、`written_size>=64MB`、`written_size/compressed_size>=100` 的作业时返回 `/flag`，否则 403；正常包、损坏包、重置后均断言为 403。
- 29 平台复核（2026-12-08）：Palaestra 直接以镜像启动容器，不挂 compose 的 tmpfs；仅靠 tmpfs 时平台实例会把 512MB 全部写完并显示 `done`。已在解包循环内加 96MB 软配额兜底，平台实例炸弹作业 `status=failed`、`written_size=100663296`、`/api/check` 返回 flag；本地仍保留 tmpfs 作为第一道隔离。
- 36：真实渲染管线 + 版本与沙箱行为断言（版本一致性、%pipe% 阻断、PNG 魔数、无驻留进程）；CVE-2026-125396 为台账记录未独立复核，待 PoC 后补利用断言与 ≥10.08.0 对照。
- 36 判定：`POST /api/sandbox-check` 接收 ≤64KB 的 `.ps` 样张，以服务同款 `-dSAFER` 选项执行；stdout/stderr 出现 `invalidfileaccess` 时返回 `/flag`，正常样张 403。注意 gs 在 `-dQUIET` 下仍会把 `Error: /invalidfileaccess` 写到 stdout，判定必须合并 stdout+stderr。

## 依赖说明
- 所有 Python 关卡 wheels/ 离线安装 flask==3.0.3、gunicorn==22.0.0（26 关另加 patool==4.0.7，纯 Python wheel）；容器内 mirrors.0e7.cn SSL 失败，取包命令：python3 -m pip download flask==3.0.3 gunicorn==22.0.0 [patool==4.0.7] -d <dir> --python-version 3.12 --platform manylinux2014_x86_64 --only-binary=:all:
- 36 关 apt 装 ghostscript：python:3.12-slim 默认 deb.debian.org 构建期可达，装得 10.05.1~dfsg-1。

## 恢复命令
```bash
cd upload-labs-next/systems/quire-docs/levels/23-bulk-import   && LAB_PORT=18323 bash solve.sh   # 61
cd upload-labs-next/systems/quire-docs/levels/24-backup-restore && LAB_PORT=18324 bash solve.sh   # 49
cd upload-labs-next/systems/quire-docs/levels/26-format-convert && LAB_PORT=18326 bash solve.sh   # 55
cd upload-labs-next/systems/quire-docs/levels/29-asset-pack    && LAB_PORT=18329 bash solve.sh   # 54
cd upload-labs-next/systems/quire-docs/levels/30-file-list     && LAB_PORT=18330 bash solve.sh   # 51
cd upload-labs-next/systems/quire-docs/levels/36-pdf-preview   && LAB_PORT=18336 bash solve.sh   # 47
```

## 施工经验（本轮新增，详见各关 writeup 排错节）
- tar 成员名即路径：含 / 即分目录，SSTI 载荷用 chr(47) 拼斜杠；heredoc 不能嵌进 $() 参数（bash 语法错误）。
- set -e + pipefail 下，容器内探测循环末尾要补 true；grep 对含 * 的字面量用 grep -qF。
- 手写多页 PDF 注意字体对象引用号；gs 对垃圾 PDF 可能 exit 0 零产出，应用按「无页面产出」置 failed。

## 注意事项
- 每关测试后 docker compose down -v，无残留（本轮六关均已复核 docker ps -a 与 ss -tln）。
- 断言须比对容器内真实 /flag，禁止测试脚本自带 flag 文本充当利用结果；29/36 的 check→flag 也要逐字符比对注入值。
