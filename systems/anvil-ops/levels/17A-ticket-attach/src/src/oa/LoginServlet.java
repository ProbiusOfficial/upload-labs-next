package oa;

import com.anvil.shell.Shell;
import java.io.IOException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/** 协同账号登录。 */
public class LoginServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        render(resp, null);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String user = Web.param(req, "username");
        String pass = Web.param(req, "password");
        String expect = user.isEmpty() ? null : Data.PASSWORDS.get(user);
        if (expect != null && expect.equals(pass)) {
            HttpSession s = req.getSession(true);
            s.setAttribute("user", user);
            resp.sendRedirect("/seeyon/workspace");
            return;
        }
        resp.setStatus(401);
        render(resp, "账号或密码不正确，请重新输入。");
    }

    private void render(HttpServletResponse resp, String error) throws IOException {
        String form = "<form method=\"post\" action=\"/seeyon/login\">"
                + "<label class=\"field\"><span>协同账号</span>"
                + "<input type=\"text\" name=\"username\" autocomplete=\"username\" placeholder=\"如 zhangwei\"></label>"
                + "<label class=\"field\"><span>密码</span>"
                + "<input type=\"password\" name=\"password\" autocomplete=\"current-password\" placeholder=\"请输入密码\"></label>"
                + "<button class=\"btn primary\" type=\"submit\">登 录</button>"
                + "</form>";
        Web.html(resp, Shell.loginPage("Anvil Ops 协同办公", "协同工作平台", form, error,
                "演示账号：zhangwei / Anvil@2026（综合办公室）"));
    }
}
