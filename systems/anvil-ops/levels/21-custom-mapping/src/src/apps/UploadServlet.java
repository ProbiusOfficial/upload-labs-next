package apps;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import javax.servlet.annotation.MultipartConfig;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;

/** 发布组件：先落临时文件做包审计，再按命名规则放到组件根目录。 */
@MultipartConfig(fileSizeThreshold = 1024 * 1024, maxFileSize = 32L * 1024 * 1024, maxRequestSize = 34L * 1024 * 1024)
public class UploadServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (Auth.user(req) == null) {
            resp.setStatus(401);
            Xweb.html(resp, Page.login("会话已失效，请重新登录后再发布组件。"));
            return;
        }
        Part part;
        try {
            part = req.getPart("deployWar");
        } catch (Exception e) {
            resp.setStatus(400);
            reject(resp, "上传内容无法解析，请选择 WAR 包重新发布。");
            return;
        }
        String name = baseName(part == null ? "" : part.getSubmittedFileName());
        if (part == null || part.getSize() == 0) {
            resp.setStatus(400);
            reject(resp, "没有收到组件包。");
            return;
        }
        if (!Store.validWarName(name)) {
            resp.setStatus(400);
            reject(resp, "包名不合法：只接受 <名称>.war，名称不得包含路径分隔符或 ..。");
            return;
        }
        String path = Store.pathVersion(name)[0];
        if (!Store.inNamespace(path)) {
            resp.setStatus(403);
            reject(resp, "仅允许发布到 /apps/ 命名空间下的组件。");
            return;
        }
        Path tmp = Files.createTempFile("audit", ".war");
        try (InputStream in = part.getInputStream()) {
            Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
        }
        String reason = Store.audit(tmp);
        if (reason != null) {
            Files.deleteIfExists(tmp);
            resp.setStatus(403);
            reject(resp, reason);
            return;
        }
        Files.createDirectories(Store.WEBAPPS);
        Files.move(tmp, Store.WEBAPPS.resolve(name), StandardCopyOption.REPLACE_EXISTING);
        Xweb.waitFor(Store.expandedDir(name), true, 8000);
        Xweb.back(resp, "已发布 " + name + "，可在部署描述里核对映射。",
                "组件路径 " + path + (Store.pathVersion(name)[1].isEmpty() ? "" : "（版本 " + Store.pathVersion(name)[1] + "）"));
    }

    private static void reject(HttpServletResponse resp, String message) throws IOException {
        Store.note(message, "");
        Xweb.html(resp, Page.head("发布失败") + Page.brand() + Page.title("发布失败")
                + "<table class=\"grid\"><tr><td class=\"row-left\"><small>" + Page.esc(message)
                + "</small></td></tr></table><table class=\"grid\"><tr><td class=\"row-left\"><small>"
                + "<a href=\"/manager/html\">返回组件管理台</a></small></td></tr></table></body></html>");
    }

    static String baseName(String submitted) {
        if (submitted == null) {
            return "";
        }
        String n = submitted.replace('\\', '/');
        int i = n.lastIndexOf('/');
        return i >= 0 ? n.substring(i + 1) : n;
    }
}
