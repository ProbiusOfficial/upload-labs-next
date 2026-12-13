package appx;

import java.io.IOException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.catalina.core.StandardContext;

/** 刷新应用：请求返回后在后台执行一次容器 reload，会话按快照策略保留。 */
public class ReloadServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (Auth.user(req) == null) {
            resp.setStatus(401);
            Xweb.html(resp, Page.login("会话已失效，请重新登录后再刷新应用。"));
            return;
        }
        final StandardContext ctx = Ctx.self(getServletContext());
        Store.note("已提交刷新请求。", "刷新完成后当前会话会按快照策略恢复。");
        Thread t = new Thread(() -> {
            try {
                Thread.sleep(400);
                ctx.reload();
            } catch (Exception ignored) {
                // 刷新失败由下一次访问的结果体现
            }
        }, "anvil-reload");
        t.setDaemon(true);
        t.start();
        resp.sendRedirect("/manager/html");
    }
}
