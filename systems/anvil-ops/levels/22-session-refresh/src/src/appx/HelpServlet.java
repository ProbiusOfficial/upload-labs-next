package appx;

import java.io.IOException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** 刷新说明：会话快照与刷新的使用说明。 */
public class HelpServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String user = Auth.user(req);
        if (user == null) {
            resp.sendRedirect("/manager/html/login");
            return;
        }
        StringBuilder b = new StringBuilder();
        b.append("<table class=\"grid\"><tr>").append(Page.bar("刷新与会话", 1)).append("</tr>")
                .append("<tr><td class=\"row-left\"><small>"
                + "<p>刷新应用会让容器停止并重新加载当前应用，正在处理的请求会中断。会话要跨刷新保留，需要三件事同时成立：</p>"
                + "<ol><li>刷新策略里的「自动刷新」打开，否则 WEB-INF/lib 的变化不会让应用重新加载；</li>"
                + "<li>「快照文件名」不为空，刷新时容器才会把会话写进文件，并在刷新完成后读回；</li>"
                + "<li>「应用目录」指向应用所在的目录，容器只在该目录下查找要部署的子目录。</li></ol>"
                + "<p>快照文件写在 <code>/var/anvil/snapshots</code> 下，控制台只允许改文件名，不允许写到这个目录之外。</p>"
                + "<p>手动刷新（应用表里的「刷新」按钮）不需要自动刷新开关，它直接让容器重新加载当前应用。</p>"
                + "</small></td></tr></table>");
        Xweb.html(resp, Page.shell("刷新说明", b.toString(), user));
    }
}
