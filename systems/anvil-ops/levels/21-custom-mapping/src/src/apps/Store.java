package apps;

import java.io.IOException;
import java.io.InputStream;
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
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** 组件管理台的运行时状态：账号、消息、组件表（以容器目录为准）、包审计、部署描述解析。 */
public final class Store {

    public static final String HOME = System.getenv().getOrDefault("CATALINA_HOME", "/usr/local/tomcat");
    public static final Path WEBAPPS = Paths.get(HOME, "webapps");
    public static final Path QUARANTINE = Paths.get("/opt/anvil/quarantine");

    /** 账号 -> {口令, 姓名, 岗位} */
    public static final Map<String, String[]> USERS = new LinkedHashMap<>();
    static {
        USERS.put("appdev", new String[]{"Anvil@2026", "许澄", "组件开发"});
        USERS.put("opsview", new String[]{"View@2026", "梁沐", "只读观察"});
    }

    public static volatile String message = "OK";
    public static volatile String messageHint = "";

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

    /** 与容器一致的命名推导：`#` 分段，`##` 版本。 */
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

    public static boolean inNamespace(String path) {
        return path.startsWith("/apps/") && path.length() > "/apps/".length();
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

    /**
     * 组件包审计：沙箱只收静态资源与已登记组件，包内不得出现页面文件。
     * 返回 null 表示通过，否则返回拒绝原因。
     */
    public static String audit(Path war) throws IOException {
        try (InputStream in = Files.newInputStream(war); ZipInputStream zip = new ZipInputStream(in)) {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                String n = e.getName();
                if (n.startsWith("/") || n.contains("..")) {
                    return "组件包条目路径不合法：" + n;
                }
                String low = n.toLowerCase();
                if (low.endsWith(".jsp") || low.endsWith(".jspx") || low.endsWith(".jspf")) {
                    return "组件包不得包含页面文件（.jsp/.jspx）：" + n;
                }
            }
        }
        return null;
    }

    public static final class App {
        public String war;
        public String path;
        public String version;
        public boolean running;
        public int mappings;
        public long size;
    }

    public static List<App> apps() {
        List<App> out = new ArrayList<>();
        App root = new App();
        root.war = "";
        root.path = "/";
        root.version = "";
        root.running = true;
        out.add(root);
        if (Files.isDirectory(WEBAPPS)) {
            try (Stream<Path> s = Files.list(WEBAPPS)) {
                s.filter(p -> p.getFileName().toString().endsWith(".war")).sorted().forEach(p -> {
                    String war = p.getFileName().toString();
                    App a = new App();
                    a.war = war;
                    String[] pv = pathVersion(war);
                    a.path = pv[0];
                    a.version = pv[1];
                    a.running = true;
                    a.mappings = mappings(expandedDir(war)).size();
                    try {
                        a.size = Files.size(p);
                    } catch (IOException ignored) {
                    }
                    out.add(a);
                });
            } catch (IOException ignored) {
            }
        }
        out.sort((x, y) -> x.path.compareTo(y.path));
        return out;
    }

    public static Path expandedDir(String war) {
        return WEBAPPS.resolve(war.substring(0, war.length() - 4));
    }

    /** 解析组件的 WEB-INF/web.xml，返回 {url-pattern, servlet-name, servlet-class} 列表。 */
    public static List<String[]> mappings(Path appDir) {
        List<String[]> rows = new ArrayList<>();
        Path xml = appDir.resolve("WEB-INF").resolve("web.xml");
        if (!Files.isRegularFile(xml)) {
            return rows;
        }
        try {
            javax.xml.parsers.DocumentBuilderFactory f = javax.xml.parsers.DocumentBuilderFactory.newInstance();
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            org.w3c.dom.Document doc = f.newDocumentBuilder().parse(xml.toFile());
            Map<String, String> classes = new LinkedHashMap<>();
            org.w3c.dom.NodeList servlets = doc.getElementsByTagName("servlet");
            for (int i = 0; i < servlets.getLength(); i++) {
                org.w3c.dom.Element s = (org.w3c.dom.Element) servlets.item(i);
                String name = text(s, "servlet-name");
                String clazz = text(s, "servlet-class");
                if (!name.isEmpty()) {
                    classes.put(name, clazz);
                }
            }
            org.w3c.dom.NodeList maps = doc.getElementsByTagName("servlet-mapping");
            for (int i = 0; i < maps.getLength(); i++) {
                org.w3c.dom.Element m = (org.w3c.dom.Element) maps.item(i);
                String name = text(m, "servlet-name");
                String pattern = text(m, "url-pattern");
                if (!pattern.isEmpty()) {
                    rows.add(new String[]{pattern, name, classes.getOrDefault(name, "—")});
                }
            }
        } catch (Exception e) {
            rows.add(new String[]{"部署描述无法解析", e.getClass().getSimpleName(), "—"});
        }
        return rows;
    }

    private static String text(org.w3c.dom.Element parent, String tag) {
        org.w3c.dom.NodeList nl = parent.getElementsByTagName(tag);
        return nl.getLength() == 0 ? "" : nl.item(0).getTextContent().trim();
    }
}
