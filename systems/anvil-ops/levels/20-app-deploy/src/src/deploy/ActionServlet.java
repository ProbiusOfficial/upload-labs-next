package deploy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** 应用生命周期：停止、启动、重载、卸载。每次动作都核对目标是否落在沙箱命名空间内。 */
public class ActionServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (Auth.user(req) == null) {
            resp.setStatus(401);
            Xweb.html(resp, Page.login("会话已失效，请重新登录后再操作应用。"));
            return;
        }
        String action = req.getServletPath().substring("/manager/html/".length());
        String war = Xweb.param(req, "war");
        if (!Store.validWarName(war)) {
            resp.setStatus(400);
            Xweb.html(resp, Page.login("应用名不合法。"));
            return;
        }
        String path = Store.pathVersion(war)[0];
        if (!Store.inSandbox(path)) {
            resp.setStatus(403);
            Xweb.html(resp, Page.head("操作被拒绝") + Page.brand() + Page.title("操作被拒绝")
                    + "<table class=\"grid\"><tr><td class=\"row-left\"><small>该应用不属于沙箱命名空间，本台不可操作。"
                    + "</small></td></tr></table><table class=\"grid\"><tr><td class=\"row-left\"><small>"
                    + "<a href=\"/manager/html\">返回应用部署台</a></small></td></tr></table></body></html>");
            return;
        }
        Files.createDirectories(Store.STOPPED);
        Path live = Store.WEBAPPS.resolve(war);
        Path parked = Store.STOPPED.resolve(war);
        Path expanded = Store.expandedDir(war);
        switch (action) {
            case "stop":
                if (!Files.exists(live)) {
                    Xweb.back(resp, "应用 " + path + " 当前未运行。", "");
                    return;
                }
                Files.move(live, parked, StandardCopyOption.REPLACE_EXISTING);
                Xweb.deleteTree(expanded);
                Xweb.waitFor(expanded, false, 6000);
                Xweb.back(resp, "已停止应用 " + path + "。", "");
                return;
            case "start":
                if (!Files.exists(parked)) {
                    Xweb.back(resp, "应用 " + path + " 没有可启动的包，请重新发布。", "");
                    return;
                }
                Files.move(parked, live, StandardCopyOption.REPLACE_EXISTING);
                Xweb.waitFor(expanded, true, 8000);
                Xweb.back(resp, "已启动应用 " + path + "。", "");
                return;
            case "reload":
                Xweb.deleteTree(expanded);
                Xweb.waitFor(expanded, true, 8000);
                Xweb.back(resp, "已重载应用 " + path + "。", "");
                return;
            case "undeploy":
                Xweb.remove(Store.WEBAPPS, war);
                Xweb.waitFor(expanded, false, 8000);
                Xweb.back(resp, "已卸载应用 " + path + "，对应路径不再可用。", "");
                return;
            default:
                resp.setStatus(404);
                Xweb.html(resp, Page.login("未知操作。"));
        }
    }
}
