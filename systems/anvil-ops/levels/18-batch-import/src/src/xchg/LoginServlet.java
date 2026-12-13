package xchg;

import com.anvil.shell.Shell;
import java.io.IOException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/** 数据交换控制台登录。 */
public class LoginServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        render(resp, null);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String user = Xweb.param(req, "username");
        String pass = Xweb.param(req, "password");
        String expect = user.isEmpty() ? null : Store.PASSWORDS.get(user);
        if (expect != null && expect.equals(pass)) {
            HttpSession s = req.getSession(true);
            s.setAttribute("operator", user);
            resp.sendRedirect("/exchange/console");
            return;
        }
        resp.setStatus(401);
        render(resp, "账号或密码不正确，请重新输入。");
    }

    private void render(HttpServletResponse resp, String error) throws IOException {
        String form = "<form method=\"post\" action=\"/exchange/login\">"
                + "<label class=\"field\"><span>运维账号</span>"
                + "<input type=\"text\" name=\"username\" autocomplete=\"username\" placeholder=\"如 opsadmin\"></label>"
                + "<label class=\"field\"><span>密码</span>"
                + "<input type=\"password\" name=\"password\" autocomplete=\"current-password\"></label>"
                + "<button class=\"btn primary\" type=\"submit\">登 录</button></form>";
        Xweb.html(resp, Shell.loginPage("Anvil Ops 数据交换", "文件传输与作业控制台", form, error,
                "演示账号：opsadmin / Anvil@2026（数据交换运维）"));
    }
}
