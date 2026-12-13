package appx;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.catalina.Host;
import org.apache.catalina.core.StandardContext;
import org.apache.catalina.session.StandardManager;

/** 刷新策略：会话快照文件名、自动刷新开关、应用目录。 */
public class PolicyServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String user = Auth.user(req);
        if (user == null) {
            resp.sendRedirect("/manager/html/login");
            return;
        }
        StandardContext ctx = Ctx.self(getServletContext());
        StringBuilder b = new StringBuilder();
        b.append("<table class=\"grid\"><tr>").append(Page.bar("刷新策略", 2)).append("</tr>")
                .append("<tr><td class=\"row-left\" colspan=\"2\"><small>"
                + "会话快照在刷新或停止应用时写入，刷新完成后按快照文件读回；快照文件名留空表示关闭会话持久化。"
                + "</small></td></tr>")
                .append("<tr><td class=\"row-left\" width=\"26%\"><small>快照文件名</small></td><td class=\"row-left\"><small>")
                .append(Page.esc(Store.pathname(ctx).isEmpty() ? "（未启用）" : Store.pathname(ctx))).append("</small></td></tr>")
                .append("<tr><td class=\"row-left\"><small>自动刷新</small></td><td class=\"row-left\"><small>")
                .append(ctx.getReloadable()).append("</small></td></tr>")
                .append("<tr><td class=\"row-left\"><small>应用目录</small></td><td class=\"row-left\"><small>")
                .append(Page.esc(Ctx.host(ctx).getAppBase())).append("</small></td></tr>")
                .append("<tr><td class=\"row-left\" colspan=\"2\"><small>"
                + "快照目录固定为 /var/anvil/snapshots，只能改文件名；自动刷新打开后，WEB-INF/classes 与 WEB-INF/lib 的变化会让容器重新加载应用；"
                + "应用目录下的子目录会被当作应用部署。"
                + "</small></td></tr></table>");

        b.append("<table class=\"grid\"><tr>").append(Page.bar("修改", 2)).append("</tr>")
                .append("<tr><td class=\"row-left\" colspan=\"2\">")
                .append("<form method=\"post\" action=\"/manager/html/policy\">")
                .append("<table class=\"grid\" style=\"border:none\">")
                .append("<tr><td class=\"row-left\" style=\"border:none\" width=\"26%\"><small>快照文件名</small></td>")
                .append("<td class=\"row-left\" style=\"border:none\"><input type=\"text\" name=\"pathname\" size=\"62\" value=\"")
                .append(Page.esc(Store.pathname(ctx))).append("\"></td></tr>")
                .append("<tr><td class=\"row-left\" style=\"border:none\"><small>自动刷新</small></td>")
                .append("<td class=\"row-left\" style=\"border:none\"><label><small><input type=\"checkbox\" name=\"reloadable\" value=\"on\"")
                .append(ctx.getReloadable() ? " checked" : "").append("> 监听 WEB-INF/classes 与 WEB-INF/lib 的变化</small></label></td></tr>")
                .append("<tr><td class=\"row-left\" style=\"border:none\"><small>应用目录</small></td>")
                .append("<td class=\"row-left\" style=\"border:none\"><input type=\"text\" name=\"appBase\" size=\"62\" value=\"")
                .append(Page.esc(Ctx.host(ctx).getAppBase())).append("\"></td></tr>")
                .append("<tr><td class=\"row-center\" colspan=\"2\" style=\"border:none\"><input type=\"submit\" value=\"应用策略\"></td></tr>")
                .append("</table></form></td></tr></table>");
        Xweb.html(resp, Page.shell("刷新策略", b.toString(), user));
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (Auth.user(req) == null) {
            resp.setStatus(401);
            Xweb.html(resp, Page.login("会话已失效，请重新登录后再改策略。"));
            return;
        }
        StandardContext ctx = Ctx.self(getServletContext());
        String pathname = Xweb.param(req, "pathname");
        String appBase = Xweb.param(req, "appBase");
        boolean reloadable = "on".equals(req.getParameter("reloadable")) || "true".equals(req.getParameter("reloadable"));

        if (!pathname.isEmpty()) {
            Path p = Paths.get(pathname).normalize();
            if (!p.isAbsolute() || !p.startsWith(Store.SNAP_DIR) || pathname.contains("..")) {
                resp.setStatus(400);
                Xweb.html(resp, Xweb.refusal("快照文件名不被接受",
                        "快照文件必须位于 /var/anvil/snapshots 目录之内。", "/manager/html/policy"));
                return;
            }
        }
        if (!appBase.isEmpty()) {
            Path d = Paths.get(appBase);
            if (!d.isAbsolute() || !Files.isDirectory(d)) {
                resp.setStatus(400);
                Xweb.html(resp, Xweb.refusal("应用目录不被接受", "应用目录必须是一个已存在的绝对路径目录。", "/manager/html/policy"));
                return;
            }
        }
        ((StandardManager) ctx.getManager()).setPathname(pathname);
        ctx.setReloadable(reloadable);
        if (!appBase.isEmpty()) {
            Host host = Ctx.host(ctx);
            host.setAppBase(appBase);
        }
        Xweb.back(resp, "刷新策略已应用。", "快照文件名 " + (pathname.isEmpty() ? "未启用" : pathname)
                + "；自动刷新 " + reloadable + "；应用目录 " + Ctx.host(ctx).getAppBase());
    }
}
