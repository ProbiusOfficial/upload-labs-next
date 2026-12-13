# Loom Files 界面与实现来源

检索日期：2026-12-07。

## 来源固定

- File Browser 项目：https://github.com/filebrowser/filebrowser
- 固定版本：v2.32.0，tag commit 需以后续 release 校验为准；本证据只引用该 tag 下的文件。
- Sidebar：https://raw.githubusercontent.com/filebrowser/filebrowser/v2.32.0/frontend/src/components/Sidebar.vue ，HTTP 200。包含 My files、New folder、New file、Settings、Logout 和底部容量条。
- Breadcrumbs：https://raw.githubusercontent.com/filebrowser/filebrowser/v2.32.0/frontend/src/components/Breadcrumbs.vue ，HTTP 200。首页图标后以 chevron 分隔路径。
- Variables：https://raw.githubusercontent.com/filebrowser/filebrowser/v2.32.0/frontend/src/css/_variables.css ，HTTP 200。浅色：blue #2196f3、background #fafafa、surface #ffffff、正文 #6f6f6f；深色：background #141d24、surface #20292f。
- Header：https://raw.githubusercontent.com/filebrowser/filebrowser/v2.32.0/frontend/src/css/header.css ，HTTP 200。固定 4em 顶部条，白色/表面色底、底边和轻阴影。
- 官方后台截图：未取得。本实现只按上述源码的信息架构与色值原创绘制，不称截图复刻，不复制品牌 Logo 或官方文案。

## 31 关实现来源

- VNCTF 2023 BabyGo 作者题解：https://c1oudfl0w0.github.io/blog/2023/02/26/VNCTF2023 ，2026-12-07 取回，正文含完整 main.go。
- 原题为 Gin 会话下的 /tmp/<md5>/user.gob，上传目录 uploads/，/unzip?path= 拼入 filepath.Clean，ZIP 覆盖 user.gob 后 /backdoor 调用 goeval。
- 依赖源码：https://github.com/PaulXu-cn/goeval/blob/6a112934be240f8248928b32bf465bfc4455c667/eval.go 。
- 固定 commit：6a112934be240f8248928b32bf465bfc4455c667，2021-06-05。真实实现把 import 字符串拼入 Go 源，再调用 go run。
- 赛题运行版本未固定。本实现只锁依赖 commit，不声称与原赛事镜像逐字节相同。

## 业务改编

Loom Files 是原创文件协作台，不冒称 File Browser 或 VNCTF 原始产品。本关把原题的三个阶段保留为快照上传、工作区恢复、集成检查。ZIP 内每个条目的名称仍须是安全相对路径，但恢复目标目录的拼接接受 ..。只使用容器内 /data、/tmp 与 /flag，无宿主敏感目录。
