package apps;

import java.io.IOException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** 组件管理台首页：组件表 + 发布区 + 平台信息。 */
public class ConsoleServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String user = Auth.user(req);
        if (user == null) {
            resp.sendRedirect("/manager/html/login");
            return;
        }
        StringBuilder b = new StringBuilder(Page.head("组件管理台"));
        b.append(Page.brand()).append(Page.title("Anvil Ops 组件管理台"));
        b.append(Page.message());
        b.append("<table class=\"grid\">").append(Page.bar("Manager", 4));
        b.append("<tr><td class=\"row-left\"><small><a href=\"/manager/html\">组件列表</a></small></td>")
                .append("<td class=\"row-center\"><small><a href=\"/manager/html/help\">部署说明</a></small></td>")
                .append("<td class=\"row-center\"><small><a href=\"/manager/html/status\">服务状态</a></small></td>")
                .append("<td class=\"row-right\"><small><a href=\"/manager/html/logout\">退出</a></small></td></tr></table>");
        b.append("<br>").append(Page.appsTable(Store.apps()));
        b.append("<br>").append(Page.publishSection());
        b.append("<br>").append(Page.infoSection(getServletContext().getServerInfo()));
        b.append(Page.foot(user));
        Xweb.html(resp, b.toString());
    }
}
