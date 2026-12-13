package xchg;

import com.anvil.shell.Shell;
import java.io.IOException;
import java.util.List;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** 控制台概览。 */
public class ConsoleServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!Xweb.require(req, resp)) {
            return;
        }
        List<Store.Job> jobs = Store.jobs();
        int enabled = 0;
        for (Store.Partner p : Store.PARTNERS.values()) {
            if ("启用".equals(p.enabled)) {
                enabled++;
            }
        }
        int pending = 0;
        for (Store.Job j : jobs) {
            if (!"已处理".equals(j.status) && !"处理失败".equals(j.status)) {
                pending++;
            }
        }
        StringBuilder b = new StringBuilder(4096);
        b.append("<div class=\"crumbs\">数据交换 / 概览</div>");
        b.append(Xweb.kpi(new String[][]{
            {String.valueOf(Store.PARTNERS.size()), "伙伴连接（启用 " + enabled + "）"},
            {String.valueOf(jobs.size()), "收件箱作业"},
            {String.valueOf(pending), "待处理作业"},
            {Store.autorun ? "自动" : "人工", "收件箱处理方式"}
        }));
        b.append("<div class=\"grid g2\" style=\"margin-top:14px\">");
        b.append(Shell.card("最近传输", "<a class=\"more\" href=\"/exchange/jobs\">全部作业 &rsaquo;</a>",
                recent(jobs), true));
        StringBuilder side = new StringBuilder();
        side.append("<p style=\"margin:0 0 10px\" class=\"muted\">收件箱接收伙伴推送的同步包，由后台扫描作业按包内清单处理；")
                .append("控制台不提供包文件下载，处理结果写入作业日志。</p>")
                .append("<p style=\"margin:0 0 10px\">自动作业：<b>")
                .append(Store.autorun ? "已开启" : "已关闭").append("</b></p>")
                .append("<a class=\"btn\" href=\"/exchange/inbox\">前往收件箱</a> ")
                .append("<a class=\"btn\" href=\"/exchange/settings\">处理策略</a>");
        b.append(Shell.card("收件箱与自动作业", "", side.toString(), false));
        b.append("</div>");
        b.append("<div class=\"grid g2\" style=\"margin-top:14px\">");
        b.append(Shell.card("伙伴连接", "<a class=\"more\" href=\"/exchange/partners\">管理 &rsaquo;</a>",
                partnerTable(), true));
        b.append(Shell.card("同步包格式", "", sample(), false));
        b.append("</div>");
        Xweb.html(resp, Xweb.page(req, "/exchange/console", b.toString()));
    }

    private String recent(List<Store.Job> jobs) {
        if (jobs.isEmpty()) {
            return "<p class=\"muted\" style=\"margin:0;padding:12px\">收件箱还没有作业。</p>";
        }
        StringBuilder rows = new StringBuilder();
        int n = 0;
        for (int i = jobs.size() - 1; i >= 0 && n < 6; i--, n++) {
            Store.Job j = jobs.get(i);
            rows.append("<tr><td class=\"num\"><a href=\"/exchange/jobs?id=").append(j.id).append("\">")
                    .append(j.id).append("</a></td>")
                    .append("<td>").append(Xweb.esc(j.partner)).append("</td>")
                    .append("<td>").append(Xweb.esc(j.fileName)).append("</td>")
                    .append("<td class=\"num\">").append(Xweb.esc(j.receivedAt)).append("</td>")
                    .append("<td>").append(Shell.badge(j.status, j.statusKind())).append("</td></tr>");
        }
        return "<table class=\"data\"><thead><tr><th>作业号</th><th>伙伴</th><th>同步包</th>"
                + "<th>接收时间</th><th>状态</th></tr></thead><tbody>" + rows + "</tbody></table>";
    }

    private String partnerTable() {
        StringBuilder rows = new StringBuilder();
        for (Store.Partner p : Store.PARTNERS.values()) {
            rows.append("<tr><td class=\"num\">").append(p.id).append("</td>")
                    .append("<td>").append(Xweb.esc(p.name)).append("</td>")
                    .append("<td>").append(Xweb.esc(p.protocol)).append("</td>")
                    .append("<td class=\"num\">").append(Xweb.esc(p.host)).append("</td>")
                    .append("<td>").append(Xweb.esc(p.direction)).append("</td>")
                    .append("<td>").append(Shell.badge(p.enabled, "启用".equals(p.enabled) ? "done" : "recv"))
                    .append("</td></tr>");
        }
        return "<table class=\"data\"><thead><tr><th>编号</th><th>伙伴</th><th>协议</th>"
                + "<th>地址</th><th>方向</th><th>状态</th></tr></thead><tbody>" + rows + "</tbody></table>";
    }

    private String sample() {
        return "<p style=\"margin:0 0 10px\" class=\"muted\">同步包为 ZIP，根目录必须包含 MANIFEST.TXT：</p>"
                + "<pre class=\"code\">bundle=quarter-close\npartner=huadong-logistics\naction=import\nscript=import.sh\nrecords=2</pre>"
                + "<p style=\"margin:10px 0 0\"><a class=\"btn\" href=\"/samples/sample-sync.zip\">下载示例同步包</a></p>";
    }
}
