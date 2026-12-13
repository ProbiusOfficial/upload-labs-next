package appx;

import javax.servlet.http.HttpServletRequest;

/** 会话身份：登录后 user 落在会话里。 */
public final class Auth {

    public static final String USER = "appdev";
    public static final String PASS = "Anvil@2026";
    public static final String DISPLAY = "许澄";

    private Auth() {
    }

    public static String user(HttpServletRequest req) {
        Object u = req.getSession(false) == null ? null : req.getSession().getAttribute("user");
        return u == null ? null : u.toString();
    }
}
