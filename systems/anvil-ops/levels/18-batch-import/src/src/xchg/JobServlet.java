package xchg;

import com.anvil.shell.Shell;
import java.io.IOException;
import java.util.List;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** 传输作业：列表与作业详情。 */
public class JobServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!Xweb.require(req, resp)) {
            return;
        }
        String id = Xweb.param(req, "id");
        if (!id.isEmpty()) {
            detail(req, resp, id);
            return;
        }
        StringBuilder b = new StringBuilder(2048);
        b.append("<div class=\"crumbs\">数据交换 / 传输作业</div>");
        b.append(Shell.card("作业队列", "<span class=\"more\">共 " + Store.jobs().size() + " 个</span>",
                table(Store.jobs()), true));
        Xweb.html(resp, Xweb.page(req, "/exchange/jobs", b.toString()));
    }

    private void detail(HttpServletRequest req, HttpServletResponse resp, String id) throws IOException {
        Store.Job job = Store.job(id);
        if (job == null) {
            resp.setStatus(404);
            Xweb.html(resp, Xweb.page(req, "/exchange/jobs",
                    "<div class=\"card\"><div class=\"body\"><p class=\"muted\">未找到该作业。</p></div></div>"));
            return;
        }
        StringBuilder b = new StringBuilder(4096);
        b.append("<div class=\"crumbs\"><a href=\"/exchange/jobs\">传输作业</a> / ").append(Xweb.esc(job.id)).append("</div>");
        b.append("<div class=\"grid g2\">");
        StringBuilder meta = new StringBuilder();
        meta.append("<table class=\"data\"><tbody>")
                .append(row("作业号", job.id)).append(row("伙伴", job.partner))
                .append(row("同步包", job.fileName)).append(row("大小", job.sizeText()))
                .append(row("接收时间", job.receivedAt)).append(row("状态", job.status))
                .append("</tbody></table>");
        b.append(Shell.card("作业信息", "<span class=\"more\">" + Shell.badge(job.status, job.statusKind()) + "</span>",
                meta.toString(), true));
        StringBuilder entry = new StringBuilder();
        if (job.entries.isEmpty()) {
            entry.append("<p class=\"muted\" style=\"margin:0\">尚未解包。</p>");
        } else {
            entry.append("<ul class=\"attach-list\">");
            for (String e : job.entries) {
                entry.append("<li><span class=\"ico\">包</span>").append(Xweb.esc(e)).append("</li>");
            }
            entry.append("</ul>");
        }
        b.append(Shell.card("包内条目", "", entry.toString(), false));
        b.append("</div>");
        b.append("<div style=\"margin-top:14px\">").append(Shell.card("处理日志", "", "<pre class=\"log\" id=\"joblog\">"
                + Xweb.esc(job.log) + "</pre>"
                + "<p style=\"margin:10px 0 0\"><a class=\"btn\" href=\"/exchange/jobs?id=" + job.id + "\">刷新</a> "
                + "<a class=\"btn\" href=\"/exchange/jobs\">返回列表</a></p>", false)).append("</div>");
        boolean running = "已接收".equals(job.status) || "处理中".equals(job.status);
        if (running) {
            b.append("<script>setTimeout(function(){location.reload()},4000)</script>");
        }
        Xweb.html(resp, Xweb.page(req, "/exchange/jobs", b.toString()));
    }

    private String row(String k, String v) {
        return "<tr><td class=\"muted\" style=\"width:120px\">" + Xweb.esc(k) + "</td><td>" + Xweb.esc(v) + "</td></tr>";
    }

    private String table(List<Store.Job> jobs) {
        if (jobs.isEmpty()) {
            return "<p class=\"muted\" style=\"margin:0;padding:12px\">暂无传输作业。</p>";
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
