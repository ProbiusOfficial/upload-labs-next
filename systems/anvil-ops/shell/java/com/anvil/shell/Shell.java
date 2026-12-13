package com.anvil.shell;

/** Anvil Ops 共享页面外壳：深色模块条 + 快捷动作条 + 浅灰工作区。 */
public final class Shell {

    public static final String VERSION = "8.2.1";

    private Shell() {
    }

    public static String esc(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder b = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&': b.append("&amp;"); break;
                case '<': b.append("&lt;"); break;
                case '>': b.append("&gt;"); break;
                case '"': b.append("&quot;"); break;
                case '\'': b.append("&#39;"); break;
                default: b.append(c);
            }
        }
        return b.toString();
    }

    private static String head(String title) {
        return "<!doctype html>\n<html lang=\"zh-CN\">\n<head>\n<meta charset=\"utf-8\">\n"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n"
                + "<title>" + esc(title) + "</title>\n"
                + "<link rel=\"stylesheet\" href=\"/assets/anvil.css\">\n"
                + "</head>\n<body>\n";
    }

    /**
     * 完整业务页。
     *
     * @param brand      产品名，如「Anvil Ops 协同办公」
     * @param brandSub   产品副标，如「协同工作平台」
     * @param home       品牌点击后跳转
     * @param userLabel  右上角用户显示名，空串表示未登录（不显示退出）
     * @param logoutHref 退出登录地址
     * @param nav        导航项 {href, 名称}
     * @param active     当前导航 href
     * @param strip      快捷动作条 HTML，可为空
     * @param body       工作区 HTML
     */
    public static String page(String brand, String brandSub, String home, String userLabel,
                              String logoutHref, String[][] nav, String active,
                              String strip, String body) {
        StringBuilder b = new StringBuilder(4096);
        b.append(head(brand + " · " + brandSub));
        b.append("<header class=\"anvil-top\">\n");
        b.append("<a class=\"anvil-brand\" href=\"").append(esc(home)).append("\">")
                .append("<span class=\"mark\">A</span>").append(esc(brand))
                .append("<small>").append(esc(brandSub)).append("</small></a>\n");
        b.append("<nav class=\"anvil-nav\">\n");
        if (nav != null) {
            for (String[] item : nav) {
                boolean on = active != null && active.equals(item[0]);
                b.append("<a href=\"").append(esc(item[0])).append("\"")
                        .append(on ? " class=\"on\"" : "").append(">")
                        .append(esc(item[1])).append("</a>\n");
            }
        }
        b.append("</nav>\n<div class=\"anvil-user\">");
        if (userLabel != null && !userLabel.isEmpty()) {
            b.append("<span>").append(esc(userLabel)).append("</span>");
            if (logoutHref != null && !logoutHref.isEmpty()) {
                b.append("<a href=\"").append(esc(logoutHref)).append("\">退出</a>");
            }
        } else {
            b.append("<span>未登录</span>");
        }
        b.append("</div>\n</header>\n");
        if (strip != null && !strip.isEmpty()) {
            b.append("<div class=\"anvil-strip\">").append(strip).append("</div>\n");
        }
        b.append("<main class=\"workspace\">\n").append(body).append("\n</main>\n");
        b.append("<div class=\"footer\">").append(esc(brand)).append(" ").append(esc(VERSION))
                .append(" · 内部系统 · 仅授权人员使用</div>\n");
        b.append("<script src=\"/assets/anvil.js\"></script>\n</body>\n</html>\n");
        return b.toString();
    }

    public static String loginPage(String brand, String brandSub, String formHtml, String error,
                                   String hint) {
        StringBuilder b = new StringBuilder(2048);
        b.append(head(brand + " · 登录"));
        b.append("<div class=\"login-wrap\"><div class=\"login\">\n");
        b.append("<div class=\"brandside\"><span class=\"mark\">A</span>")
                .append("<h1>").append(esc(brand)).append("</h1>")
                .append("<p>").append(esc(brandSub)).append("<br>协同工作 · 公文流转 · 待办审批</p>")
                .append("<ul><li>统一待办与已办，事项集中处理</li>")
                .append("<li>公文拟稿、会签、签发与归档</li>")
                .append("<li>附件随公文流转，版本可追溯</li></ul></div>\n");
        b.append("<div class=\"formside\"><h2>账号登录</h2>")
                .append("<p class=\"sub\">请使用单位分配的协同账号登录</p>");
        if (error != null && !error.isEmpty()) {
            b.append("<div class=\"err\">").append(esc(error)).append("</div>");
        }
        if (hint != null && !hint.isEmpty()) {
            b.append("<div class=\"notice\">").append(esc(hint)).append("</div>");
        }
        b.append(formHtml).append("</div>\n</div></div>\n");
        b.append("<script src=\"/assets/anvil.js\"></script>\n</body>\n</html>\n");
        return b.toString();
    }

    public static String badge(String text, String kind) {
        return "<span class=\"tag " + esc(kind) + "\">" + esc(text) + "</span>";
    }

    public static String quick(String cls, String glyph, String label, String href) {
        return "<a class=\"anvil-quick\" href=\"" + esc(href) + "\"><span class=\"dot " + esc(cls) + "\">"
                + esc(glyph) + "</span>" + esc(label) + "</a>";
    }

    public static String card(String title, String extra, String body, boolean tight) {
        StringBuilder b = new StringBuilder(512);
        b.append("<section class=\"card\"><h2>").append(esc(title));
        if (extra != null && !extra.isEmpty()) {
            b.append(extra);
        }
        b.append("</h2><div class=\"body").append(tight ? " tight" : "").append("\">")
                .append(body).append("</div></section>\n");
        return b.toString();
    }
}
