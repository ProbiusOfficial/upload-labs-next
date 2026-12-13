package conn;

import java.io.IOException;
import java.io.PrintWriter;
import javax.servlet.http.HttpServletResponse;

/** HTTP 小工具。 */
public final class Xweb {

    private Xweb() {
    }

    public static String param(javax.servlet.http.HttpServletRequest req, String name) {
        String v = req.getParameter(name);
        return v == null ? "" : v.trim();
    }

    public static void html(HttpServletResponse resp, String body) throws IOException {
        resp.setContentType("text/html;charset=UTF-8");
        PrintWriter w = resp.getWriter();
        w.write(body);
        w.flush();
    }

    public static void back(HttpServletResponse resp, String message, String hint) throws IOException {
        Store.note(message, hint);
        resp.sendRedirect("/manager/html");
    }

    public static String refusal(String title, String text, String back) {
        return Page.head(title) + Page.brand("连接器管理") + Page.title(title)
                + "<table class=\"grid\"><tr><td class=\"row-left\"><small>" + Page.esc(text) + "</small></td></tr></table>"
                + "<table class=\"grid\"><tr><td class=\"row-left\"><small><a href=\"" + back
                + "\">返回</a></small></td></tr></table></body></html>";
    }
}
