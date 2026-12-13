package apps;

import com.anvil.shell.Shell;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.List;

/** Tomcat Manager 风格的组件管理台页面骨架（见 docs/evidence/tomcat-manager.md）。 */
public final class Page {

    private Page() {
    }

    public static String esc(String s) {
        return Shell.esc(s);
    }

    public static String url(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return s;
        }
    }

    public static String head(String title) {
        return "<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">"
                + "<title>" + esc(title) + "</title>"
                + "<link rel=\"stylesheet\" href=\"/manager/css/manager.css\"></head><body>";
    }

    public static String brand() {
        return "<table class=\"grid\" style=\"border:none\"><tr>"
                + "<td class=\"row-left\" style=\"border:none\"><span style=\"font-size:20px;font-weight:bold;color:#525d76\">Anvil Ops</span>"
                + "<div style=\"font-size:11px;color:#555\">运维中台 · 组件管理台</div></td>"
                + "<td class=\"row-right\" style=\"border:none\"><span style=\"font-size:11px;color:#555\">组件沙箱 · 已启用包审计</span></td>"
                + "</tr></table><hr class=\"rule\">";
    }

    public static String title(String text) {
        return "<table class=\"grid\" style=\"border:none\"><tr><td class=\"page-title\" style=\"border:none\">"
                + esc(text) + "</td></tr></table><br>";
    }

    public static String message() {
        String hint = Store.messageHint.isEmpty()
                ? ""
                : "<br><span style=\"font-size:11px;color:#555\">" + esc(Store.messageHint) + "</span>";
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
                + "<td class=\"row-left\" style=\"border:none;color:#555;font-size:11px\">Anvil Ops 组件管理台 · 当前账号 "
                + esc(Store.display(user)) + "（" + esc(Store.role(user)) + "）· " + esc(Store.now()) + "</td>"
                + "<td class=\"row-right\" style=\"border:none;color:#555;font-size:11px\">Tomcat 9 · 组件命名空间 /apps</td>"
                + "</tr></table></body></html>";
    }

    public static String login(String message) {
        StringBuilder b = new StringBuilder(head("组件管理台 · 登录"));
        b.append(brand()).append(title("Anvil Ops 组件管理台"));
        if (message != null && !message.isEmpty()) {
            b.append("<table class=\"grid\"><tr><td class=\"row-left\"><small>").append(esc(message))
                    .append("</small></td></tr></table><br>");
        }
        b.append("<table class=\"grid\">").append(bar("登录", 2));
        b.append("<form method=\"POST\" action=\"/manager/html/login\">");
        b.append("<tr><td class=\"row-right\" width=\"40%\"><small>用户名：</small></td>")
                .append("<td class=\"row-left\"><input type=\"text\" name=\"username\" size=\"24\" autocomplete=\"username\"></td></tr>");
        b.append("<tr><td class=\"row-right\"><small>口令：</small></td>")
                .append("<td class=\"row-left\"><input type=\"password\" name=\"password\" size=\"24\" autocomplete=\"current-password\"></td></tr>");
        b.append("<tr><td class=\"row-center\" colspan=\"2\"><input type=\"submit\" value=\"登录\"></td></tr>");
        b.append("</form></table>");
        b.append("<table class=\"grid\"><tr><td class=\"row-left\" style=\"font-size:11px;color:#555\">"
                + "本台用于发布与重载组件包，并核对组件自己的部署描述；平台内部应用只读展示。</td></tr></table>");
        b.append("</body></html>");
        return b.toString();
    }

    public static String appsTable(List<Store.App> apps) {
        StringBuilder b = new StringBuilder("<table class=\"grid\">");
        b.append(bar("Components", 6));
        b.append("<tr><th>路径</th><th>版本</th><th>状态</th><th>映射数</th><th>组件包</th><th>命令</th></tr>");
        for (Store.App a : apps) {
            boolean root = "/".equals(a.path);
            boolean ours = Store.inNamespace(a.path);
            b.append("<tr class=\"").append(a.running ? "running" : "stopped").append("\">");
            b.append("<td class=\"row-left\"><small><a href=\"").append(esc(a.path.equals("/") ? "/" : a.path + "/"))
                    .append("\">").append(esc(a.path)).append("</a></small></td>");
            b.append("<td class=\"row-left\"><small>").append(a.version.isEmpty() ? "未指定" : esc(a.version)).append("</small></td>");
            b.append("<td class=\"row-center\"><small>").append(a.running ? "true" : "false").append("</small></td>");
            b.append("<td class=\"row-center\"><small>").append(root ? "—" : String.valueOf(a.mappings)).append("</small></td>");
            b.append("<td class=\"row-left\"><small>").append(root ? "平台根应用" : esc(a.war)).append("</small></td>");
            b.append("<td class=\"row-left\"><small>");
            if (root || !ours) {
                b.append("受保护应用，本台不可操作");
            } else {
                b.append("<a href=\"/manager/html/app?war=").append(url(a.war)).append("\">部署描述</a> ");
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

    public static String publishSection() {
        StringBuilder b = new StringBuilder("<table class=\"grid\">");
        b.append(bar("Publish", 2));
        b.append("<tr><td class=\"row-left\" colspan=\"2\"><small><strong>WAR file to publish</strong></small></td></tr>");
        b.append("<form method=\"POST\" enctype=\"multipart/form-data\" action=\"/manager/html/upload\">");
        b.append("<tr><td class=\"row-right\" width=\"40%\"><small>Select WAR file to upload</small></td>")
                .append("<td class=\"row-left\"><input type=\"file\" name=\"deployWar\" size=\"40\"></td></tr>");
        b.append("<tr><td class=\"row-center\" colspan=\"2\"><input type=\"submit\" value=\"Publish\"></td></tr>");
        b.append("</form></table>");
        b.append("<table class=\"grid\"><tr><td class=\"row-left\" style=\"font-size:11px\">")
                .append("组件规则：组件发布在 /apps/ 命名空间下，路径由包名推导；包审计只收静态资源与已登记组件，"
                        + "页面文件（.jsp/.jspx）不允许进入沙箱。组件自己的部署描述在发布后可在“部署描述”里核对。")
                .append("</td></tr></table>");
        return b.toString();
    }

    public static String infoSection(String tomcat) {
        String jvm = System.getProperty("java.version", "");
        String vendor = System.getProperty("java.vendor", "");
        String osver = System.getProperty("os.version", "");
        String arch = System.getProperty("os.arch", "");
        String host = "—";
        try {
            host = java.net.InetAddress.getLocalHost().getHostName();
        } catch (Exception ignored) {
        }
        StringBuilder b = new StringBuilder("<table class=\"grid\">");
        b.append(bar("Server Information", 6));
        b.append("<tr><th>Tomcat 版本</th><th>JVM 版本</th><th>JVM 厂商</th><th>系统版本</th><th>架构</th><th>主机名</th></tr>");
        b.append("<tr class=\"running\"><td class=\"row-center\"><small>").append(esc(tomcat)).append("</small></td>")
                .append("<td class=\"row-center\"><small>").append(esc(jvm)).append("</small></td>")
                .append("<td class=\"row-center\"><small>").append(esc(vendor)).append("</small></td>")
                .append("<td class=\"row-center\"><small>").append(esc(osver)).append("</small></td>")
                .append("<td class=\"row-center\"><small>").append(esc(arch)).append("</small></td>")
                .append("<td class=\"row-center\"><small>").append(esc(host)).append("</small></td></tr>");
        b.append("</table>");
        return b.toString();
    }
}
