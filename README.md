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

文件上传漏洞靶场：44 个编号展开 45 个场景，归入 11 个应用系统；其中 39 个非 Windows 场景已实现，6 个 Windows 场景暂缓。每个系统有独立的业务前端（对齐真实产品的信息架构与视觉语言），每个关卡是一次真实业务动作里的上传链路缺陷。

规格来源：`docs/reference/PLAN.md`（44 关列表）与 `docs/reference/文件上传漏洞进化史研究报告.md`（攻击面演进主线）。

## 目录

```
docs/            规格：关卡总表、系统与前端锚点、证据、公约
systems/         10 个已实现的系统目录（11 个系统中 Pivot Portal 的 4 关为 Windows 场景，暂缓）
  <system>/shell/        该系统的共享布局与静态资源
  <system>/levels/<NN>-<slug>/
      meta.yaml          Ktesis 元数据（39 关 + 9 个单容器变体）
      statement.md       业务题面
      writeup.md         十节 WriteUp
      docker/            Dockerfile、docker-compose.yaml、docker-entrypoint.sh、build.json
      src/               关卡源码与内部测试素材
      attachments/       选手可下载素材
      checks/            验收脚本与健康检查
challenges/jeopardy/upload-labs-next/  本地按需重建的相对软链接（不入仓）
CATALOG.json     Ktesis 生成的派生目录
config.yaml      Ktesis 工作区配置
TAXONOMY.yaml    Ktesis 标签词表
infra/link_challenges.sh  本地重建 Ktesis 关卡软链接
infra/build.sh   构建全部镜像
infra/test.sh    逐关验收
```

## 跑一关

39 个非 Windows 关卡与 9 个单容器变体均已采用 Ktesis 六件套结构。共享 `shell/` 仍在系统目录；01 的 Docker 构建上下文是 `systems/folio-cms`，镜像入口为容器 80 端口。以 01 为例：

```bash
cd systems/folio-cms/levels/01-media-library
LAB_FLAG="flag{local_$(openssl rand -hex 16)}" docker compose -f docker/docker-compose.yaml up -d --build
bash checks/smoke.sh
docker compose -f docker/docker-compose.yaml down -v
```

Ktesis 工作区根为本仓库。`challenges/` 下指向关卡原目录的相对软链接不入仓；clone 后如需 Ktesis 工作区，运行 `bash infra/link_challenges.sh` 在本地重建（可重复运行）。`CATALOG.json` 由 Ktesis 的 `tools/merge_workspace_challenges.py --workspace <本仓库路径>` 生成。设置 `KTESIS_WORKSPACE` 为本仓库路径即可加载题库；本项目没有独立原始备份，无需设置 `KTESIS_ARCHIVE`。动态 flag 通过 `PALA_FLAG` 注入；本地可用 `LAB_FLAG`，未注入则入口拒绝启动。

## 加一关的检查表

1. 在 `docs/systems.md` 找到所属系统，确认该系统的前端锚点证据已落盘（证据为「待取」时先取证）。
2. 复用该系统的 `shell/`，只写业务模块；页面必须能走通一条真实业务链路。
3. 页面输出零剧透（`docs/conventions.md` 第 2 条），机制只写进 `writeup.md`。
4. 写 `solve.sh`，断言正常业务、预期解、反例、无剧透、重置。
5. 写 `statement.md`（业务口吻）与 `writeup.md`（10 节模板）。
6. `infra/test.sh` 全绿才算完成；`docs/level-index.md` 状态改为「已测试」。

## 状态

见 `docs/level-index.md`。39 个非 Windows 关卡与 9 个单容器变体均已采用 Ktesis 六件套结构；本地运行 `bash infra/link_challenges.sh` 可在 `challenges/jeopardy/upload-labs-next/` 重建指向各关原目录的相对软链接，`CATALOG.json` 共 48 条。01 样板端到端复跑 23 项；9 个变体全部实测通过：09=15、11=30、12=31、13=37、14=27、15=18、19=26、37=50、43=64。39 关与 9 个变体均通过各自 `solve.sh` 验收；抽查 01/08/17A/41/29/37-singleContainer 全绿。

## 多服务关与 29

09/11/12/13/14/15/19/37 保留原多服务关，并在同级增加 `<NN>-<slug>-singleContainer` 单镜像变体，业务链路不变，9 个变体均已实测通过。43（原关四组件本就是同进程逻辑分区）同样提供 `43-final-exam-singleContainer` 独立打包变体；37 与 43 的修复/对照容器不随单镜像变体携带。

29 与 36 采用 check→flag 判定（分别为 54、47 项断言）；资源耗尽量化口径与 CVE“待复现”声明不变。

涉及 Windows 的 04、05、16、17B、33、34 暂缓（含语义模拟替代），保留编号与研究材料，见 `docs/windows-pause.md`；其余关卡继续实施。

## 许可

双协议：代码（Dockerfile、应用源码、脚本）采用 MIT；题面、WriteUp、文档与研究材料采用 CC BY-SA 4.0。两份条款都收录在 `LICENSE`。

## 实现范围

39 个非 Windows 场景已实现；09/11/12/13/14/15/19/37/43 同时提供 `singleContainer` 单镜像变体（43 的原多组件目录保留）。29、36 采用 check→flag 判定。暂缓的 6 个 Windows 场景（04、05、16、17B、33、34）不在本次开源范围内。
