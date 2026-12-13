package appx;

import java.io.IOException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.catalina.core.StandardContext;

/** 会话详情：编号、创建/访问时间、属性清单、诊断备注。 */
public class SessionServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String user = Auth.user(req);
        if (user == null) {
            resp.sendRedirect("/manager/html/login");
            return;
        }
        HttpSession s = req.getSession();
        StandardContext ctx = Ctx.self(getServletContext());
        StringBuilder b = new StringBuilder();
        b.append("<table class=\"grid\"><tr>").append(Page.bar("Session", 2)).append("</tr>")
                .append("<tr><td class=\"row-left\" width=\"26%\"><small>编号</small></td><td class=\"row-left\"><small>")
                .append(Page.esc(s.getId())).append("</small></td></tr>")
                .append("<tr><td class=\"row-left\"><small>用户</small></td><td class=\"row-left\"><small>")
                .append(Page.esc(String.valueOf(s.getAttribute("display")))).append(" (").append(Page.esc(user)).append(")</small></td></tr>")
                .append("<tr><td class=\"row-left\"><small>创建时间</small></td><td class=\"row-left\"><small>")
                .append(Page.time(s.getCreationTime())).append("</small></td></tr>")
                .append("<tr><td class=\"row-left\"><small>最近访问</small></td><td class=\"row-left\"><small>")
                .append(Page.time(s.getLastAccessedTime())).append("</small></td></tr>")
                .append("<tr><td class=\"row-left\"><small>快照状态</small></td><td class=\"row-left\"><small>")
                .append(Page.esc(Store.snapshotState(ctx))).append("</small></td></tr></table>");

        b.append("<table class=\"grid\"><tr>").append(Page.bar("Attributes", 2)).append("</tr>");
        for (String name : java.util.Collections.list(s.getAttributeNames())) {
            Object v = s.getAttribute(name);
            String text = v == null ? "" : String.valueOf(v);
            if (text.length() > 90) {
                text = text.substring(0, 90) + "…";
            }
            b.append("<tr><td class=\"row-left\" width=\"26%\"><small>").append(Page.esc(name))
                    .append("</small></td><td class=\"row-left\"><small><code>").append(Page.esc(text))
                    .append("</code></small></td></tr>");
        }
        b.append("</table>");

        b.append("<table class=\"grid\"><tr>").append(Page.bar("诊断备注", 2)).append("</tr>")
                .append("<tr><td class=\"row-left\" colspan=\"2\"><small>备注随会话一起保存；刷新或重启时按快照策略写入快照文件。</small>")
                .append("<form method=\"post\" action=\"/manager/html/session\">")
                .append("<textarea name=\"diag\" rows=\"4\" cols=\"70\">")
                .append(Page.esc(s.getAttribute("diag") == null ? "" : String.valueOf(s.getAttribute("diag"))))
                .append("</textarea><br><input type=\"submit\" value=\"保存备注\"></form></td></tr></table>");

        Xweb.html(resp, Page.shell("会话详情", b.toString(), user));
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (Auth.user(req) == null) {
            resp.setStatus(401);
            Xweb.html(resp, Page.login("会话已失效，请重新登录。"));
            return;
        }
        String diag = req.getParameter("diag");
        req.getSession().setAttribute("diag", diag == null ? "" : diag);
        Store.note("诊断备注已保存（" + (diag == null ? 0 : diag.length()) + " 字符）。", "备注按原样存进会话属性。");
        resp.sendRedirect("/manager/html/session");
    }
}
