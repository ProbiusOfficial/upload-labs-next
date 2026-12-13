package appx;

import java.io.IOException;
import org.apache.catalina.Session;
import org.apache.catalina.core.StandardContext;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** 控制台首页：应用表 + 会话表 + 刷新策略速览。 */
public class ConsoleServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String user = Auth.user(req);
        if (user == null) {
            resp.sendRedirect("/manager/html/login");
            return;
        }
        StandardContext ctx = Ctx.self(getServletContext());
        Session[] sessions = Store.sessions(ctx);
        StringBuilder b = new StringBuilder();
        b.append("<table class=\"grid\"><tr>").append(Page.bar("应用", 5)).append("</tr>");
        b.append("<tr><th>路径</th><th>版本</th><th>运行状态</th><th>会话数</th><th>命令</th></tr>");
        b.append("<tr class=\"running\"><td class=\"row-left\" width=\"26%\">/</td><td class=\"row-center\">未指定</td>")
                .append("<td class=\"row-center\">true</td><td class=\"row-center\">").append(sessions.length).append("</td>")
                .append("<td class=\"row-center\"><small><form class=\"inline\" method=\"post\" action=\"/manager/html/reload\">")
                .append("<input type=\"submit\" value=\"刷新\"></form> ")
                .append("<a href=\"/manager/html/session\">会话详情</a></small></td></tr></table>");

        b.append("<table class=\"grid\"><tr>").append(Page.bar("会话", 6)).append("</tr>");
        b.append("<tr><th>编号</th><th>用户</th><th>创建时间</th><th>最近访问</th><th>属性数</th><th>命令</th></tr>");
        if (sessions.length == 0) {
            b.append("<tr><td class=\"row-left\" colspan=\"6\"><small>当前没有活跃会话。</small></td></tr>");
        }
        for (Session s : sessions) {
            String id = s.getId();
            javax.servlet.http.HttpSession hs = s.getSession();
            int attrs = hs == null ? 0 : java.util.Collections.list(hs.getAttributeNames()).size();
            b.append("<tr><td class=\"row-left\"><small title=\"").append(Page.esc(id)).append("\">")
                    .append(Page.esc(id.length() > 12 ? id.substring(0, 12) + "…" : id)).append("</small></td>")
                    .append("<td class=\"row-left\"><small>").append(Page.esc(String.valueOf(hs == null ? "" : hs.getAttribute("display")))).append("</small></td>")
                    .append("<td class=\"row-left\"><small>").append(Page.time(s.getCreationTime())).append("</small></td>")
                    .append("<td class=\"row-left\"><small>").append(Page.time(s.getLastAccessedTime())).append("</small></td>")
                    .append("<td class=\"row-center\"><small>").append(attrs).append("</small></td>")
                    .append("<td class=\"row-center\"><small><a href=\"/manager/html/session\">查看</a></small></td></tr>");
        }
        b.append("</table>");

        b.append("<table class=\"grid\"><tr>").append(Page.bar("刷新策略", 2)).append("</tr>")
                .append("<tr><td class=\"row-left\" width=\"26%\"><small>快照文件名</small></td><td class=\"row-left\"><small>")
                .append(Page.esc(Store.pathname(ctx).isEmpty() ? "未启用" : Store.pathname(ctx))).append("</small></td></tr>")
                .append("<tr><td class=\"row-left\"><small>自动刷新</small></td><td class=\"row-left\"><small>")
                .append(ctx.getReloadable()).append("</small></td></tr>")
                .append("<tr><td class=\"row-left\"><small>应用目录</small></td><td class=\"row-left\"><small>")
                .append(Page.esc(Ctx.host(ctx).getAppBase())).append("</small></td></tr>")
                .append("<tr><td class=\"row-left\"><small>快照状态</small></td><td class=\"row-left\"><small>")
                .append(Page.esc(Store.snapshotState(ctx))).append("</small></td></tr>")
                .append("<tr><td class=\"row-center\" colspan=\"2\"><small><a href=\"/manager/html/policy\">修改刷新策略</a></small></td></tr>")
                .append("</table>");

        b.append("<table class=\"grid\"><tr>").append(Page.bar("会话扩展", 2)).append("</tr>")
                .append("<tr><td class=\"row-left\" colspan=\"2\"><small>扩展包用于自定义会话快照的写入格式，放入应用的 <code>WEB-INF/lib</code> 后由容器自动刷新加载。</small>")
                .append("<form method=\"post\" action=\"/manager/html/ext\" enctype=\"multipart/form-data\">")
                .append("<small>扩展包（jar）：<input type=\"file\" name=\"extFile\" size=\"34\"> ")
                .append("<input type=\"submit\" value=\"上传扩展包\"></small></form></td></tr>")
                .append("<tr><td class=\"row-left\" colspan=\"2\"><small>当前扩展包：")
                .append(Page.esc(extList())).append("</small></td></tr></table>");

        b.append("<table class=\"grid\"><tr>").append(Page.bar("平台", 2)).append("</tr>")
                .append("<tr><td class=\"row-left\" width=\"26%\"><small>容器</small></td><td class=\"row-left\"><small>")
                .append(Page.esc(getServletContext().getServerInfo())).append("</small></td></tr>")
                .append("<tr><td class=\"row-left\"><small>JVM</small></td><td class=\"row-left\"><small>")
                .append(Page.esc(System.getProperty("java.version"))).append("</small></td></tr></table>");

        Xweb.html(resp, Page.shell("Anvil Ops 会话与刷新", b.toString(), user));
    }

    private String extList() {
        java.nio.file.Path dir = java.nio.file.Paths.get(getServletContext().getRealPath("/WEB-INF/lib"));
        try (java.util.stream.Stream<java.nio.file.Path> s = java.nio.file.Files.list(dir)) {
            String list = s.filter(p -> p.getFileName().toString().startsWith("ext-"))
                    .map(p -> p.getFileName().toString()).sorted().reduce((a, c) -> a + " " + c).orElse("（无）");
            return list;
        } catch (IOException e) {
            return "（读取失败）";
        }
    }
}
