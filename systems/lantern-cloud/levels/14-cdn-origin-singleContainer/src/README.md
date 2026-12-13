单容器变体复用 `../14-cdn-origin/src/` 的业务代码；nginx 边缘节点配置与启动脚本位于本目录 `docker/` 下。容器内 Node 应用监听 8090，nginx 监听 80 并对宿主暴露；边缘静态路径为同源 `/cdn-edge`。
