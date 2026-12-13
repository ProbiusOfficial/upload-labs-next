package conn;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.catalina.core.StandardContext;

/** 连接器管理台首页：连接器表 + 过滤链 + 部署区 + 请求计数。 */
public class ConsoleServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String user = Auth.user(req);
        if (user == null) {
            resp.sendRedirect("/manager/html/login");
            return;
        }
        StandardContext ctx = Ctx.self(getServletContext());
        List<String> live = Store.connectors();
        StringBuilder b = new StringBuilder();
        b.append("<table class=\"grid\"><tr>").append(Page.bar("Connectors", 5)).append("</tr>");
        b.append("<tr><th>连接器</th><th>路径</th><th>状态</th><th>最近探测</th><th>命令</th></tr>");
        if (live.isEmpty() && Store.probes.isEmpty()) {
            b.append("<tr><td class=\"row-left\" colspan=\"5\"><small>还没有部署过连接器。</small></td></tr>");
        }
        for (String id : live) {
            b.append("<tr class=\"running\"><td class=\"row-left\"><small>").append(Page.esc(id)).append("</small></td>")
                    .append("<td class=\"row-left\"><small>/probes/").append(Page.esc(id)).append(".jsp</small></td>")
                    .append("<td class=\"row-center\"><small>探针页面仍存在</small></td>")
                    .append("<td class=\"row-center\"><small>").append(probeText(Store.probe(id))).append("</small></td>")
                    .append("<td class=\"row-center\"><small><a href=\"/manager/html/connector?id=").append(Page.esc(id))
                    .append("\">详情</a></small></td></tr>");
        }
        for (Store.Probe p : Store.probes) {
            if (live.contains(p.id)) {
                continue;
            }
            b.append("<tr><td class=\"row-left\"><small>").append(Page.esc(p.id)).append("</small></td>")
                    .append("<td class=\"row-left\"><small>/probes/").append(Page.esc(p.id)).append(".jsp</small></td>")
                    .append("<td class=\"row-center\"><small>已清理</small></td>")
                    .append("<td class=\"row-center\"><small>").append(probeText(p)).append("</small></td>")
                    .append("<td class=\"row-center\"><small><a href=\"/manager/html/connector?id=").append(Page.esc(p.id))
                    .append("\">详情</a></small></td></tr>");
        }
        b.append("</table>");

        b.append("<table class=\"grid\"><tr>").append(Page.bar("部署连接器", 2)).append("</tr>")
                .append("<tr><td class=\"row-left\" colspan=\"2\"><small>连接器以探针页面的形式部署到控制台的探针目录，平台上跑一次健康探测后立即清理。"
                + "探测响应只记录状态码与字节数，不回显内容。</small>")
                .append("<form method=\"post\" action=\"/manager/html/deploy\" enctype=\"multipart/form-data\">")
                .append("<small>探针页面（.jsp）：<input type=\"file\" name=\"probeFile\" size=\"34\"> ")
                .append("<input type=\"submit\" value=\"部署并探测\"></small></form></td></tr>")
                .append("<tr><td class=\"row-left\"><small>当前过滤链</small></td><td class=\"row-left\"><small>")
                .append(Page.esc(FiltersServlet.summary(ctx))).append(" ｜ <a href=\"/manager/html/filters\">查看过滤链</a></small></td></tr>")
                .append("</table>");

        b.append("<table class=\"grid\"><tr>").append(Page.bar("请求计数", 2)).append("</tr>")
                .append("<tr><td class=\"row-left\" width=\"26%\"><small>累计请求</small></td><td class=\"row-left\"><small>")
                .append(CountingListener.TOTAL.get()).append("</small></td></tr>")
                .append("<tr><td class=\"row-left\"><small>清理记录</small></td><td class=\"row-left\"><small>")
                .append(Page.esc(Store.cleanupLog.isEmpty() ? "（无）" : String.join("；", Store.cleanupLog))).append("</small></td></tr></table>");

        b.append("<table class=\"grid\"><tr>").append(Page.bar("平台", 2)).append("</tr>")
                .append("<tr><td class=\"row-left\" width=\"26%\"><small>容器</small></td><td class=\"row-left\"><small>")
                .append(Page.esc(getServletContext().getServerInfo())).append("</small></td></tr>")
                .append("<tr><td class=\"row-left\"><small>JVM</small></td><td class=\"row-left\"><small>")
                .append(Page.esc(System.getProperty("java.version"))).append("</small></td></tr></table>");

        Xweb.html(resp, Page.shell("Anvil Ops 连接器管理台", b.toString(), user));
    }

    private String probeText(Store.Probe p) {
        if (p == null) {
            return "未探测";
        }
        return Page.esc("HTTP " + p.code + " · " + p.bytes + " 字节 · " + p.millis + " ms");
    }
}
