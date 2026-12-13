package conn;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.ThreadLocalRandom;
import javax.servlet.ServletException;
import javax.servlet.annotation.MultipartConfig;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;

/** 连接器部署：探针页面放进独立连接器目录，跑一次健康探测后清理。 */
@MultipartConfig(maxFileSize = 262144L, maxRequestSize = 524288L)
public class DeployServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        if (Auth.user(req) == null) {
            resp.setStatus(401);
            Xweb.html(resp, Page.login("会话已失效，请重新登录后再部署连接器。"));
            return;
        }
        Part part = req.getPart("probeFile");
        String name = part == null ? "" : submitted(part);
        if (name.isEmpty()) {
            resp.setStatus(400);
            Xweb.html(resp, Xweb.refusal("没有收到探针页面", "请选择一个 .jsp 探针页面后再提交。", "/manager/html"));
            return;
        }
        if (!name.toLowerCase().endsWith(".jsp")) {
            resp.setStatus(403);
            Xweb.html(resp, Xweb.refusal("探针页面格式不被接受", "连接器探针页面必须是 .jsp 文件。", "/manager/html"));
            return;
        }
        String id = Long.toHexString(ThreadLocalRandom.current().nextLong() & 0xffffffffL);
        String probeName = id + "-" + Long.toHexString(ThreadLocalRandom.current().nextLong() & 0xffffffffffffL) + ".jsp";
        Path page = Store.probeFile(probeName);
        Files.createDirectories(page.getParent());
        try (InputStream in = part.getInputStream()) {
            Files.copy(in, page, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
        Files.setPosixFilePermissions(page, java.nio.file.attribute.PosixFilePermissions.fromString("rw-r--r--"));

        String url = "http://127.0.0.1:8080/probes/" + probeName + "?token="
                + Long.toHexString(ThreadLocalRandom.current().nextLong() & 0xffffffffL);
        long start = System.currentTimeMillis();
        int code = 0;
        long bytes = 0;
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(url).openConnection();
            con.setConnectTimeout(3000);
            con.setReadTimeout(15000);
            code = con.getResponseCode();
            InputStream in = code >= 400 ? con.getErrorStream() : con.getInputStream();
            bytes = in == null ? 0 : drain(in);
        } catch (IOException e) {
            code = -1;
        } finally {
            if (con != null) {
                con.disconnect();
            }
        }
        long millis = System.currentTimeMillis() - start;
        boolean live = code > 0;

        // 探测结束后直接删除探针页面：文件名带一次性随机串，不对外公布
        Files.deleteIfExists(page);
        Store.cleanupLog.add("已清理探针 " + probeName);
        Store.probes.add(new Store.Probe(id, probeName, code, bytes, millis, System.currentTimeMillis(), live));
        Store.note("连接器 " + id + " 探测完成：" + (live ? "HTTP " + code + "，" + bytes + " 字节" : "探针未就绪"),
                "临时探针页面已清理；探测响应内容不回显。");
        resp.sendRedirect("/manager/html/connector?id=" + id);
    }

    private long drain(InputStream in) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        byte[] b = new byte[4096];
        int n;
        while ((n = in.read(b)) > 0) {
            if (buf.size() < 65536) {
                buf.write(b, 0, Math.min(n, 65536 - buf.size()));
            }
            if (buf.size() >= 65536) {
                break;
            }
        }
        return buf.size();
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

    static String readProbe(Part part) throws IOException {
        try (InputStream in = part.getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    static void writeProbe(Path page, byte[] body) throws IOException {
        Files.write(page, body, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
    }
}
