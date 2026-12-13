单容器变体复用 `../37-outbound-share/src/prism.py` 的业务代码，本目录 `src/prism.py` 在其上增加 `BASE_PATH` 路径前缀（页面内站内绝对链接与 POST 跳转统一加前缀）。

四站点在同一容器内以四个进程运行：打印 8081（前缀 `/print`）、邮件 8082（`/mail`）、Wiki 8083（`/wiki`）、样例 8084（`/lab`）；`docker/gateway.py` 监听 8080 对外，按前缀剥除后转发，并在 `/` 提供四站入口页。数据目录按站点分开（`/data/prism/<site>/jobs`）。
