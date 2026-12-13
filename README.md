长期以来，安全教学领域对文件上传漏洞的认知和训练，仍高度依赖以早期 PHP 环境为核心的传统靶场。
这类靶场在特定的历史阶段起到了极佳的启蒙作用，但其设计逻辑大多停留在前端校验、MIME 伪造、后缀黑白名单绕过、%00 截断、.htaccess/.user.ini 配置覆盖以及二次渲染等应用层表层技巧上，核心思路始终围绕“如何绕过过滤并直接落地一个可执行脚本”。
然而，近年来无论是在真实攻防对抗还是 CTF 赛题中，文件上传漏洞的形态已经发生了巨大的变化。
随着应用层基础防御的普遍加固，攻击面正持续向架构深处下沉，利用方式也由单点绕过演变为多层级协同的复合型威胁：
在中间件与运行时环境层面，编码路径穿越、语言标准库在路径规范化上的语义差异，以及容器生命周期与部署特性频频成为新的突破口；在组件与业务链条层面，围绕压缩包解压的攻击（如软链接跨目录读写、Polyglot 多态文件构造以及归档头解析器的语义分歧）逐渐常态化，上传点更常常作为入口与反序列化、模板注入（SSTI）或原型链污染形成跨漏洞联动；
在防御对抗层面，WAF 与后端服务器之间在字符集解码、重复参数取值、文件名规范化顺序上的细微差池，已成为绕过安全边界的关键；
而更前沿的威胁甚至已经彻底脱离了“上传恶意脚本”的传统范畴，转而通过合法格式的文件直接击穿下游图像处理库与文档转换组件（如 Ghostscript 沙箱逃逸、ImageMagick 策略绕过），乃至触发语言运行时本身的内存安全漏洞，并在后渗透阶段以无文件内存马的形式实现持久化驻留。
面对上述从应用表层向底层依赖、解析器差异与运行时机制的全面演进，仍停留在旧式 PHP 绕过范式的传统靶场，已难以还原现代 Web 架构下全链路、多组件的真实风险。
upload-labs-next的目的是消除“上传即传马”的惯性思维，将近年来面对的新问题系统性地纳入练习体系，希望这个靶场能帮到你。

---

# upload-labs-next

[![License: MIT + CC BY-SA 4.0](https://img.shields.io/badge/license-MIT%20%2B%20CC%20BY--SA%204.0-blue.svg)](LICENSE)
[![Levels](https://img.shields.io/badge/levels-39%2B9%20variants-orange.svg)](#关卡总表)
[![Docker](https://img.shields.io/badge/docker-compose-2496ED?logo=docker&logoColor=white)](#快速开始)

文件上传漏洞进阶靶场：44 个编号展开 39 个场景与 9 个单容器变体，归入 11 个业务系统；每一关都是一次真实业务动作里的上传链路缺陷。

## ⚠️ 安全警告

本仓库是**故意包含漏洞**的教学环境，仅用于授权范围内的安全学习与研究。

- 只能在本地或隔离网络中运行；
- 禁止部署到公网、生产环境或任何可被未授权访问的地址；
- 运行关卡即会暴露真实的上传与执行链路，请自行承担环境隔离责任。

## 界面预览

<p align="center">
  <img src="assets/folio-cms-01-media-library.png" width="49%" alt="Folio CMS 01 媒体库">
  <img src="assets/lantern-cloud-08-config-import.png" width="49%" alt="Lantern Cloud 08 配置导入">
</p>
<p align="center">
  <img src="assets/quire-docs-23-bulk-import.png" width="70%" alt="Quire Docs 23 批量导入">
</p>

## 快速开始

需要 Docker 与 Docker Compose v2。以 01 媒体库为例：

```bash
cd systems/folio-cms/levels/01-media-library

# LAB_FLAG 是本地运行标记，自定义即可；未注入时入口拒绝启动
LAB_FLAG="readme-demo" docker compose -f docker/docker-compose.yaml up -d --build

# 浏览器打开 http://127.0.0.1:8081/ 进入媒体库

# 结束后清理容器与数据卷
docker compose -f docker/docker-compose.yaml down -v
```

端口冲突时用 `LAB_PORT=18081` 覆盖。每关的 `statement.md` 是业务题面，`writeup.md` 是完整的根因分析与复现步骤。

## 关卡总表

39 个关卡与 9 个单容器变体，编号链接到对应题面。变体紧随原关卡列出，业务链路与原关一致，仅打包为单镜像。

| 编号 | 标题 | 所属系统 | 漏洞类型 |
|---|---|---|---|
| [01](systems/folio-cms/levels/01-media-library/statement.md) | 媒体库 | Folio CMS | 信任客户端声明的 MIME 类型，原始文件名直接落盘执行 |
| [02](systems/folio-cms/levels/02-theme-market/statement.md) | 主题市场 | Folio CMS | 扩展名黑名单漏掉 `.php5`，与 Apache 实际执行集合不一致 |
| [03](systems/folio-cms/levels/03-plugin-config/statement.md) | 插件配置 | Folio CMS | 允许上传 `.htaccess` 且目录开启配置覆盖，任意后缀被绑定为 PHP |
| [06](systems/folio-cms/levels/06-instant-upload/statement.md) | 素材秒传 | Folio CMS | 暂存文件先落进 Web 根，约 900 ms 后才做内容校验 |
| [07](systems/folio-cms/levels/07-cover-studio/statement.md) | 封面工坊 | Folio CMS | 只校验图片头，保存名取自客户端，图片尾部可追加 PHP 代码 |
| [08](systems/lantern-cloud/levels/08-config-import/statement.md) | 配置导入 | Lantern Cloud | 放行 XML 派生扩展名，预览未转义且管理员审核器同源执行 |
| [09](systems/folio-cms/levels/09-feedback/statement.md) | 反馈表单 | Folio CMS | 前置检查与后端 `trim()` 对文件名尾部空白的规范化不一致 |
| [09](systems/folio-cms/levels/09-feedback-singleContainer/statement.md) | 反馈表单（单容器） | Folio CMS | 同 09：尾部空白规范化差异；单镜像打包 |
| [10](systems/lantern-cloud/levels/10-avatar-upload/statement.md) | 头像上传 | Lantern Cloud | MIME 参数未剥离触发扩展名回退，审核器同源执行 HTML |
| [11](systems/lantern-cloud/levels/11-file-hosting/statement.md) | 文件托管 | Lantern Cloud | 网关与入库对 `filename*` 字符集解码不一致，检查名≠落盘名 |
| [11](systems/lantern-cloud/levels/11-file-hosting-singleContainer/statement.md) | 文件托管（单容器） | Lantern Cloud | 同 11：`filename*` 解码差异；单镜像打包 |
| [12](systems/lantern-cloud/levels/12-multi-upload/statement.md) | 批量上传 | Lantern Cloud | busboy 取首个 `filename`、hapi 取末个，预检与入库各自为政 |
| [12](systems/lantern-cloud/levels/12-multi-upload-singleContainer/statement.md) | 批量上传（单容器） | Lantern Cloud | 同 12：重复 `filename` 取值差异；单镜像打包 |
| [13](systems/lantern-cloud/levels/13-chunked-upload/statement.md) | 大文件分片 | Lantern Cloud | 网关把引号算进 boundary，0 部件即放行；合并信任首片名 |
| [13](systems/lantern-cloud/levels/13-chunked-upload-singleContainer/statement.md) | 大文件分片（单容器） | Lantern Cloud | 同 13：boundary 解析差异；单镜像打包 |
| [14](systems/lantern-cloud/levels/14-cdn-origin/statement.md) | CDN 回源 | Lantern Cloud | `location /cdn` 缺目录边界，`alias` 拼接让 `cdn..` 穿越 |
| [14](systems/lantern-cloud/levels/14-cdn-origin-singleContainer/statement.md) | CDN 回源（单容器） | Lantern Cloud | 同 14：`alias` 路径拼接穿越；单镜像打包 |
| [15](systems/folio-cms/levels/15-static-cgi/statement.md) | 静态资源 | Folio CMS | Apache 2.4.49 `.%2e` 穿越把 CGI 处理器带到上传目录 |
| [15](systems/folio-cms/levels/15-static-cgi-singleContainer/statement.md) | 静态资源（单容器） | Folio CMS | 同 15：`.%2e` 穿越执行 CGI；单镜像打包 |
| [17A](systems/anvil-ops/levels/17A-ticket-attach/statement.md) | 工单附件 | Anvil Ops | 未认证接口让 `realFileType` 定扩展名、`fileId` 定落盘路径 |
| [18](systems/anvil-ops/levels/18-batch-import/statement.md) | 批量导入 | Anvil Ops | 同步包自带清单的 `script=` 被当作授权直接执行 |
| [19](systems/folio-cms/levels/19-link-import/statement.md) | 链接导入 | Folio CMS | 只校验首个 URL，302 后取回 `cover.php` 原样落盘执行 |
| [19](systems/folio-cms/levels/19-link-import-singleContainer/statement.md) | 链接导入（单容器） | Folio CMS | 同 19：302 后取回脚本落盘；单镜像打包 |
| [20](systems/anvil-ops/levels/20-app-deploy/statement.md) | 应用部署 | Anvil Ops | 发布沙箱只是 URL 命名空间，WAR 与容器同进程同权限 |
| [21](systems/anvil-ops/levels/21-custom-mapping/statement.md) | 自定义映射 | Anvil Ops | 审计只按扩展名拦 JSP，`web.xml` 可把 `.txt` 映射给 Jasper |
| [22](systems/anvil-ops/levels/22-session-refresh/statement.md) | 会话与刷新 | Anvil Ops | 快照目录被设为应用根，刷新失败留存的会话文件被当 JSP 执行 |
| [23](systems/quire-docs/levels/23-bulk-import/statement.md) | 批量导入 | Quire Docs | ZIP 成员名未拒绝 `..`，拼进上传目录形成任意文件写 |
| [24](systems/quire-docs/levels/24-backup-restore/statement.md) | 备份恢复 | Quire Docs | tar 成员未过滤 `..` 且保留符号链接，备份解引用读出目标文件 |
| [25](systems/folio-cms/levels/25-directory-sync/statement.md) | 目录同步 | Folio CMS | tar 解包保留符号链接，第二段包沿链接写入可执行目录 |
| [26](systems/quire-docs/levels/26-format-convert/statement.md) | 格式转换包 | Quire Docs | `is_zipfile` 与 patool 判定不同，多义归档被按 tar 解包 |
| [27](systems/ingot-repo/levels/27-ingest-scan/statement.md) | 入库扫描 | Ingot Repo | PAX 声明 size 与 ustar 基头不一致，预检与扫描器看到两份条目清单 |
| [28](systems/ingot-repo/levels/28-index-rebuild/statement.md) | 索引重建 | Ingot Repo | 旧版 tar-rs 按基头 size 推进，隐藏符号链接条目被索引落盘 |
| [29](systems/quire-docs/levels/29-asset-pack/statement.md) | 素材打包 | Quire Docs | 配额只看压缩后大小，解压体积无上限（压缩炸弹） |
| [30](systems/quire-docs/levels/30-file-list/statement.md) | 文件列表 | Quire Docs | 归档文件名未转义拼进 Jinja 模板，触发服务端模板注入 |
| [31](systems/loom-files/levels/31-config-snapshot/statement.md) | 配置快照 | Loom Files | 恢复目录可 `..` 离开收件箱，覆盖账号资料后触发 goeval 执行 |
| [32](systems/lantern-cloud/levels/32-metadata-sync/statement.md) | 元数据同步 | Lantern Cloud | `__proto__` 写进 `Object.prototype`，作业从原型链读命令执行 |
| [35](systems/darkroom-studio/levels/35-filter-template/statement.md) | 滤镜模板 | Darkroom Studio | ImageMagick `@<路径>` 属性展开读取任意文件 |
| [36](systems/quire-docs/levels/36-pdf-preview/statement.md) | PDF 预览 | Quire Docs | 文档预览管线的 Ghostscript 沙箱边界（研究关） |
| [37](systems/prism-delivery/levels/37-outbound-share/statement.md) | 对外分享 | Prism Delivery | `-dNOSAFER` 下 PostScript 操作符读任意文件，stdout 当日志展示 |
| [37](systems/prism-delivery/levels/37-outbound-share-singleContainer/statement.md) | 对外分享（单容器） | Prism Delivery | 同 37：`-dNOSAFER` 读文件；单镜像打包 |
| [38](systems/folio-cms/levels/38-resumable/statement.md) | 断点续传 | Folio CMS | 上传进度在业务代码前写入 Web 根内的会话文件，被当 PHP 执行 |
| [39](systems/folio-cms/levels/39-version-research/statement.md) | 系统更新 | Folio CMS | 版本差异与测试覆盖研究：从源码与测试判断修复范围 |
| [40](systems/anvil-ops/levels/40-connector-console/statement.md) | 连接器管理 | Anvil Ops | 探针 JSP 反射注入过滤器，文件删除后过滤器仍驻留请求链路 |
| [41](systems/folio-cms/levels/41-opcache/statement.md) | 缓存预热 | Folio CMS | OPcache 缓存目录在 Web 根内，编译产物中的字符串字面量可下载 |
| [42](systems/nightshift-agent/levels/42-cron-jobs/statement.md) | 定时任务 | Nightshift Agent | 用户命令按 root 写入系统级 crontab，配置与调度无边界 |
| [43](systems/arena/levels/43-final-exam/statement.md) | 综合考核 | Arena | 四个站点各有一处解析或信任边界缺陷，串联成综合考核 |
| [43](systems/arena/levels/43-final-exam-singleContainer/statement.md) | 综合考核（单容器） | Arena | 同 43：四站点综合链路；单镜像打包 |
| [44](systems/lantern-cloud/levels/44-svg-thumb/statement.md) | 缩略图生成 | Lantern Cloud | SVG 外部实体展开读取本地文件并回显 |

编号 04、05、16、17B、33、34 涉及 Windows / IIS 场景，暂缓实现，不在本仓库内。Pivot Portal 的 04/05/33/34 全部在此列，因此表中只出现 10 个系统。

## 目录结构

```
systems/
  <system>/
    shell/                  该系统的共享布局与静态资源
    levels/<NN>-<slug>/
      meta.yaml             关卡归档元数据
      statement.md          业务题面
      writeup.md            十节 WriteUp：链路、根因、复现
      docker/               Dockerfile、compose 与入口脚本
      src/                  关卡源码与种子素材
      attachments/          选手可下载素材
      checks/               验收脚本与健康检查
assets/                     README 截图
```

每关采用统一的六件套结构；同一系统的关卡共享 `shell/`，只替换业务模块。

## 贡献

欢迎提交 Issue 与 PR。新增或修改关卡时，请复用所属系统的 `shell/` 与前端风格；题面只描述业务动作，不出现解法提示；机制与复现步骤写进 `writeup.md`，并附上可重复执行的 `checks/` 验收脚本。

## License

双协议：

- 代码（Dockerfile、应用源码、脚本）：MIT
- 题面、WriteUp 与文档：CC BY-SA 4.0

两份条款均收录于 [LICENSE](LICENSE)。
