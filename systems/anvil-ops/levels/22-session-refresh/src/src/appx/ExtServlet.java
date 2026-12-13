package appx;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import javax.servlet.ServletException;
import javax.servlet.annotation.MultipartConfig;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;

/** 会话扩展包：放进应用的 WEB-INF/lib，由容器自动刷新加载。 */
@MultipartConfig(maxFileSize = 1048576L, maxRequestSize = 2097152L)
public class ExtServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        if (Auth.user(req) == null) {
            resp.setStatus(401);
            Xweb.html(resp, Page.login("会话已失效，请重新登录后再上传扩展包。"));
            return;
        }
        Part part = req.getPart("extFile");
        String name = part == null ? "" : submitted(part);
        if (name.isEmpty()) {
            resp.setStatus(400);
            Xweb.html(resp, Xweb.refusal("没有收到扩展包", "请选择一个 jar 扩展包后再提交。", "/manager/html"));
            return;
        }
        if (!name.toLowerCase().endsWith(".jar")) {
            resp.setStatus(403);
            Xweb.html(resp, Xweb.refusal("扩展包格式不被接受", "会话扩展包必须是 jar 文件。", "/manager/html"));
            return;
        }
        Path dir = Paths.get(getServletContext().getRealPath("/WEB-INF/lib"));
        Files.createDirectories(dir);
        Path target = dir.resolve("ext-" + System.currentTimeMillis() + ".jar");
        try (InputStream in = part.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
        Files.setPosixFilePermissions(target, java.nio.file.attribute.PosixFilePermissions.fromString("rw-r--r--"));
        Store.note("扩展包已放入 " + target.getFileName() + "。", "自动刷新打开时，容器会在下一次检查时重新加载应用。");
        resp.sendRedirect("/manager/html");
    }

    private String submitted(Part part) {
        String h = part.getHeader("content-disposition");
        if (h == null) {
            return "";
        }
        for (String item : h.split(";")) {
            String s = item.trim();
            if (s.startsWith("filename=")) {
                String v = s.substring("filename=".length()).trim();
                if (v.startsWith("\"") && v.endsWith("\"") && v.length() >= 2) {
                    v = v.substring(1, v.length() - 1);
                }
                int slash = Math.max(v.lastIndexOf('/'), v.lastIndexOf('\\'));
                return slash >= 0 ? v.substring(slash + 1) : v;
            }
        }
        return "";
    }
}
