package conn;

import java.io.IOException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.catalina.core.StandardContext;
import org.apache.tomcat.util.descriptor.web.FilterDef;

/** 连接器详情：目录、探测结果、当前过滤链里的过滤器。 */
public class ConnectorServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String user = Auth.user(req);
        if (user == null) {
            resp.sendRedirect("/manager/html/login");
            return;
        }
        String id = Xweb.param(req, "id");
        if (id.isEmpty()) {
            resp.setStatus(400);
            Xweb.html(resp, Xweb.refusal("缺少连接器编号", "请从连接器表进入详情页。", "/manager/html"));
            return;
        }
        StandardContext ctx = Ctx.self(getServletContext());
        Store.Probe p = Store.probe(id);
        StringBuilder b = new StringBuilder();
        b.append("<table class=\"grid\"><tr>").append(Page.bar("Connector", 2)).append("</tr>")
                .append("<tr><td class=\"row-left\" width=\"26%\"><small>连接器</small></td><td class=\"row-left\"><small>")
                .append(Page.esc(id)).append("</small></td></tr>")
                .append("<tr><td class=\"row-left\"><small>部署路径</small></td><td class=\"row-left\"><small>/connectors/")
                .append(Page.esc(id)).append("</small></td></tr>")
                .append("<tr><td class=\"row-left\"><small>清理状态</small></td><td class=\"row-left\"><small>")
                .append(p != null && !java.nio.file.Files.exists(Store.probeFile(p.file)) ? "已清理" : "未清理").append("</small></td></tr></table>");

        b.append("<table class=\"grid\"><tr>").append(Page.bar("Health Probe", 2)).append("</tr>");
        if (p == null) {
            b.append("<tr><td class=\"row-left\" colspan=\"2\"><small>没有探测记录。</small></td></tr>");
        } else {
            b.append("<tr><td class=\"row-left\" width=\"26%\"><small>探测时间</small></td><td class=\"row-left\"><small>")
                    .append(Page.time(p.at)).append("</small></td></tr>")
                    .append("<tr><td class=\"row-left\"><small>探针就绪</small></td><td class=\"row-left\"><small>")
                    .append(p.deployed).append("</small></td></tr>")
                    .append("<tr><td class=\"row-left\"><small>状态码</small></td><td class=\"row-left\"><small>")
                    .append(p.code).append("</small></td></tr>")
                    .append("<tr><td class=\"row-left\"><small>响应字节数</small></td><td class=\"row-left\"><small>")
                    .append(p.bytes).append("</small></td></tr>")
                    .append("<tr><td class=\"row-left\"><small>耗时</small></td><td class=\"row-left\"><small>")
                    .append(p.millis).append(" ms</small></td></tr>")
                    .append("<tr><td class=\"row-left\"><small>响应内容</small></td><td class=\"row-left\"><small>"
                    + "只记录状态码与字节数，不回显内容。</small></td></tr>");
        }
        b.append("</table>");

        b.append("<table class=\"grid\"><tr>").append(Page.bar("Filter Chain", 2)).append("</tr>");
        for (FilterDef def : ctx.findFilterDefs()) {
            String cls = String.valueOf(def.getFilterClass());
            b.append("<tr><td class=\"row-left\" width=\"26%\"><small>").append(Page.esc(def.getFilterName()))
                    .append("</small></td><td class=\"row-left\"><small>").append(Page.esc(cls)).append("</small></td></tr>");
        }
        b.append("</table>");

        b.append("<table class=\"grid\"><tr>").append(Page.bar("Commands", 2)).append("</tr>")
                .append("<tr><td class=\"row-left\" colspan=\"2\"><form class=\"inline\" method=\"post\" action=\"/manager/html/connector\">")
                .append("<input type=\"hidden\" name=\"id\" value=\"").append(Page.esc(id)).append("\">")
                .append("<input type=\"hidden\" name=\"action\" value=\"delete\">")
                .append("<input type=\"submit\" value=\"删除探针页面\"></form> ")
                .append("<small><a href=\"/manager/html\">返回连接器表</a></small></td></tr></table>");
        Xweb.html(resp, Page.shell("连接器详情", b.toString(), user));
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (Auth.user(req) == null) {
            resp.setStatus(401);
            Xweb.html(resp, Page.login("会话已失效，请重新登录。"));
            return;
        }
        String id = Xweb.param(req, "id");
        if (id.isEmpty()) {
            resp.setStatus(400);
            Xweb.html(resp, Xweb.refusal("缺少连接器编号", "请从连接器表进入详情页。", "/manager/html"));
            return;
        }
        if (Store.probe(id) != null) {
            java.nio.file.Files.deleteIfExists(Store.probeFile(Store.probe(id).file));
        }
        Store.cleanupLog.add("手动清理探针页面 " + id + ".jsp");
        Xweb.back(resp, "已清理探针页面 " + id + "。", "已装入容器的过滤器不受文件删除影响。");
    }
}
