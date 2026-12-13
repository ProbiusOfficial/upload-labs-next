package oa;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLEncoder;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** 公文附件下载（需登录，按附件编号定位）。 */
public class DownloadServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!Web.require(req, resp)) {
            return;
        }
        String collabId = Web.param(req, "c");
        String attId = Web.param(req, "att");
        Data.Collab c = Data.get(collabId);
        Data.Att found = null;
        if (c != null) {
            for (Data.Att a : c.atts) {
                if (a.id.equals(attId)) {
                    found = a;
                }
            }
        }
        if (found == null) {
            resp.setStatus(404);
            Web.html(resp, "<p>附件不存在</p>");
            return;
        }
        File f = new File(AttachServlet.ATT_DIR, found.stored);
        if (!f.isFile()) {
            resp.setStatus(404);
            Web.html(resp, "<p>附件不存在</p>");
            return;
        }
        resp.setContentType("application/octet-stream");
        resp.setHeader("Content-Disposition", "attachment; filename*=UTF-8''"
                + URLEncoder.encode(found.name, "UTF-8").replace("+", "%20"));
        resp.setContentLengthLong(f.length());
        OutputStream out = resp.getOutputStream();
        FileInputStream in = new FileInputStream(f);
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
        } finally {
            in.close();
            out.flush();
        }
    }
}
