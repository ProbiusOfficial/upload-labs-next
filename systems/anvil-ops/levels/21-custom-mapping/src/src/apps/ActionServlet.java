package apps;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** 组件生命周期：重载与卸载。 */
public class ActionServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (Auth.user(req) == null) {
            resp.setStatus(401);
            Xweb.html(resp, Page.login("会话已失效，请重新登录后再操作组件。"));
            return;
        }
        String action = req.getServletPath().substring("/manager/html/".length());
        String war = Xweb.param(req, "war");
        if (!Store.validWarName(war)) {
            resp.setStatus(400);
            Xweb.html(resp, Page.login("组件包名不合法。"));
            return;
        }
        String path = Store.pathVersion(war)[0];
        if (!Store.inNamespace(path)) {
            resp.setStatus(403);
            Xweb.html(resp, Page.head("操作被拒绝") + Page.brand() + Page.title("操作被拒绝")
                    + "<table class=\"grid\"><tr><td class=\"row-left\"><small>该组件不在 /apps/ 命名空间内，本台不可操作。"
                    + "</small></td></tr></table><table class=\"grid\"><tr><td class=\"row-left\"><small>"
                    + "<a href=\"/manager/html\">返回组件管理台</a></small></td></tr></table></body></html>");
            return;
        }
        Path live = Store.WEBAPPS.resolve(war);
        Path expanded = Store.expandedDir(war);
        if ("reload".equals(action)) {
            if (!Files.exists(live)) {
                Xweb.back(resp, "组件 " + path + " 未在运行，请重新发布。", "");
                return;
            }
            Xweb.deleteTree(expanded);
            Xweb.waitFor(expanded, true, 8000);
            Xweb.back(resp, "已重载组件 " + path + "。", "");
            return;
        }
        if ("undeploy".equals(action)) {
            Files.deleteIfExists(live);
            Xweb.deleteTree(expanded);
            Xweb.waitFor(expanded, false, 8000);
            Xweb.back(resp, "已卸载组件 " + path + "，对应路径不再可用。", "");
            return;
        }
        resp.setStatus(404);
        Xweb.html(resp, Page.login("未知操作。"));
    }
}
