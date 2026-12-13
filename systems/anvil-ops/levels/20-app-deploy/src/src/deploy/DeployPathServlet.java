package deploy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** 发布共享投放目录里的 WAR（运维先把包放到投放目录，再从本台登记）。 */
public class DeployPathServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (Auth.user(req) == null) {
            resp.setStatus(401);
            Xweb.html(resp, Page.login("会话已失效，请重新登录后再发布应用。"));
            return;
        }
        String path = Xweb.param(req, "path");
        String version = Xweb.param(req, "version");
        String warPath = Xweb.param(req, "warPath");
        if (path.isEmpty() || warPath.isEmpty()) {
            resp.setStatus(400);
            Xweb.html(resp, Page.login("Context Path 与投放目录中的 WAR 路径都必须填写。"));
            return;
        }
        if (!path.startsWith("/sandbox/") || path.endsWith("/") || path.contains("..")) {
            resp.setStatus(403);
            Xweb.html(resp, Page.head("发布被拒绝") + Page.brand() + Page.title("发布被拒绝")
                    + "<table class=\"grid\"><tr><td class=\"row-left\"><small>仅允许发布到沙箱命名空间 /sandbox/ 下的应用。"
                    + "</small></td></tr></table><table class=\"grid\"><tr><td class=\"row-left\"><small>"
                    + "<a href=\"/manager/html\">返回应用部署台</a></small></td></tr></table></body></html>");
            return;
        }
        Path source = Paths.get(warPath).normalize();
        Path drop = Store.DROP.toAbsolutePath().normalize();
        if (!source.toAbsolutePath().normalize().startsWith(drop) || !Files.isRegularFile(source)) {
            resp.setStatus(400);
            Xweb.html(resp, Page.login("投放目录里没有该 WAR，请先把包放到投放目录。"));
            return;
        }
        String war = path.substring(1).replace("/", "#")
                + (version.isEmpty() ? "" : "##" + version) + ".war";
        if (!Store.validWarName(war) || !Store.inSandbox(Store.pathVersion(war)[0])) {
            resp.setStatus(400);
            Xweb.html(resp, Page.login("应用名或版本号不合法。"));
            return;
        }
        Xweb.place(source, war);
        Xweb.waitFor(Store.expandedDir(war), true, 8000);
        Xweb.back(resp, "已发布 " + war + "，容器展开完成。", "沙箱路径 " + Store.pathVersion(war)[0]);
    }
}
