package deploy;

import java.io.IOException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class LoginServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (Auth.user(req) != null) {
            resp.sendRedirect("/manager/html");
            return;
        }
        Xweb.html(resp, Page.login(""));
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String u = Xweb.param(req, "username");
        String p = Xweb.param(req, "password");
        if (!Auth.login(req, u, p)) {
            resp.setStatus(401);
            Xweb.html(resp, Page.login("用户名或口令不正确。"));
            return;
        }
        resp.sendRedirect("/manager/html");
    }
}
