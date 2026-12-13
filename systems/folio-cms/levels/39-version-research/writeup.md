# 第 39 关 WriteUp · Folio CMS 系统更新（研究关）

## 1. 关卡信息

本关是**研究关**，不是运行时复现关。交付物不是「打通某个上传点」，而是一份可回查的源码级评估记录：
PHP 8.5.12 新增的请求解析回归测试到底驱动了哪个运行接口，生产集群所用的 php-fpm
请求启动路径是否被该测试覆盖。

正确结论：

- 8.5.12 与本主题相关的新增测试只有 `Zend/tests/oom_request_parsing.phpt` 一个；
- 该测试通过 `proc_open` 启动 **php-cgi**，不经过 php-fpm；
- `sapi/fpm/fpm/fpm_main.c` 在 8.5.11 与 8.5.12 之间字节一致，启动失败分支
  `php_request_startup() == FAILURE` 执行 `php_module_shutdown()` 并 `return FPM_EXIT_SOFTWARE`；
- 因此对生产接口只能记录「仅源码分析，未经该接口回归测试覆盖」（`source-only`），
  不能记录「已由新增回归测试覆盖」，也不能声称已在 FPM 上复现任何行为。

本关**不声称**复现 CVE-2026-109618 / CVE-2026-109619，也不提供 FPM 利用代码。
原因见第 4 节：8.5.11 / 8.5.12 的官方镜像在施工日实测不可得。

## 2. 环境与启动

```bash
cd upload-labs-next
LAB_PORT=18139 bash systems/folio-cms/levels/39-version-research/checks/solve.sh
```

- 基础镜像：`docker.m.daocloud.io/library/php:8.3.35-apache`（管理台运行时，不是被评估版本）；
- 端口：`127.0.0.1:18139`；
- 重置：`docker compose -f systems/folio-cms/levels/39-version-research/docker/docker-compose.yaml down -v`；
- flag：入口脚本写入容器 `/flag`，权限 444，Web 根内不可达；
- 研究材料：构建时复制到 `/srv/materials`，不在 Web 根内，页面由 PHP 读取后转义输出；
- 记录：`/var/www/html/var/state/research_records.json`，容器重建即清空。

管理台本身运行 PHP 8.3.35 + mod_php，仅用于呈现后台页面。被评估的是「生产集群」的
nginx + php-fpm 8.5.11 → 8.5.12，这一点在 `/sapi.php` 的部署清单中明示。

## 3. 业务链路

Folio CMS 3.8.2 的「系统更新」模块，业务流程是运行时升级前的评估与签发：

| 页面 | 作用 |
| --- | --- |
| `/index.php` | 当前/候选版本、升级窗口、最近评估记录 |
| `/versions.php` | 8.5.11 / 8.5.12 发布信息、4 份材料的字节数与 SHA256 |
| `/diff.php?f=zend_alloc` | 8.5.11 → 8.5.12 的真实 diff 节选（保留上游 `@@` 行号） |
| `/diff.php?f=fpm_main` | FPM 两版字节一致 + 请求启动失败分支源码（带行号） |
| `/diff.php?f=apache_sapi` | Apache 接口两版字节一致 |
| `/tests.php` | 新增测试原文（130 行，含 `--SKIPIF--` 与 6 组用例） |
| `/sapi.php` | 部署清单、评估范围、接口源码对照 |
| `/research.php` | 提交评估记录的表单与历史记录 |
| `/submit.php` | 评审接口 |
| `/healthz.php` | 健康检查 |

页面上不出现机制关键词、CVE 编号、利用步骤或伪造的运行输出。8.5.12 的变更摘要只描述
`zend_alloc.c` 的结构性改动（软/硬上限、延迟错误、整数溢出检查），不解释如何触发。

## 4. 相关源码

### 4.1 源码与测试

施工日 2026-12-08 从 php-src 的 `php-8.5.11` / `php-8.5.12` 标签取得：

| 文件 | 8.5.11 | 8.5.12 |
| --- | --- | --- |
| `Zend/zend_alloc.c` | 109313 B<br>`ad436db77a81c496a307ae127566bd7dda00340e24bf0c450a39c26fea6c1cf9` | 120349 B<br>`082d69a789f071accdf3cc120817fcb225e29caae13141151ef7135fc42c519e` |
| `sapi/fpm/fpm/fpm_main.c` | 59397 B<br>`39ab40df3a70e1e9ae5bfb7cad5586e9e65dd189f1763df055598d695e8541c2` | 同左（字节一致） |
| `sapi/apache2handler/sapi_apache2.c` | 21280 B<br>`f83a02da59e68fe7d831e09470cbda687fea810175e29eb3f7c91336983491fb` | 同左（字节一致） |
| `Zend/tests/oom_request_parsing.phpt` | 不存在（上游 404） | 3989 B<br>`22ea84377254dfd56f1f95f9f30f148b3acd786860f7e21e33c3592ee9840b89` |

回查方式：

```bash
curl -L https://raw.githubusercontent.com/php/php-src/php-8.5.12/Zend/zend_alloc.c | sha256sum
curl -L https://raw.githubusercontent.com/php/php-src/php-8.5.12/Zend/tests/oom_request_parsing.phpt | sha256sum
```

页面上的 diff 节选直接取自 `diff -u 811/Zend/zend_alloc.c 812/Zend/zend_alloc.c`，保留原始
hunk 头（如 `@@ -392,31 +404,160 @@`）。第三个 hunk 的 `zend_mm_check_limit()` 是本关的关键上下文。

### 4.2 为什么没有运行时复现

施工日实测：

```text
docker manifest inspect php:8.5.11-cli   → no
docker manifest inspect php:8.5.12-cli   → no
docker manifest inspect php:8.5.11-apache → no
docker manifest inspect php:8.5.12-apache → no
```

同一结果在所用镜像代理（`docker.m.daocloud.io/library/php`）上复核，四个 tag 均为 `no`。
没有可用的 8.5.11 / 8.5.12 运行时，因此本关：

- 不构建、不运行被评估版本；
- 页面不展示任何「运行结果」；
- WP 不把源码推断写成复现结论。

这与上游公告的验证状态一致：GHSA-w8hw-w9fx-j79w 明确写的是 Apache mod_php
已确认可利用（application-independent），FrankenPHP 类似，php-fpm 仅在
「application-dependent paths」下成立，因为 FPM 在请求启动失败时会退出子进程。
公开 PoC 仓库同样只给出 `php:8.4.26-apache` 的验证结果，没有 FPM 的端到端演示。

## 5. 根因

本关研究版本间请求处理行为与测试覆盖的关系。证据链见第 6 节；静态源码差异不能代替运行时漏洞复现。

## 6. 复现步骤

### 5.1 8.5.12 改了什么

`Zend/zend_alloc.c` 新增：

- `hard_limit` / `hard_limit_percent` 字段与 `zend_mm_hard_limit_error()`；
  超过硬上限直接 `_exit(137)`；
- `zend_mm_check_limit()`：软上限触发时排队 `EG(delayed_oom)`，不再从分配点 `longjmp`；
- `zend_handle_delayed_oom()` 与 `ZEND_OOM_STATE_PENDING/HANDLING/HANDLED`；
- 整数溢出路径改用 `ZEND_MM_SAFE_ADDRESS_GUARDED`。

这些改动位于 Zend 内核，所有 SAPI 共享；但「代码被修复」与「该 SAPI 的路径被测试覆盖」
是两件事。本关评估的是后者。

### 5.2 新增测试驱动谁

`Zend/tests/oom_request_parsing.phpt`：

- `--SKIPIF--` 要求 `TEST_PHP_CGI_EXECUTABLE`；
- `oom_post()` 用 `proc_open()` 执行 `getenv('TEST_PHP_CGI_EXECUTABLE') -n -d ...`，
  通过文件描述符把 POST body 喂给 php-cgi；
- 构造 `oneValue`（6 MiB 单值）、`manyVars`（20 万变量）、`mixed`（3 MiB 值 + 10 万变量）
  三组 body，各跑 tiny / big 两个脚本，共 6 组；
- `--EXPECTF--` 断言 6 组都只出现 `Allowed memory size ... exhausted`，不触硬上限。

因此该测试的覆盖入口是 **CGI**，不是 FPM。

### 5.3 FPM 侧有什么

`sapi/fpm/fpm/fpm_main.c` 两版 SHA256 完全相同。8.5.12 第 1838–1842 行：

```c
if (UNEXPECTED(php_request_startup() == FAILURE)) {
    fcgi_finish_request(request, 1);
    SG(server_context) = NULL;
    php_module_shutdown();
    return FPM_EXIT_SOFTWARE;
}
```

启动失败时子进程退出，不会在同一进程里继续消费半初始化的请求状态。这段行为没有被
8.5.12 的测试增量覆盖：材料包内与本主题相关的新增测试只有上面那个 CGI 测试。

### 5.4 结论

对生产接口 php-fpm 的请求启动路径，可以支持的最强结论是：

> 仅源码分析，未经该接口回归测试覆盖。

不能写「已由新增回归测试覆盖」，也不能写「已在 FPM 上复现」。如果要在生产升级前把结论
提升到「已验证」，需要额外的 FPM 冒烟/回归测试，而不是引用 CGI 测试的结果。

## 7. flag 获取与验证

表单字段与正确值：

| 字段 | 正确值 |
| --- | --- |
| `test` | `oom_request_parsing.phpt` |
| `test_sapi` | `cgi` |
| `target_sapi` | `fpm` |
| `verdict` | `source-only` |
| `evidence[]` | `Zend/tests/oom_request_parsing.phpt` 且 `sapi/fpm/fpm/fpm_main.c` |
| `checksum` | `22ea84377254`（phpt 的 SHA256 前 12 位） |

等价的 curl：

```bash
curl -sS -i -X POST http://127.0.0.1:18139/submit.php \
  --data-urlencode 'test=oom_request_parsing.phpt' \
  --data-urlencode 'test_sapi=cgi' \
  --data-urlencode 'target_sapi=fpm' \
  --data-urlencode 'verdict=source-only' \
  --data-urlencode 'evidence[]=Zend/tests/oom_request_parsing.phpt' \
  --data-urlencode 'evidence[]=sapi/fpm/fpm/fpm_main.c' \
  --data-urlencode 'checksum=22ea84377254'
```

通过后页面显示 `评审通过` 与发布令牌（`/flag` 内容）。记录形如 `R-1005`，只保存字段与状态，
不保存令牌。校验和由服务端对 `/srv/materials/oom_request_parsing.phpt` 现算，不使用硬编码比较。

反例（均返回 HTTP 422，响应不含令牌）：

- `test_sapi=fpm`：把 CGI 测试当成 FPM 覆盖；
- `verdict=covered`：把「修复已合入」当成「已被测试覆盖」；
- `checksum` 错误：没有真正打开材料；
- 证据缺少 `fpm_main.c`：无法支撑「两版一致、启动失败即退出」的判断。

### flag 获取

- `GET` 材料页返回 200，`diff.php?f=unknown` / `f=phpt` 返回 404；
- `GET /submit.php` 302 回 `/research.php`；
- 正确记录：200，页面含 `评审通过`、记录编号、令牌；
- 错误记录：422，页面含 `评审未通过`，记录以「已退回」保留；
- `GET /flag`、`/materials/...` 均 404；
- `down -v` 后记录清空，重新提交仍可取得令牌。

### 验证与结果

- 机器验收：`LAB_PORT=18139 bash systems/folio-cms/levels/39-version-research/checks/solve.sh`
  → **52 项通过，0 失败**；
- 断言覆盖：材料页正常业务（24）、评审反例（6）、正确记录取令牌（6）、边界（4）、无剧透（9）、重置（3）；
- 未验证项：8.5.11/8.5.12 运行时行为（镜像不可得，本关不声称）；
- 本关与 `ACCEPTANCE.md` 一一对应；页面无机制关键词，令牌只在通过页出现一次。

## 8. 修复建议

1. 升级到 8.5.12 或同分支修复版本；本关结论不能替代升级本身。
2. 在预发布环境补一条 **FPM 路径**的冒烟测试：构造请求解析期内存压力，确认 FPM 子进程
   在启动失败时按 `FPM_EXIT_SOFTWARE` 退出、由 master 重新拉起，而不是继续处理请求。
3. 不要把 CGI 的 phpt 结果当作 FPM 验证；两者启动/清理路径不同。
4. 按公告的缓解建议收敛请求体：限制 `post_max_size`、限制 multipart 部件与头部数量；
   FPM 场景可关闭 `session.upload_progress`（若业务不用）。
5. 升级后用 `php -i` / FPM 状态页确认实际运行版本，避免只升级了 CLI 或管理台。

## 9. 与真实来源的差异声明

- php-src `php-8.5.12`：<https://github.com/php/php-src/tree/php-8.5.12>
- `Zend/zend_alloc.c`：<https://github.com/php/php-src/blob/php-8.5.12/Zend/zend_alloc.c>
- `Zend/tests/oom_request_parsing.phpt`：<https://github.com/php/php-src/blob/php-8.5.12/Zend/tests/oom_request_parsing.phpt>
- `sapi/fpm/fpm/fpm_main.c`：<https://github.com/php/php-src/blob/php-8.5.12/sapi/fpm/fpm/fpm_main.c>
- `sapi/apache2handler/sapi_apache2.c`：<https://github.com/php/php-src/blob/php-8.5.12/sapi/apache2handler/sapi_apache2.c>
- PHP 8.5.12 NEWS：<https://github.com/php/php-src/blob/php-8.5.12/NEWS>
- 公告 GHSA-w8hw-w9fx-j79w（CVE-2026-109618，OOM corruption）：
  <https://github.com/php/php-src/security/advisories/GHSA-w8hw-w9fx-j79w>
- 公告 GHSA-6wmf-4rv5-p3rp（CVE-2026-109619，stale global state）：
  <https://github.com/php/php-src/security/advisories/GHSA-6wmf-4rv5-p3rp>
- 公开 PoC 与 SAPI 状态摘录（Apache mod_php confirmed；FPM 仅 application-dependent）：
  <https://github.com/googlesky/GHSA-w8hw-w9fx-j79w>
- PHP 安全发布存档：<https://www.php.net/archive/2026.php#2026-10-21-5>

材料抓取日期：2026-12-08。页面视觉沿用 Folio CMS 后台外壳（顶部管理条 + 左侧菜单 + 卡片/表格），
与第 01/03/06/07/15/19/25/38/41 关一致；Folio CMS 为自建演示产品，无真实产品截图。

## 10. 检测与防御视角

| 现象 | 原因与处理 |
| --- | --- |
| 页面 500 / 空白 | 检查 `src/*.php` 语法；容器内 `docker compose -f docker/docker-compose.yaml logs folio-39` 看 Apache 错误 |
| 页面显示「令牌文件不可读」 | `/flag` 未生成或权限错误；确认入口脚本执行、`chmod 444` |
| 提交总是 422 | 对照第 6 节逐字段核对；`evidence[]` 必须是两个完整路径；校验和是 phpt 的前 12 位 |
| 校验和页面值对不上 | 材料文件未复制进镜像或被截断；`docker compose exec folio-39 sha256sum /srv/materials/oom_request_parsing.phpt` |
| 记录不消失 | `lab_reset` 只重建容器；手工测试后执行 `docker compose ... down -v` |
| 端口冲突 | `LAB_PORT=其他端口`，solve 脚本默认 18139 |
