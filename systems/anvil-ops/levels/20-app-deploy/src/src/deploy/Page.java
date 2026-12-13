package deploy;

import com.anvil.shell.Shell;
import java.util.List;

/** Tomcat Manager 风格的页面骨架（表格布局、金色分区条、运行行浅绿），见 docs/evidence/tomcat-manager.md。 */
public final class Page {

    private Page() {
    }

    public static String esc(String s) {
        return Shell.esc(s);
    }

    public static String head(String title) {
        return "<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">"
                + "<title>" + esc(title) + "</title>"
                + "<link rel=\"stylesheet\" href=\"/manager/css/manager.css\"></head><body>";
    }

    public static String brand() {
        return "<table class=\"grid\" style=\"border:none\"><tr>"
                + "<td class=\"row-left\" style=\"border:none\"><span class=\"mark\" style=\"font-size:20px;font-weight:bold;color:#525d76\">Anvil Ops</span>"
                + "<div class=\"sub\" style=\"font-size:11px;color:#555\">运维中台 · 应用部署台</div></td>"
                + "<td class=\"row-right\" style=\"border:none\"><span class=\"sub\" style=\"font-size:11px;color:#555\">沙箱环境 10.24.6.11</span></td>"
                + "</tr></table><hr class=\"rule\">";
    }

    public static String title(String text) {
        return "<table class=\"grid\" style=\"border:none\"><tr><td class=\"page-title\" style=\"border:none\">"
                + esc(text) + "</td></tr></table><br>";
    }

    public static String message() {
        String hint = Store.messageHint.isEmpty()
                ? ""
                : "<br><span class=\"sub\" style=\"font-size:11px;color:#555\">" + esc(Store.messageHint) + "</span>";
        return "<table class=\"grid\"><tr>"
                + "<td class=\"row-left\" width=\"10%\"><small><strong>Message:</strong></small>&nbsp;</td>"
                + "<td class=\"row-left\"><pre class=\"msg\">" + esc(Store.message) + "</pre>" + hint + "</td>"
                + "</tr></table><br>";
    }

    public static String bar(String text, int colspan) {
        return "<tr><td class=\"title\" colspan=\"" + colspan + "\">" + esc(text) + "</td></tr>";
    }

    public static String foot(String user) {
        return "<hr class=\"rule\"><table class=\"grid\" style=\"border:none\"><tr>"
                + "<td class=\"row-left small\" style=\"border:none;color:#555\">Anvil Ops 应用部署台 · 当前账号 "
                + esc(Store.display(user)) + "（" + esc(Store.role(user)) + "）· " + esc(Store.now()) + "</td>"
                + "<td class=\"row-right small\" style=\"border:none;color:#555\">Tomcat 9 · 沙箱命名空间 /sandbox</td>"
                + "</tr></table></body></html>";
    }

    public static String login(String message) {
        StringBuilder b = new StringBuilder(head("应用部署台 · 登录"));
        b.append(brand()).append(title("Anvil Ops 应用部署台"));
        if (message != null && !message.isEmpty()) {
            b.append("<table class=\"grid\"><tr><td class=\"row-left\"><small>")
                    .append(esc(message)).append("</small></td></tr></table><br>");
        }
        b.append("<table class=\"grid\"><tr>").append(bar("登录", 2)).append("</tr>");
        b.append("<form method=\"POST\" action=\"/manager/html/login\">");
        b.append("<tr><td class=\"row-right\" width=\"40%\"><small>用户名：</small></td>")
                .append("<td class=\"row-left\"><input type=\"text\" name=\"username\" size=\"24\" autocomplete=\"username\"></td></tr>");
        b.append("<tr><td class=\"row-right\"><small>口令：</small></td>")
                .append("<td class=\"row-left\"><input type=\"password\" name=\"password\" size=\"24\" autocomplete=\"current-password\"></td></tr>");
        b.append("<tr><td class=\"row-center\" colspan=\"2\"><input type=\"submit\" value=\"登录\"></td></tr>");
        b.append("</form></table>");
        b.append("<table class=\"grid\"><tr><td class=\"row-left small\" style=\"color:#555\">"
                + "本台仅供运维发布与回滚沙箱应用；平台内部应用不在本台管理范围内。</td></tr></table>");
        b.append("</body></html>");
        return b.toString();
    }

    public static String appsTable(List<Store.App> apps, String user, int consoleSessions) {
        StringBuilder b = new StringBuilder();
        b.append("<table class=\"grid\">");
        b.append(bar("Applications", 6));
        b.append("<tr><th>路径</th><th>版本</th><th>显示名</th><th>运行状态</th><th>会话</th><th>命令</th></tr>");
        for (Store.App a : apps) {
            boolean root = "/".equals(a.path);
            int sessions = root ? consoleSessions : 0;
            b.append("<tr class=\"").append(a.running ? "running" : "stopped").append("\">");
            b.append("<td class=\"row-left\"><small><a href=\"").append(esc(a.path.equals("/") ? "/" : a.path + "/"))
                    .append("\">").append(esc(a.path)).append("</a></small></td>");
            b.append("<td class=\"row-left\"><small>").append(a.version.isEmpty() ? "未指定" : esc(a.version)).append("</small></td>");
            b.append("<td class=\"row-left\"><small>").append(root ? "应用部署台" : "未指定").append("</small></td>");
            b.append("<td class=\"row-center\"><small>").append(a.running ? "true" : "false").append("</small></td>");
            b.append("<td class=\"row-center\"><small>").append(sessions).append("</small></td>");
            b.append("<td class=\"row-left\"><small>");
            if (root || !Store.inSandbox(a.path)) {
                b.append("受保护应用，本台不可操作");
            } else {
                b.append(form("stop", a.war, "Stop"));
                b.append(form("start", a.war, "Start"));
                b.append(form("reload", a.war, "Reload"));
                b.append(form("undeploy", a.war, "Undeploy"));
            }
            b.append("</small></td></tr>");
        }
        b.append("</table>");
        return b.toString();
    }

    private static String form(String action, String war, String label) {
        return "<form class=\"inline\" method=\"POST\" action=\"/manager/html/" + action + "\">"
                + "<input type=\"hidden\" name=\"war\" value=\"" + esc(war) + "\">"
                + "<input type=\"submit\" value=\"" + label + "\"></form> ";
    }
    public static String deploySection() {
        StringBuilder b = new StringBuilder("<table class=\"grid\">");
        b.append(bar("Deploy", 2));
        b.append("<tr><td class=\"row-left\" colspan=\"2\"><small><strong>Deploy directory or WAR file located on server</strong></small></td></tr>");
        b.append("<form method=\"POST\" action=\"/manager/html/deploy\">");
        b.append("<tr><td class=\"row-right\" width=\"40%\"><small>沙箱应用（Context Path）：</small></td>")
                .append("<td class=\"row-left\"><input type=\"text\" name=\"path\" size=\"32\"></td></tr>");
        b.append("<tr><td class=\"row-right\"><small>版本（并行部署）：</small></td>")
                .append("<td class=\"row-left\"><input type=\"text\" name=\"version\" size=\"16\"></td></tr>");
        b.append("<tr><td class=\"row-right\"><small>投放目录中的 WAR 路径：</small></td>")
                .append("<td class=\"row-left\"><input type=\"text\" name=\"warPath\" size=\"48\"></td></tr>");
        b.append("<tr><td class=\"row-center\" colspan=\"2\"><input type=\"submit\" value=\"Deploy\"></td></tr>");
        b.append("</form>");
        b.append("<tr><td class=\"row-left\" colspan=\"2\"><small><strong>WAR file to deploy</strong></small></td></tr>");
        b.append("<form method=\"POST\" enctype=\"multipart/form-data\" action=\"/manager/html/upload\">");
        b.append("<tr><td class=\"row-right\"><small>Select WAR file to upload</small></td>")
                .append("<td class=\"row-left\"><input type=\"file\" name=\"deployWar\" size=\"40\"></td></tr>");
        b.append("<tr><td class=\"row-center\" colspan=\"2\"><input type=\"submit\" value=\"Deploy\"></td></tr>");
        b.append("</form></table>");
        b.append("<table class=\"grid\"><tr><td class=\"row-left small\">")
                .append("沙箱规则：应用只能发布到 /sandbox/ 命名空间下；应用路径由 WAR 文件名按容器命名约定推导，"
                        + "版本号用于并行部署与回滚。平台内部应用在本台只读。</td></tr></table>");
        return b.toString();
    }

    public static String infoSection(String tomcat) {
        String jvm = System.getProperty("java.version", "");
        String vendor = System.getProperty("java.vendor", "");
        String os = System.getProperty("os.name", "");
        String osver = System.getProperty("os.version", "");
        String arch = System.getProperty("os.arch", "");
        String host = "—";
        try {
            host = java.net.InetAddress.getLocalHost().getHostName();
        } catch (Exception ignored) {
        }
        StringBuilder b = new StringBuilder("<table class=\"grid\">");
        b.append(bar("Server Information", 6));
        b.append("<tr><th>Tomcat 版本</th><th>JVM 版本</th><th>JVM 厂商</th><th>系统</th><th>系统版本 / 架构</th><th>主机名</th></tr>");
        b.append("<tr class=\"running\"><td class=\"row-center\"><small>").append(esc(tomcat)).append("</small></td>")
                .append("<td class=\"row-center\"><small>").append(esc(jvm)).append("</small></td>")
                .append("<td class=\"row-center\"><small>").append(esc(vendor)).append("</small></td>")
                .append("<td class=\"row-center\"><small>").append(esc(os)).append("</small></td>")
                .append("<td class=\"row-center\"><small>").append(esc(osver + " / " + arch)).append("</small></td>")
                .append("<td class=\"row-center\"><small>").append(esc(host)).append("</small></td></tr>");
        b.append("</table>");
        return b.toString();
    }
}
