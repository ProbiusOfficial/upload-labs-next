package oa;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.regex.Pattern;
import javax.servlet.annotation.MultipartConfig;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;

/**
 * WPS 正文预览助手。
 *
 * <p>预览组件通过 flag=get 取得文件标识；正文编辑完成后以 flag=save 回写缓存，
 * 缓存文件按 realFileType 区分格式、按 fileId 命名，供预览组件二次打开。</p>
 */
@MultipartConfig(maxFileSize = 8L * 1024 * 1024, maxRequestSize = 9L * 1024 * 1024)
public class WpsAssistServlet extends HttpServlet {

    /** 预览缓存目录，随容器部署固定，预览助手不对外提供目录浏览。 */
    public static final String CACHE_ROOT = System.getProperty("anvil.preview.dir",
            "/usr/local/tomcat/anvil-preview");

    /** 预览助手支持的文档类别：办公文档、WPS 文档、PDF。 */
    private static final Pattern TYPE = Pattern.compile("^(wps|office|pdf)_[a-z0-9]{2,6}$");

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String fileId = Web.param(req, "fileId");
        Web.json(resp, 200, "{\"status\":0,\"fileId\":\"" + jsonEscape(fileId)
                + "\",\"format\":\"wps\",\"cacheRoot\":\"" + jsonEscape(CACHE_ROOT) + "\"}");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException,
            javax.servlet.ServletException {
        String flag = Web.param(req, "flag");
        String fileId = Web.param(req, "fileId");
        String realFileType = Web.param(req, "realFileType").toLowerCase();
        if (!"save".equals(flag)) {
            Web.json(resp, 400, "{\"status\":2,\"message\":\"missing action\"}");
            return;
        }
        if (!TYPE.matcher(realFileType).matches()) {
            Web.json(resp, 400, "{\"status\":3,\"message\":\"unsupported realFileType\"}");
            return;
        }
        if (fileId.isEmpty()) {
            Web.json(resp, 400, "{\"status\":4,\"message\":\"missing fileId\"}");
            return;
        }
        Part part = req.getPart("file");
        if (part == null || part.getSize() == 0) {
            Web.json(resp, 400, "{\"status\":5,\"message\":\"empty document\"}");
            return;
        }
        String subtype = realFileType.substring(realFileType.indexOf('_') + 1);
        File target = new File(CACHE_ROOT, fileId + "." + subtype);
        File parent = target.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            Web.json(resp, 500, "{\"status\":6,\"message\":\"cache unavailable\"}");
            return;
        }
        InputStream in = part.getInputStream();
        FileOutputStream out = new FileOutputStream(target);
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
        } finally {
            in.close();
            out.close();
        }
        Web.json(resp, 200, "{\"status\":0,\"fileId\":\"" + jsonEscape(target.getName())
                + "\",\"size\":" + part.getSize() + "}");
    }

    static String jsonEscape(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') {
                b.append('\\').append(c);
            } else if (c < 0x20) {
                b.append(String.format("\\u%04x", (int) c));
            } else {
                b.append(c);
            }
        }
        return b.toString();
    }
}
