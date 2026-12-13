# 动态 Filter 注册驻留取证（40 关依据）

检索/实测日期：2026-12-08（本机 UTC）。环境：`tomcat:9.0-jdk17-temurin`（Apache Tomcat/9.0.120），宿主 Linux，容器内 root。测试用临时容器，测后已删除。

## 1. 机制

“Filter 型内存驻留”指的是：一段已获得执行能力的代码（本关是探针页面）在运行期把一个新的 Filter 注册进**另一个已经在运行的 context**，此后即使宿主 context/文件被删除，过滤器仍随该 context 的 `filterConfigs` 生效，直到容器重启。

`ServletContext.addFilter` 在 context 已启动后会抛 `IllegalStateException`（Servlet 规范：只能在 context 初始化阶段注册），所以运行期注册要走容器内部结构：

1. `FilterDef`（`org.apache.tomcat.util.descriptor.web.FilterDef`）：name + filter 实例 + filterClass；
2. `FilterMap`：把 filter name 映射到 `/*`；
3. `ApplicationFilterConfig`：把 FilterDef 包装成运行期配置；
4. 写入 `StandardContext.filterConfigs`（private final Map），并调用 `addFilterDef` / `addFilterMap`，使 `ApplicationFilterFactory` 在构建链时能找到它。

跨 context 的定位方式（不需要 `crossContext="true"`）：

```java
StandardContext self = /* 反射：ApplicationContextFacade.context.context */;
Host host = (Host) self.getParent();
StandardContext target = (StandardContext) host.findChild("");   // ROOT
```

## 2. 本机实测

环境：`webapps/ROOT/index.jsp`（输出 `home`）、`webapps/conn/inject.jsp`（在 JSP 声明里定义一个 Filter 类 `F`，并把它注入 ROOT）。

### 2.1 同 context 注入（先验证 API 可行）

```
GET /inject.jsp  -> injected; defs=2 maps=2
GET /index.jsp   -> [INJECTED]home
```

### 2.2 跨 context 注入（/conn -> ROOT）

```
GET /conn/inject.jsp -> self=/conn root= injected into ROOT from
GET /index.jsp       -> [XCTX]home
```

期间遇到的一个真实坑：`StandardContext.filterConfigs` 是 `private final`，`getDeclaredField(...).get(ctx)` 前必须 `setAccessible(true)`，否则报
`java.lang.IllegalAccessException: ... cannot access a member of class org.apache.catalina.core.StandardContext with modifiers "private final"`。

### 2.3 宿主 context 被卸载后仍驻留

```
rm -rf webapps/conn        （Host 后台扫描把 /conn 卸载）
INFO HostConfig.undeploy Undeploying context [/conn]

GET /conn/inject.jsp  -> 404
GET /index.jsp        -> [XCTX]home      ← 过滤器仍生效
```

### 2.4 容器重启后消失

```
docker restart t40
GET /index.jsp -> home
```

### 2.5 附带实测：JSP 文件删除后的一段时间内仍可被请求

```
rm webapps/ROOT/inject.jsp
GET /inject.jsp -> 200（Jasper 复用 work 下已编译的 wrapper）
docker restart 后同一 URL -> 404
```

这条与“过滤器驻留”是两条不同的驻留路径。本关的探针页面因此不放在可猜的 URL 上（部署到随机名字的临时连接器目录，探测后立即卸载并删除），关卡断言只针对 Filter 驻留。

## 3. 证据边界

- 机制是 Tomcat 内部结构（`FilterDef`/`FilterMap`/`filterConfigs`），**不是 Servlet 规范的公开 API**；Tomcat 9.0.120 实测可用，Tomcat 10/11 未测（包名与内部结构可能变化）。
- 本关是自建“连接器管理台”，不声称复现某个产品漏洞；FreeBuf 报告 [72] 与 Tomcat 源码只作为“Filter 型内存驻留”这一现象的背景参考。
- 未测试：Filter 型以外（Servlet 型、Valve 型、Listener 型）的内存驻留；也未测试在 `securityManager` 或 JPMS 强封装下的可用性。
