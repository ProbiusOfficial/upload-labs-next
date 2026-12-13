package conn;

import java.io.IOException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.catalina.core.StandardContext;
import org.apache.tomcat.util.descriptor.web.FilterDef;
import org.apache.tomcat.util.descriptor.web.FilterMap;

/** 过滤链：直接读容器里已注册的过滤器定义与映射。 */
public class FiltersServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String user = Auth.user(req);
        if (user == null) {
            resp.sendRedirect("/manager/html/login");
            return;
        }
        StandardContext ctx = Ctx.self(getServletContext());
        StringBuilder b = new StringBuilder();
        b.append("<table class=\"grid\"><tr>").append(Page.bar("Filter Chain", 3)).append("</tr>")
                .append("<tr><th>过滤器</th><th>类</th><th>URL 映射</th></tr>");
        FilterDef[] defs = ctx.findFilterDefs();
        if (defs.length == 0) {
            b.append("<tr><td class=\"row-left\" colspan=\"3\"><small>当前没有注册的过滤器。</small></td></tr>");
        }
        for (FilterDef def : defs) {
            b.append("<tr><td class=\"row-left\"><small>").append(Page.esc(def.getFilterName())).append("</small></td>")
                    .append("<td class=\"row-left\"><small>").append(Page.esc(String.valueOf(def.getFilterClass()))).append("</small></td>")
                    .append("<td class=\"row-left\"><small>").append(Page.esc(mappings(ctx, def.getFilterName()))).append("</small></td></tr>");
        }
        b.append("</table>");
        b.append("<table class=\"grid\"><tr><td class=\"row-left\"><small>过滤器在应用启动时装入容器；之后即使来源文件被删除，已装入的过滤器仍在本应用内生效，"
                + "直到容器重启。请求计数可在首页查看。</small></td></tr></table>");
        Xweb.html(resp, Page.shell("过滤链", b.toString(), user));
    }

    static String summary(StandardContext ctx) {
        StringBuilder b = new StringBuilder();
        for (FilterDef def : ctx.findFilterDefs()) {
            if (b.length() > 0) {
                b.append("、");
            }
            b.append(def.getFilterName());
        }
        return b.length() == 0 ? "（空）" : b.toString();
    }

    private static String mappings(StandardContext ctx, String name) {
        StringBuilder b = new StringBuilder();
        for (FilterMap map : ctx.findFilterMaps()) {
            if (!name.equals(map.getFilterName())) {
                continue;
            }
            for (String pattern : map.getURLPatterns()) {
                if (b.length() > 0) {
                    b.append(" ");
                }
                b.append(pattern);
            }
        }
        return b.length() == 0 ? "（无映射）" : b.toString();
    }
}
