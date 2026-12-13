package appx;

import java.io.IOException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.catalina.core.StandardContext;

/** 服务状态：容器、应用、策略、会话数。 */
public class StatusServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String user = Auth.user(req);
        if (user == null) {
            resp.sendRedirect("/manager/html/login");
            return;
        }
        StandardContext ctx = Ctx.self(getServletContext());
        StringBuilder b = new StringBuilder();
        b.append("<table class=\"grid\"><tr>").append(Page.bar("服务状态", 2)).append("</tr>")
                .append("<tr><td class=\"row-left\" width=\"26%\"><small>容器</small></td><td class=\"row-left\"><small>")
                .append(Page.esc(getServletContext().getServerInfo())).append("</small></td></tr>")
                .append("<tr><td class=\"row-left\"><small>应用路径</small></td><td class=\"row-left\"><small>")
                .append(Page.esc(ctx.getPath().isEmpty() ? "/" : ctx.getPath())).append("</small></td></tr>")
                .append("<tr><td class=\"row-left\"><small>运行状态</small></td><td class=\"row-left\"><small>")
                .append(ctx.getState()).append("</small></td></tr>")
                .append("<tr><td class=\"row-left\"><small>自动刷新</small></td><td class=\"row-left\"><small>")
                .append(ctx.getReloadable()).append("</small></td></tr>")
                .append("<tr><td class=\"row-left\"><small>快照文件名</small></td><td class=\"row-left\"><small>")
                .append(Page.esc(Store.pathname(ctx).isEmpty() ? "未启用" : Store.pathname(ctx))).append("</small></td></tr>")
                .append("<tr><td class=\"row-left\"><small>应用目录</small></td><td class=\"row-left\"><small>")
                .append(Page.esc(Ctx.host(ctx).getAppBase())).append("</small></td></tr>")
                .append("<tr><td class=\"row-left\"><small>活跃会话</small></td><td class=\"row-left\"><small>")
                .append(Store.sessions(ctx).length).append("</small></td></tr>")
                .append("<tr><td class=\"row-left\"><small>快照目录</small></td><td class=\"row-left\"><small>")
                .append("<code>").append(Page.esc(Store.SNAP_DIR.toString())).append("</code></small></td></tr></table>");
        Xweb.html(resp, Page.shell("服务状态", b.toString(), user));
    }
}
