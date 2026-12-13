单容器变体复用 `../15-static-cgi/src/` 的业务代码；`docker/` 下是本变体的 httpd/PHP-FPM 合并构建与启动脚本。容器内 PHP-FPM 监听 127.0.0.1:9000，真实 Apache 2.4.49 监听 80 并对外暴露。
