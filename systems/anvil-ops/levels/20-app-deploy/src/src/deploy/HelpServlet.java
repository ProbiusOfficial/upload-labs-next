package deploy;

import java.io.IOException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** 部署说明：沙箱发布流程（只讲业务，不涉及实现细节）。 */
public class HelpServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String user = Auth.user(req);
        if (user == null) {
            resp.sendRedirect("/manager/html/login");
            return;
        }
        StringBuilder b = new StringBuilder(Page.head("部署说明"));
        b.append(Page.brand()).append(Page.title("部署说明"));
        b.append("<table class=\"grid\">").append(Page.bar("沙箱发布流程", 2)).append("</tr>");
        b.append("<tr><td class=\"row-left\" width=\"6%\"><small>1</small></td><td class=\"row-left\"><small>")
                .append("把应用打成 WAR 包，包名即应用名；沙箱应用统一发布在 /sandbox/ 命名空间下。</small></td></tr>");
        b.append("<tr><td class=\"row-left\"><small>2</small></td><td class=\"row-left\"><small>")
                .append("在应用部署台上传 WAR，容器会自动展开并出现在应用表里；同一应用可带版本号并行部署。</small></td></tr>");
        b.append("<tr><td class=\"row-left\"><small>3</small></td><td class=\"row-left\"><small>")
                .append("发布后可在应用表里停止、启动、重载、卸载；卸载即回滚到上一个仍然在册的版本。</small></td></tr>");
        b.append("<tr><td class=\"row-left\"><small>4</small></td><td class=\"row-left\"><small>")
                .append("平台内部应用不在本台管理范围内，应用表里只读展示。</small></td></tr>");
        b.append("</table><br><table class=\"grid\"><tr><td class=\"row-left\"><small>")
                .append("<a href=\"/manager/html\">返回应用部署台</a></small></td></tr></table>");
        b.append(Page.foot(user));
        Xweb.html(resp, b.toString());
    }
}
