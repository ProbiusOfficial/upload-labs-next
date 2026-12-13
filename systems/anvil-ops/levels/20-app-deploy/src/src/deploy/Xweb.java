package deploy;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** HTTP 小工具。 */
public final class Xweb {

    private Xweb() {
    }

    public static String param(HttpServletRequest req, String name) {
        String v = req.getParameter(name);
        return v == null ? "" : v.trim();
    }

    public static void html(HttpServletResponse resp, String body) throws IOException {
        resp.setContentType("text/html;charset=UTF-8");
        PrintWriter w = resp.getWriter();
        w.write(body);
        w.flush();
    }

    public static void back(HttpServletResponse resp, String message, String hint) throws IOException {
        Store.note(message, hint);
        resp.sendRedirect("/manager/html");
    }

    public static boolean waitFor(Path p, boolean exists, long ms) {
        long end = System.currentTimeMillis() + ms;
        while (System.currentTimeMillis() < end) {
            if (Files.exists(p) == exists) {
                return true;
            }
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return Files.exists(p) == exists;
    }

    /** 部署：把 WAR 放进应用的根目录，由容器完成展开。 */
    public static void place(Path source, String war) throws IOException {
        Files.createDirectories(Store.WEBAPPS);
        Files.copy(source, Store.WEBAPPS.resolve(war), StandardCopyOption.REPLACE_EXISTING);
    }

    public static void remove(Path dir, String war) throws IOException {
        Files.deleteIfExists(dir.resolve(war));
        Files.deleteIfExists(Store.STOPPED.resolve(war));
        deleteTree(Store.expandedDir(war));
    }

    public static void deleteTree(Path p) throws IOException {
        if (!Files.exists(p)) {
            return;
        }
        try (java.util.stream.Stream<Path> s = Files.walk(p)) {
            java.util.List<Path> all = new java.util.ArrayList<>();
            s.forEach(all::add);
            java.util.Collections.reverse(all);
            for (Path x : all) {
                Files.deleteIfExists(x);
            }
        }
    }
}
