# Anvil Ops · 连接器管理

## 业务场景

Anvil Ops 运维中台的连接器管理台，负责给客服工作台挂接可插拔的连接器。

连接器以「探针页面」的形式交付：运维上传一个 `.jsp` 探针页面，平台把它放进控制台的探针目录，用内部请求跑一次健康探测，记录状态码、响应字节数和耗时，然后立即清理这个临时页面。探测只回报状态与体积，不回显响应内容。

管理台提供几张运维视图：连接器表（编号、探针路径、清理状态、最近探测结果）、过滤链（当前装入容器的过滤器及其 URL 映射）、清理计划（清理记录与遗留探针）、请求计数与服务状态。过滤器在应用启动时装进容器；之后即使来源页面被清理，已装入的过滤器仍在本应用内工作，直到容器重启。

## 访问方式

- `GET /manager/html/login`：登录（演示账号 `appdev` / `Anvil@2026`）
- `GET /manager/html`：连接器表、部署区、请求计数
- `POST /manager/html/deploy`：上传探针页面（`.jsp`）并执行健康探测
- `GET|POST /manager/html/connector?id=`：连接器详情与清理
- `GET /manager/html/filters`：过滤链
- `GET|POST /manager/html/cleanup`：清理计划
- `GET /manager/html/status`：服务状态
- `GET /manager/html/help`：部署说明
- `GET /healthz`：服务健康检查

## 目标

读取容器内 `/flag` 的内容，提交 `flag{...}` 形式的字符串。

平台只按后缀收探针页面，并且在执行过一次之后就清理掉它。
