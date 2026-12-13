package deploy;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** 服务状态：容器信息与内存使用。 */
public class StatusServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String user = Auth.user(req);
        if (user == null) {
            resp.sendRedirect("/manager/html/login");
            return;
        }
        long uptime = ManagementFactory.getRuntimeMXBean().getUptime() / 1000L;
        Runtime rt = Runtime.getRuntime();
        long used = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        StringBuilder b = new StringBuilder(Page.head("服务状态"));
        b.append(Page.brand()).append(Page.title("服务状态"));
        b.append("<table class=\"grid\">").append(Page.bar("运行概况", 4)).append("</tr>");
        b.append("<tr><td class=\"row-left\"><small>运行时长</small></td><td class=\"row-left\"><small>")
                .append(uptime).append(" 秒</small></td>")
                .append("<td class=\"row-left\"><small>已用堆内存</small></td><td class=\"row-left\"><small>")
                .append(used).append(" MB / ").append(rt.totalMemory() / (1024 * 1024)).append(" MB</small></td></tr>");
        b.append("<tr><td class=\"row-left\"><small>沙箱应用数</small></td><td class=\"row-left\"><small>")
                .append(Store.apps().stream().filter(a -> Store.inSandbox(a.path)).count()).append("</small></td>")
                .append("<td class=\"row-left\"><small>部署台账号</small></td><td class=\"row-left\"><small>")
                .append(Page.esc(Store.display(user))).append("</small></td></tr>");
        b.append("</table><br>").append(Page.infoSection(getServletContext().getServerInfo()));
        b.append("<br><table class=\"grid\"><tr><td class=\"row-left\"><small><a href=\"/manager/html\">返回应用部署台</a></small></td></tr></table>");
        b.append(Page.foot(user));
        Xweb.html(resp, b.toString());
    }
}
