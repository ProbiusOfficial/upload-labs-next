单容器变体复用 `../13-chunked-upload/src/` 的业务代码与 `../13-chunked-upload/docker/nginx/gate.js`；nginx 入口配置与启动脚本位于本目录 `docker/` 下。容器内 Apache/PHP 监听 80（交付站点），Node 上传服务监听 8090，nginx + njs 网关监听 8080，对外只暴露 8080。
