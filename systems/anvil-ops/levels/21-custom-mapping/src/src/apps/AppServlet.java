package apps;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** 组件详情：部署描述（servlet 映射表）与生命周期操作。 */
public class AppServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String user = Auth.user(req);
        if (user == null) {
            resp.sendRedirect("/manager/html/login");
            return;
        }
        String war = Xweb.param(req, "war");
        if (!Store.validWarName(war) || !war.endsWith(".war")) {
            resp.setStatus(400);
            Xweb.html(resp, Page.head("参数错误") + Page.brand() + Page.title("参数错误")
                    + "<table class=\"grid\"><tr><td class=\"row-left\"><small>缺少组件包名。"
                    + "</small></td></tr></table><table class=\"grid\"><tr><td class=\"row-left\"><small>"
                    + "<a href=\"/manager/html\">返回组件管理台</a></small></td></tr></table></body></html>");
            return;
        }
        String[] pv = Store.pathVersion(war);
        Path dir = Store.expandedDir(war);
        boolean exists = Files.isDirectory(dir);
        List<String[]> maps = Store.mappings(dir);
        StringBuilder b = new StringBuilder(Page.head("组件详情"));
        b.append(Page.brand()).append(Page.title("组件详情"));
        b.append("<table class=\"grid\">").append(Page.bar("Application", 4));
        b.append("<tr><th>路径</th><th>版本</th><th>组件包</th><th>展开目录</th></tr>");
        b.append("<tr class=\"").append(exists ? "running" : "stopped").append("\">")
                .append("<td class=\"row-left\"><small>").append(Page.esc(pv[0])).append("</small></td>")
                .append("<td class=\"row-left\"><small>").append(pv[1].isEmpty() ? "未指定" : Page.esc(pv[1])).append("</small></td>")
                .append("<td class=\"row-left\"><small>").append(Page.esc(war)).append("</small></td>")
                .append("<td class=\"row-left\"><small>").append(exists ? "已展开" : "未展开").append("</small></td></tr>");
        b.append("</table><br>");
        b.append("<table class=\"grid\">").append(Page.bar("Deployment Descriptor", 3));
        b.append("<tr><th>URL 映射</th><th>Servlet 名称</th><th>Servlet 类</th></tr>");
        if (maps.isEmpty()) {
            b.append("<tr><td class=\"row-left\" colspan=\"3\"><small>该组件没有自定义部署描述，按容器默认规则处理。")
                    .append("</small></td></tr>");
        } else {
            for (String[] m : maps) {
                b.append("<tr><td class=\"row-left\"><small>").append(Page.esc(m[0])).append("</small></td>")
                        .append("<td class=\"row-left\"><small>").append(Page.esc(m[1])).append("</small></td>")
                        .append("<td class=\"row-left\"><small>").append(Page.esc(m[2])).append("</small></td></tr>");
            }
        }
        b.append("</table><br>");
        b.append("<table class=\"grid\">").append(Page.bar("Commands", 2));
        b.append("<tr><td class=\"row-left\"><small>");
        b.append("<form class=\"inline\" method=\"POST\" action=\"/manager/html/reload\">")
                .append("<input type=\"hidden\" name=\"war\" value=\"").append(Page.esc(war)).append("\">")
                .append("<input type=\"submit\" value=\"Reload\"></form> ");
        b.append("<form class=\"inline\" method=\"POST\" action=\"/manager/html/undeploy\">")
                .append("<input type=\"hidden\" name=\"war\" value=\"").append(Page.esc(war)).append("\">")
                .append("<input type=\"submit\" value=\"Undeploy\"></form>");
        b.append("</small></td><td class=\"row-right\"><small><a href=\"/manager/html\">返回组件列表</a></small></td></tr>");
        b.append("</table>");
        b.append(Page.foot(user));
        Xweb.html(resp, b.toString());
    }
}
