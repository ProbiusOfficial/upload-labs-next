package xchg;

import com.anvil.shell.Shell;
import java.io.IOException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** 收件箱策略：外来作业自动执行开关。 */
public class SettingsServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!Xweb.require(req, resp)) {
            return;
        }
        StringBuilder b = new StringBuilder(2048);
        b.append("<div class=\"crumbs\">数据交换 / 收件箱策略</div>");
        String form = "<form method=\"post\" action=\"/exchange/settings\">"
                + "<label class=\"field\"><span>外来作业自动执行</span>"
                + "<label style=\"display:block;font-weight:400\"><input type=\"checkbox\" name=\"autorun\" value=\"on\""
                + (Store.autorun ? " checked" : "") + "> 收件箱收到同步包后，按包内作业清单自动执行</label>"
                + "<div class=\"muted\" style=\"margin-top:8px\">关闭后，新到的作业只进入人工处理队列，需在传输作业页逐个人工放行。</div>"
                + "</label>"
                + "<button class=\"btn primary\" type=\"submit\" style=\"margin-top:10px\">保存策略</button></form>";
        b.append(Shell.card("收件箱策略", "", form, false));
        b.append("<div style=\"margin-top:14px\">").append(Shell.card("当前状态", "",
                "<table class=\"data\"><tbody><tr><td class=\"muted\" style=\"width:160px\">自动执行</td><td>"
                + (Store.autorun ? "已开启" : "已关闭") + "</td></tr>"
                + "<tr><td class=\"muted\">最近修改</td><td>"
                + (Store.autorunChangedAt.isEmpty() ? "—" : Store.autorunChangedAt) + "</td></tr>"
                + "<tr><td class=\"muted\">产品默认</td><td>开启（安装后即按包内清单自动处理）</td></tr>"
                + "</tbody></table>", true)).append("</div>");
        Xweb.html(resp, Xweb.page(req, "/exchange/settings", b.toString()));
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!Xweb.require(req, resp)) {
            return;
        }
        Store.autorun = "on".equals(Xweb.param(req, "autorun"));
        Store.autorunChangedAt = Store.now() + " 由 " + Store.USERS.getOrDefault(Xweb.operator(req), "")
                + " 修改为" + (Store.autorun ? "开启" : "关闭");
        resp.sendRedirect("/exchange/settings");
    }
}
