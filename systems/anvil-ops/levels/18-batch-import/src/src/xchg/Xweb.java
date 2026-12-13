package xchg;

import com.anvil.shell.Shell;
import java.io.IOException;
import java.io.PrintWriter;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/** 数据交换控制台的公共页面方法。 */
public final class Xweb {

    static final String[][] NAV = {
        {"/exchange/console", "概览"},
        {"/exchange/partners", "伙伴连接"},
        {"/exchange/inbox", "收件箱"},
        {"/exchange/jobs", "传输作业"},
        {"/exchange/settings", "收件箱策略"}
    };

    private Xweb() {
    }

    static String operator(HttpServletRequest req) {
        HttpSession s = req.getSession(false);
        if (s == null) {
            return null;
        }
        Object u = s.getAttribute("operator");
        return u == null ? null : String.valueOf(u);
    }

    static boolean require(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (operator(req) == null) {
            resp.sendRedirect("/exchange/login");
            return false;
        }
        return true;
    }

    static String esc(String s) {
        return Shell.esc(s);
    }

    static void html(HttpServletResponse resp, String body) throws IOException {
        resp.setCharacterEncoding("UTF-8");
        resp.setContentType("text/html; charset=UTF-8");
        PrintWriter out = resp.getWriter();
        out.write(body);
        out.flush();
    }

    static void json(HttpServletResponse resp, int code, String body) throws IOException {
        resp.setStatus(code);
        resp.setCharacterEncoding("UTF-8");
        resp.setContentType("application/json; charset=UTF-8");
        resp.getWriter().write(body);
        resp.getWriter().flush();
    }

    static String param(HttpServletRequest req, String name) {
        String v = req.getParameter(name);
        return v == null ? "" : v.trim();
    }

    static String page(HttpServletRequest req, String active, String content) {
        String op = operator(req);
        return Shell.page("Anvil Ops 数据交换", "文件传输与作业控制台", "/exchange/console",
                op == null ? "" : Store.USERS.getOrDefault(op, op), "/exchange/logout", NAV, active,
                "", "<div class=\"sidebar-layout\">" + side(active) + "<div class=\"console-main\">"
                        + content + "</div></div>");
    }

    private static String side(String active) {
        StringBuilder b = new StringBuilder(1024);
        b.append("<nav class=\"console-side\"><h3>传输控制台</h3>");
        for (String[] item : NAV) {
            b.append("<a href=\"").append(esc(item[0])).append("\"")
                    .append(active.equals(item[0]) ? " class=\"on\"" : "").append(">")
                    .append(esc(item[1])).append("</a>");
        }
        b.append("<h3>运行状态</h3><a href=\"/exchange/settings\">自动作业：")
                .append(Store.autorun ? "已开启" : "已关闭").append("</a>")
                .append("<a href=\"/exchange/jobs\">作业队列：").append(Store.jobs().size())
                .append(" 个</a></nav>");
        return b.toString();
    }

    static String kpi(String[][] items) {
        StringBuilder b = new StringBuilder(512);
        b.append("<div class=\"kpi\">");
        for (String[] row : items) {
            b.append("<div><b>").append(esc(row[0])).append("</b><small>")
                    .append(esc(row[1])).append("</small></div>");
        }
        b.append("</div>");
        return b.toString();
    }
}
