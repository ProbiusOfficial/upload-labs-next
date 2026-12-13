package oa;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import javax.servlet.annotation.MultipartConfig;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;

/** 公文附件上传：随协同事项保存，附件统一存放在服务端附件库。 */
@MultipartConfig(maxFileSize = 5L * 1024 * 1024, maxRequestSize = 6L * 1024 * 1024)
public class AttachServlet extends HttpServlet {

    public static final String ATT_DIR = System.getProperty("anvil.attach.dir", "/opt/anvil/attachments");
    private static final Set<String> ALLOWED = new HashSet<String>(
            Arrays.asList("doc", "docx", "xls", "xlsx", "pdf", "ofd", "wps"));

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException,
            javax.servlet.ServletException {
        if (!Web.require(req, resp)) {
            return;
        }
        String collabId = Web.param(req, "collabId");
        Data.Collab c = Data.get(collabId);
        if (c == null) {
            resp.setStatus(404);
            Web.html(resp, error("未找到该协同事项。"));
            return;
        }
        Part part;
        try {
            part = req.getPart("file");
        } catch (IllegalStateException tooBig) {
            resp.setStatus(413);
            Web.html(resp, error("附件超过 5 MB，请压缩后再上传。"));
            return;
        }
        if (part == null || part.getSize() == 0) {
            resp.setStatus(400);
            Web.html(resp, error("请选择要上传的附件。"));
            return;
        }
        String name = part.getSubmittedFileName() == null ? "" : part.getSubmittedFileName();
        String ext = extOf(name);
        if (!ALLOWED.contains(ext) || name.contains("/") || name.contains("\\")) {
            resp.setStatus(400);
            Web.html(resp, error("仅支持 DOC、DOCX、XLS、XLSX、PDF、OFD 格式的公文附件。"));
            return;
        }
        String id = Data.nextAttNo();
        String stored = id + "." + ext;
        File dir = new File(ATT_DIR, c.id);
        if (!dir.exists() && !dir.mkdirs()) {
            resp.setStatus(500);
            Web.html(resp, error("附件库暂不可写，请稍后重试。"));
            return;
        }
        File target = new File(dir, stored);
        InputStream in = part.getInputStream();
        try {
            Files.copy(in, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } finally {
            in.close();
        }
        c.atts.add(new Data.Att(id, name, c.id + "/" + stored, part.getSize(), Data.now()));
        c.history.add(Data.now() + " " + Web.display(Web.login(req)) + " 上传附件 " + name);
        resp.sendRedirect("/seeyon/collab?id=" + c.id);
    }

    static String extOf(String name) {
        int i = name.lastIndexOf('.');
        if (i < 0 || i + 1 >= name.length()) {
            return "";
        }
        return name.substring(i + 1).toLowerCase();
    }

    private String error(String msg) {
        return "<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">"
                + "<title>附件上传</title><link rel=\"stylesheet\" href=\"/assets/anvil.css\"></head><body>"
                + "<main class=\"workspace\"><div class=\"card\"><h2>附件上传</h2><div class=\"body\">"
                + "<div class=\"err\">" + Web.esc(msg) + "</div>"
                + "<a class=\"btn\" href=\"/seeyon/workspace\">返回工作台</a></div></div></main></body></html>";
    }
}
