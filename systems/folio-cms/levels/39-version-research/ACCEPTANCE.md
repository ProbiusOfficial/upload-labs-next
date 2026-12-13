# 第 39 关验收标准（研究关）

本文件在实施前落盘，作为第 39 关的验收依据。第 39 关是**研究关**，不是运行时复现关：
截至 2026-12-08，PHP 8.5.11 / 8.5.12 的官方容器镜像在 Docker Hub 与所用镜像代理均无对应 tag
（实测 `8.5.11-cli`、`8.5.12-cli`、`8.5.11-apache`、`8.5.12-apache` 全部为 `no`），
因此本关不能、也不会声称在 8.5.11 上复现任何运行时行为。

本关的交付物是「可回查的源码级研究结论」：玩家对比 8.5.11 → 8.5.12 的真实源码与测试增量，
判断生产接口（php-fpm）的请求启动路径是否被 8.5.12 的新增回归测试覆盖，并按评审要求提交记录。

## A. 材料可回查

1. 页面列出的每份源码材料包含：上游仓库路径、PHP 版本 tag、字节数、SHA256。
2. 上述 SHA256 可用
   `curl -L https://raw.githubusercontent.com/php/php-src/php-8.5.12/<path> | sha256sum`
   复算一致；8.5.11 同理。已实测值：
   - `Zend/zend_alloc.c` 8.5.11：109313 字节，`ad436db77a81c496a307ae127566bd7dda00340e24bf0c450a39c26fea6c1cf9`
   - `Zend/zend_alloc.c` 8.5.12：120349 字节，`082d69a789f071accdf3cc120817fcb225e29caae13141151ef7135fc42c519e`
   - `sapi/fpm/fpm/fpm_main.c` 8.5.11 / 8.5.12：59397 字节，两版同为
     `39ab40df3a70e1e9ae5bfb7cad5586e9e65dd189f1763df055598d695e8541c2`
   - `sapi/apache2handler/sapi_apache2.c` 8.5.11 / 8.5.12：21280 字节，两版同为
     `f83a02da59e68fe7d831e09470cbda687fea810175e29eb3f7c91336983491fb`
   - `Zend/tests/oom_request_parsing.phpt` 8.5.12：3989 字节，
     `22ea84377254dfd56f1f95f9f30f148b3acd786860f7e21e33c3592ee9840b89`
3. 页面展示的 diff hunk 保留上游 `@@` 行号；可用两个 tag 的对应文件执行 `diff -u` 复算。
4. 新增测试 `Zend/tests/oom_request_parsing.phpt` 以原文展示，`--SKIPIF--` 使用
   `TEST_PHP_CGI_EXECUTABLE`；8.5.11 的同一路径在上游不存在（404）。

## B. 研究结论可由材料推出

5. 8.5.12 的测试增量中，与本主题相关的仅 `Zend/tests/oom_request_parsing.phpt` 一个；
   该测试通过 `proc_open` 驱动 `php-cgi`，不经过 php-fpm。
6. `sapi/fpm/fpm/fpm_main.c` 在 8.5.11 与 8.5.12 之间字节一致；其中
   `php_request_startup() == FAILURE` 分支（8.5.12 第 1838–1842 行）执行
   `php_module_shutdown()` 并 `return FPM_EXIT_SOFTWARE`，即启动失败时子进程退出。
7. 因此「FPM 请求启动路径已由回归测试验证」不成立；可支持的结论只有
   「仅源码分析，未经该接口的回归测试覆盖」。

## C. 提交与判定

8. 正确记录必须同时满足：
   - `test` = `oom_request_parsing.phpt`
   - `test_sapi` = `cgi`
   - `target_sapi` = `fpm`
   - `verdict` = `source-only`
   - `evidence` 同时包含 `Zend/tests/oom_request_parsing.phpt` 与 `sapi/fpm/fpm/fpm_main.c`
   - `checksum` = 该 phpt 文件 SHA256 的前 12 位十六进制字符（`22ea84377254`）
9. 以下记录必须被拒绝并返回未通过：测试接口填 `fpm`、结论填 `covered`、
   证据缺少上述任一文件、校验和不匹配。
10. 评审通过后接口返回 `/flag` 内容，研究记录落盘；`down -v` 重建后记录清空、flag 仍可再次获得。

## D. 无剧透与呈现

11. 玩家可见页面通过 `lab_spoiler` 扫描（不出现机制关键词）。
12. 页面不出现伪造的 8.5.11/8.5.12 运行输出，不出现「已复现」字样；运行时候选镜像不可得一事在页面上明示。
13. 页面按 Folio CMS 后台风格呈现（顶部管理条、左侧菜单、卡片与表格），业务为「系统更新 / 升级评估」。

## E. 边界声明

14. 不声称复现 CVE-2026-109618 / CVE-2026-109619；不提供 FPM 利用代码；不把 Apache mod_php 的
    公告结论套用到 FPM。
15. WriteUp 必须写明：研究关性质、材料来源与抓取日期、不可得镜像的实测结果、
    FPM 路径未被测试覆盖的推断链、以及「本关不是 8.5.12 行为复现」。
