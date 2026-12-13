package conn;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** 清理计划：连接器目录的清理记录与遗留目录。 */
public class CleanupServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String user = Auth.user(req);
        if (user == null) {
            resp.sendRedirect("/manager/html/login");
            return;
        }
        List<String> live = Store.connectors();
        StringBuilder b = new StringBuilder();
        b.append("<table class=\"grid\"><tr>").append(Page.bar("Pending", 2)).append("</tr>");
        if (live.isEmpty()) {
            b.append("<tr><td class=\"row-left\" colspan=\"2\"><small>没有待清理的连接器目录。</small></td></tr>");
        }
        for (String id : live) {
            b.append("<tr class=\"running\"><td class=\"row-left\"><small>connectors#").append(Page.esc(id))
                    .append("</small></td><td class=\"row-left\"><small>部署目录仍存在</small></td></tr>");
        }
        b.append("</table>");
        b.append("<table class=\"grid\"><tr>").append(Page.bar("History", 1)).append("</tr>")
                .append("<tr><td class=\"row-left\"><small>")
                .append(Page.esc(Store.cleanupLog.isEmpty() ? "（无）" : String.join("；", Store.cleanupLog)))
                .append("</small></td></tr></table>");
        b.append("<table class=\"grid\"><tr><td class=\"row-left\"><form method=\"post\" action=\"/manager/html/cleanup\">")
                .append("<input type=\"submit\" value=\"清理全部遗留探针\"></form>")
                .append("<small> 清理只删除磁盘上的连接器目录；已经装入容器的过滤器要等容器重启才消失。</small>")
                .append("</td></tr></table>");
        Xweb.html(resp, Page.shell("清理计划", b.toString(), user));
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (Auth.user(req) == null) {
            resp.setStatus(401);
            Xweb.html(resp, Page.login("会话已失效，请重新登录。"));
            return;
        }
        int n = 0;
        for (String id : Store.connectors()) {
            Path dir = Store.probeFile(id + ".jsp");
            if (Files.exists(dir)) {
                Boot.deleteTree(dir);
                n++;
            }
        }
        Store.cleanupLog.add("清理遗留探针页面 " + n + " 个");
        Xweb.back(resp, "已清理 " + n + " 个遗留探针页面。", "已装入容器的过滤器不受影响。");
    }
}
