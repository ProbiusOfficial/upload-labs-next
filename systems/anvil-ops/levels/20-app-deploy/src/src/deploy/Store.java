package deploy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** 部署台的运行时状态：账号、消息、应用表（应用表以容器目录为准）。 */
public final class Store {

    public static final String HOME = System.getenv().getOrDefault("CATALINA_HOME", "/usr/local/tomcat");
    public static final Path WEBAPPS = Paths.get(HOME, "webapps");
    public static final Path STOPPED = Paths.get("/opt/anvil/stopped");
    public static final Path DROP = Paths.get("/opt/anvil/upload");

    /** 账号 -> {口令, 姓名, 岗位} */
    public static final Map<String, String[]> USERS = new LinkedHashMap<>();
    static {
        USERS.put("appops", new String[]{"Anvil@2026", "陈屿", "应用运维"});
        USERS.put("opsview", new String[]{"View@2026", "梁沐", "只读观察"});
    }

    public static volatile String message = "OK";
    public static volatile String messageHint = "";
    public static volatile int sessionsExpired = 0;

    private Store() {
    }

    public static String now() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
    }

    public static String display(String user) {
        String[] u = USERS.get(user);
        return u == null ? user : u[1];
    }

    public static String role(String user) {
        String[] u = USERS.get(user);
        return u == null ? "" : u[2];
    }

    public static void note(String msg, String hint) {
        message = msg;
        messageHint = hint == null ? "" : hint;
    }

    /**
     * 由 WAR 文件名推导 context 路径与并行部署版本，规则与容器一致：
     * "sandbox#intake.war" -> /sandbox/intake；"sandbox#intake##2.war" -> /sandbox/intake，版本 2。
     */
    public static String[] pathVersion(String warName) {
        String n = warName.endsWith(".war") ? warName.substring(0, warName.length() - 4) : warName;
        String base = n;
        String version = "";
        int v = n.lastIndexOf("##");
        if (v >= 0) {
            base = n.substring(0, v);
            version = n.substring(v + 2);
        }
        String path = "/" + base.replace("#", "/");
        if ("/ROOT".equals(path)) {
            path = "/";
        }
        return new String[]{path, version};
    }

    public static boolean inSandbox(String path) {
        return path.startsWith("/sandbox/") && path.length() > "/sandbox/".length();
    }

    public static final class App {
        public String war;
        public String path;
        public String version;
        public boolean running;
        public long size;
        public String placedAt = "—";
    }

    public static List<App> apps() {
        List<App> out = new ArrayList<>();
        App root = new App();
        root.war = "";
        root.path = "/";
        root.version = "";
        root.running = true;
        out.add(root);
        collect(out, WEBAPPS, true);
        collect(out, STOPPED, false);
        out.sort((a, b) -> a.path.compareTo(b.path));
        return out;
    }

    private static void collect(List<App> out, Path dir, boolean runningGroup) {
        if (!Files.isDirectory(dir)) {
            return;
        }
        try (Stream<Path> s = Files.list(dir)) {
            s.filter(p -> p.getFileName().toString().endsWith(".war")).sorted().forEach(p -> {
                String war = p.getFileName().toString();
                App a = new App();
                a.war = war;
                String[] pv = pathVersion(war);
                a.path = pv[0];
                a.version = pv[1];
                a.running = runningGroup;
                try {
                    a.size = Files.size(p);
                } catch (IOException e) {
                    a.size = 0;
                }
                out.add(a);
            });
        } catch (IOException ignored) {
            // 目录不可读时按空表处理，页面照常展示
        }
    }

    public static Path expandedDir(String war) {
        return WEBAPPS.resolve(war.substring(0, war.length() - 4));
    }

    public static boolean validWarName(String name) {
        if (name == null || name.isEmpty() || name.contains("/") || name.contains("\\")) {
            return false;
        }
        if (!name.endsWith(".war") || name.length() <= 4) {
            return false;
        }
        return !name.contains("..");
    }
}
