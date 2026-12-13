package deploy;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

/** 会话中的登录账号。 */
public final class Auth {
    public static final String ATTR = "deploy.user";

    private Auth() {
    }

    public static String user(HttpServletRequest req) {
        HttpSession s = req.getSession(false);
        Object u = s == null ? null : s.getAttribute(ATTR);
        return u == null ? null : u.toString();
    }

    public static boolean login(HttpServletRequest req, String username, String password) {
        String[] u = Store.USERS.get(username);
        if (u == null || !u[0].equals(password)) {
            return false;
        }
        req.getSession(true).setAttribute(ATTR, username);
        return true;
    }
}
