package conn;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.stream.Stream;
import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;

/** 启动时清掉上一轮留下的探针页面（容器重启后驻留的过滤器也随之消失）。 */
public class Boot implements ServletContextListener {

    @Override
    public void contextInitialized(ServletContextEvent event) {
        Path base = Paths.get(System.getProperty("catalina.base", "/usr/local/tomcat"), "webapps", "ROOT", "probes");
        try (Stream<Path> s = Files.list(base)) {
            s.forEach(p -> {
                try {
                    deleteTree(p);
                } catch (IOException ignored) {
                    // 清理失败不影响启动
                }
            });
        } catch (IOException ignored) {
            // 探针目录不存在时跳过
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
    }

    static void deleteTree(Path root) throws IOException {
        if (!Files.exists(root)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(root)) {
            walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                    // 忽略单个文件删除失败
                }
            });
        }
    }
}
