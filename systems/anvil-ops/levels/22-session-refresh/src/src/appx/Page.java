package appx;

import com.anvil.shell.Shell;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Tomcat Manager 风格的页面骨架（金色分区条、表头、运行行浅绿）。 */
public final class Page {

    private Page() {
    }

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    public static String esc(String s) {
        return Shell.esc(s);
    }

    public static String now() {
        return TS.format(Instant.now());
    }

    public static String time(long millis) {
        return TS.format(Instant.ofEpochMilli(millis));
    }

    public static String head(String title) {
        return "<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">"
                + "<title>" + esc(title) + "</title>"
                + "<link rel=\"stylesheet\" href=\"/manager/css/manager.css\"></head><body>";
    }

    public static String brand(String sub) {
        return "<table class=\"grid\" style=\"border:none\"><tr>"
                + "<td class=\"row-left\" style=\"border:none\"><span class=\"mark\">Anvil Ops</span>"
                + "<div class=\"sub\">运维中台 · " + esc(sub) + "</div></td>"
                + "<td class=\"row-right\" style=\"border:none\"><span class=\"sub\">沙箱环境 10.24.6.11</span></td>"
                + "</tr></table><hr class=\"rule\">";
    }

    public static String title(String text) {
        return "<table class=\"grid\" style=\"border:none\"><tr><td class=\"page-title\" style=\"border:none\">"
                + esc(text) + "</td></tr></table><br>";
    }

    public static String message() {
        String hint = Store.messageHint.isEmpty() ? "" : "<br><span class=\"sub\">" + esc(Store.messageHint) + "</span>";
        return "<table class=\"grid\"><tr>"
                + "<td class=\"row-left\" width=\"10%\"><small><strong>Message:</strong></small>&nbsp;</td>"
                + "<td class=\"row-left\"><pre class=\"msg\">" + esc(Store.message) + "</pre>" + hint + "</td>"
                + "</tr></table><br>";
    }

    public static String bar(String text, int colspan) {
        return "<tr><td class=\"title\" colspan=\"" + colspan + "\">" + esc(text) + "</td></tr>";
    }

    public static String nav(boolean logged) {
        if (!logged) {
            return "";
        }
        return "<table class=\"grid\"><tr>"
                + "<td class=\"row-left\"><small><a href=\"/manager/html\">会话与刷新</a></small></td>"
                + "<td class=\"row-center\"><small><a href=\"/manager/html/session\">会话详情</a></small></td>"
                + "<td class=\"row-center\"><small><a href=\"/manager/html/policy\">刷新策略</a></small></td>"
                + "<td class=\"row-center\"><small><a href=\"/manager/html/status\">服务状态</a></small></td>"
                + "<td class=\"row-center\"><small><a href=\"/manager/html/help\">刷新说明</a></small></td>"
                + "<td class=\"row-right\"><small><a href=\"/manager/html/logout\">退出</a></small></td>"
                + "</tr></table>";
    }

    public static String foot(String user) {
        return "<hr class=\"rule\"><table class=\"grid\" style=\"border:none\"><tr>"
                + "<td class=\"row-left\" style=\"border:none\"><small>Anvil Ops 会话与刷新控制台 · 当前账号 "
                + esc(user == null ? "未登录" : user) + "</small></td>"
                + "<td class=\"row-right\" style=\"border:none\"><small>" + esc(now()) + "</small></td>"
                + "</tr></table></body></html>";
    }

    public static String login(String hint) {
        return head("登录") + brand("会话与刷新") + title("Anvil Ops 会话与刷新")
                + "<form method=\"post\" action=\"/manager/html/login\">"
                + "<table class=\"grid\"><tr>" + bar("登录", 2) + "</tr>"
                + "<tr><td class=\"row-right\" width=\"50%\"><small>用户名：</small></td>"
                + "<td class=\"row-left\"><input type=\"text\" name=\"username\" size=\"20\"></td></tr>"
                + "<tr><td class=\"row-right\"><small>口令：</small></td>"
                + "<td class=\"row-left\"><input type=\"password\" name=\"password\" size=\"20\"></td></tr>"
                + "<tr><td class=\"row-center\" colspan=\"2\"><input type=\"submit\" value=\"登录\"></td></tr>"
                + "</table></form>" + (hint == null || hint.isEmpty() ? "" : "<table class=\"grid\"><tr><td class=\"row-left\"><small>" + esc(hint) + "</small></td></tr></table>")
                + foot(null);
    }

    public static String shell(String title, String body, String user) {
        return head(title) + brand("会话与刷新") + title(title) + message() + nav(user != null)
                + body + foot(user);
    }
}
