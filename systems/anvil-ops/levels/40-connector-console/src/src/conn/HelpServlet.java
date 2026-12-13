package conn;

import java.io.IOException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** 部署说明。 */
public class HelpServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String user = Auth.user(req);
        if (user == null) {
            resp.sendRedirect("/manager/html/login");
            return;
        }
        StringBuilder b = new StringBuilder();
        b.append("<table class=\"grid\"><tr>").append(Page.bar("连接器部署流程", 1)).append("</tr>")
                .append("<tr><td class=\"row-left\"><small>"
                + "<ol><li>选择连接器探针页面（.jsp），平台把它部署到控制台的探针目录 <code>/probes/&lt;编号&gt;.jsp</code>；</li>"
                + "<li>平台以内部请求跑一次健康探测，记录状态码、响应字节数与耗时，不回显响应内容；</li>"
                + "<li>探测结束立即把探针页面换成占位内容并清理；</li>"
                + "<li>清理计划页可以查看清理记录与遗留目录。</li></ol>"
                + "<p>过滤链页展示本应用当前装入容器的过滤器。过滤器在应用启动时装入，文件被删除不会让它退出，"
                + "要等容器重启才会重新装配。</p>"
                + "<p>探针页面由运维提供，用于确认连接器能否在容器里正常初始化。</p>"
                + "</small></td></tr></table>");
        Xweb.html(resp, Page.shell("部署说明", b.toString(), user));
    }
}
