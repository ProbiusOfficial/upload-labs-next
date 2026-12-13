package xchg;

import com.anvil.shell.Shell;
import java.io.IOException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** 伙伴连接管理。 */
public class PartnerServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!Xweb.require(req, resp)) {
            return;
        }
        StringBuilder b = new StringBuilder(2048);
        b.append("<div class=\"crumbs\">数据交换 / 伙伴连接</div>");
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
        b.append(Shell.card("伙伴连接", "<span class=\"more\">共 " + Store.PARTNERS.size() + " 个</span>",
                "<table class=\"data\"><thead><tr><th>编号</th><th>伙伴</th><th>协议</th><th>地址</th>"
                + "<th>方向</th><th>状态</th></tr></thead><tbody>" + rows + "</tbody></table>", true));
        String form = "<form method=\"post\" action=\"/exchange/partners\">"
                + "<label class=\"field\"><span>伙伴名称</span><input type=\"text\" name=\"name\" required></label>"
                + "<label class=\"field\"><span>传输协议</span><select name=\"protocol\">"
                + "<option>SFTP</option><option>AS2</option><option>OFTP2</option></select></label>"
                + "<label class=\"field\"><span>地址</span><input type=\"text\" name=\"host\" placeholder=\"10.20.8.14:5022\"></label>"
                + "<label class=\"field\"><span>方向</span><select name=\"direction\">"
                + "<option>接收</option><option>发送</option><option>双向</option></select></label>"
                + "<button class=\"btn primary\" type=\"submit\">新增伙伴</button></form>";
        b.append("<div style=\"margin-top:14px\">").append(Shell.card("新增伙伴连接", "", form, false)).append("</div>");
        Xweb.html(resp, Xweb.page(req, "/exchange/partners", b.toString()));
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!Xweb.require(req, resp)) {
            return;
        }
        String name = Xweb.param(req, "name");
        if (!name.isEmpty()) {
            Store.Partner p = new Store.Partner();
            p.id = Store.nextPartnerId();
            p.name = name;
            p.protocol = Xweb.param(req, "protocol");
            p.host = Xweb.param(req, "host");
            p.direction = Xweb.param(req, "direction");
            p.enabled = "启用";
            Store.PARTNERS.put(p.id, p);
        }
        resp.sendRedirect("/exchange/partners");
    }
}
