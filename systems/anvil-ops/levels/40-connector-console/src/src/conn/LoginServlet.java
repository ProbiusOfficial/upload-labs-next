package conn;

import java.io.IOException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/** 登录。 */
public class LoginServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Xweb.html(resp, Page.login(""));
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!Auth.USER.equals(Xweb.param(req, "username")) || !Auth.PASS.equals(Xweb.param(req, "password"))) {
            resp.setStatus(401);
            Xweb.html(resp, Page.login("账号或口令不正确。"));
            return;
        }
        HttpSession s = req.getSession(true);
        s.setAttribute("user", Auth.USER);
        s.setAttribute("display", Auth.DISPLAY);
        Store.note("已登录：" + Auth.DISPLAY + "（" + Auth.USER + "）", "会话编号 " + s.getId());
        resp.sendRedirect("/manager/html");
    }
}
