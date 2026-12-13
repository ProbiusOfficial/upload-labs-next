package xchg;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.List;
import javax.servlet.annotation.MultipartConfig;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;
import com.anvil.shell.Shell;

/** 收件箱：接收伙伴同步包，查看接收记录。 */
@MultipartConfig(maxFileSize = 32L * 1024 * 1024, maxRequestSize = 34L * 1024 * 1024)
public class InboxServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!Xweb.require(req, resp)) {
            return;
        }
        StringBuilder b = new StringBuilder(4096);
        b.append("<div class=\"crumbs\">数据交换 / 收件箱</div>");
        StringBuilder opts = new StringBuilder();
        for (Store.Partner p : Store.PARTNERS.values()) {
            opts.append("<option value=\"").append(Xweb.esc(p.name)).append("\">")
                    .append(Xweb.esc(p.name)).append("</option>");
        }
        String form = "<form method=\"post\" action=\"/exchange/inbox/upload\" enctype=\"multipart/form-data\">"
                + "<label class=\"field\"><span>来源伙伴</span><select name=\"partner\">" + opts + "</select></label>"
                + "<label class=\"field\"><span>同步包（ZIP）</span><input type=\"file\" name=\"file\"></label>"
                + "<div class=\"muted\" style=\"margin-bottom:10px\">仅接收 ZIP 同步包，包内必须包含 MANIFEST.TXT；"
                + "示例包见 <a href=\"/samples/sample-sync.zip\">sample-sync.zip</a>。</div>"
                + "<button class=\"btn primary\" type=\"submit\">接收同步包</button></form>";
        b.append(Shell.card("手动补送同步包", "", form, false));
        b.append("<div style=\"margin-top:14px\">").append(Shell.card("接收记录",
                "<span class=\"more\">共 " + Store.jobs().size() + " 个</span>", jobTable(Store.jobs()), true)).append("</div>");
        Xweb.html(resp, Xweb.page(req, "/exchange/inbox", b.toString()));
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException,
            javax.servlet.ServletException {
        if (!Xweb.require(req, resp)) {
            return;
        }
        Part part;
        try {
            part = req.getPart("file");
        } catch (IllegalStateException tooBig) {
            fail(resp, "同步包超过 32 MB，请分卷后再送。");
            return;
        }
        String name = part == null || part.getSubmittedFileName() == null ? "" : part.getSubmittedFileName();
        if (part == null || part.getSize() == 0 || !name.toLowerCase().endsWith(".zip")) {
            fail(resp, "仅支持 ZIP 同步包。");
            return;
        }
        String partner = Xweb.param(req, "partner");
        Store.Job job = new Store.Job();
        job.id = Store.nextJobId();
        job.partner = partner.isEmpty() ? "手工补送" : partner;
        job.fileName = name;
        job.size = part.getSize();
        job.receivedAt = Store.now();
        job.status = "已接收";
        File dir = new File(Exchange.INBOUND);
        if (!dir.exists() && !dir.mkdirs()) {
            fail(resp, "收件箱目录不可写，请稍后重试。");
            return;
        }
        File target = new File(dir, job.id + ".zip");
        job.bundlePath = target.getPath();
        InputStream in = part.getInputStream();
        try {
            Files.copy(in, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } finally {
            in.close();
        }
        job.log = "[" + Store.now() + "] 收件箱收到 " + name + "，等待自动作业处理\n";
        Store.addJob(job);
        resp.sendRedirect("/exchange/jobs?id=" + job.id);
    }

    private void fail(HttpServletResponse resp, String msg) throws IOException {
        resp.setStatus(400);
        Xweb.html(resp, "<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">"
                + "<title>收件箱</title><link rel=\"stylesheet\" href=\"/assets/anvil.css\"></head><body>"
                + "<main class=\"workspace\"><div class=\"card\"><h2>接收同步包</h2><div class=\"body\">"
                + "<div class=\"err\">" + Xweb.esc(msg) + "</div>"
                + "<a class=\"btn\" href=\"/exchange/inbox\">返回收件箱</a></div></div></main></body></html>");
    }

    private String jobTable(List<Store.Job> jobs) {
        if (jobs.isEmpty()) {
            return "<p class=\"muted\" style=\"margin:0;padding:12px\">收件箱还没有接收记录。</p>";
        }
        StringBuilder rows = new StringBuilder();
        for (int i = jobs.size() - 1; i >= 0; i--) {
            Store.Job j = jobs.get(i);
            rows.append("<tr><td class=\"num\"><a href=\"/exchange/jobs?id=").append(j.id).append("\">")
                    .append(j.id).append("</a></td>")
                    .append("<td>").append(Xweb.esc(j.partner)).append("</td>")
                    .append("<td>").append(Xweb.esc(j.fileName)).append("</td>")
                    .append("<td class=\"num\">").append(j.sizeText()).append("</td>")
                    .append("<td class=\"num\">").append(Xweb.esc(j.receivedAt)).append("</td>")
                    .append("<td>").append(Shell.badge(j.status, j.statusKind())).append("</td></tr>");
        }
        return "<table class=\"data\"><thead><tr><th>作业号</th><th>伙伴</th><th>同步包</th>"
                + "<th>大小</th><th>接收时间</th><th>状态</th></tr></thead><tbody>" + rows + "</tbody></table>";
    }
}
