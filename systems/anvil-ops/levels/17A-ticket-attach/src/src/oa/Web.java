package oa;

import java.io.IOException;
import java.io.PrintWriter;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/** Servlet 公共方法：登录态、输出编码、跳转。 */
public final class Web {

    private Web() {
    }

    public static String login(HttpServletRequest req) {
        HttpSession s = req.getSession(false);
        if (s == null) {
            return null;
        }
        Object u = s.getAttribute("user");
        return u == null ? null : String.valueOf(u);
    }

    public static String display(String login) {
        if (login == null) {
            return "";
        }
        String d = Data.USERS.get(login);
        return d == null ? login : d;
    }

    public static boolean require(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (login(req) == null) {
            resp.sendRedirect("/seeyon/login");
            return false;
        }
        return true;
    }

    public static void html(HttpServletResponse resp, String body) throws IOException {
        resp.setCharacterEncoding("UTF-8");
        resp.setContentType("text/html; charset=UTF-8");
        PrintWriter out = resp.getWriter();
        out.write(body);
        out.flush();
    }

    public static void json(HttpServletResponse resp, int code, String body) throws IOException {
        resp.setStatus(code);
        resp.setCharacterEncoding("UTF-8");
        resp.setContentType("application/json; charset=UTF-8");
        PrintWriter out = resp.getWriter();
        out.write(body);
        out.flush();
    }

    public static String esc(String s) {
        return com.anvil.shell.Shell.esc(s);
    }

    public static String param(HttpServletRequest req, String name) {
        String v = req.getParameter(name);
        return v == null ? "" : v.trim();
    }
}
