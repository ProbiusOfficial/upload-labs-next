package appx;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.apache.catalina.Session;
import org.apache.catalina.core.StandardContext;
import org.apache.catalina.session.StandardManager;

/** 现场状态：提示信息、快照目录、会话清单。 */
public final class Store {

    public static final Path SNAP_DIR = Paths.get("/var/anvil/snapshots");
    public static final Path WEBAPPS = Paths.get(System.getProperty("catalina.base", "/usr/local/tomcat"), "webapps");

    public static volatile String message = "会话与刷新控制台就绪。";
    public static volatile String messageHint = "";

    private Store() {
    }

    public static void note(String msg, String hint) {
        message = msg;
        messageHint = hint == null ? "" : hint;
    }

    public static String pathname(StandardContext ctx) {
        String p = Ctx.manager(ctx).getPathname();
        return p == null ? "" : p;
    }

    public static Session[] sessions(StandardContext ctx) {
        try {
            return Ctx.manager(ctx).findSessions();
        } catch (Exception e) {
            return new Session[0];
        }
    }

    public static String snapshotState(StandardContext ctx) throws IOException {
        String p = pathname(ctx);
        if (p.isEmpty()) {
            return "未启用（重启或刷新后会话不保留）";
        }
        Path f = Paths.get(p);
        if (!f.isAbsolute()) {
            f = Paths.get(ctx.getWorkPath()).resolve(p);
        }
        if (Files.exists(f)) {
            return "已写入 " + f + "（" + Files.size(f) + " 字节）";
        }
        return "未写入（" + f + "）";
    }

    public static String kb(long bytes) {
        return bytes < 1024 ? bytes + " B" : (bytes / 1024) + " KB";
    }
}
