package apps;

import java.io.IOException;
import java.nio.file.Files;
import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;

/** 启动时准备隔离目录，并把管理台消息复位。 */
public class Boot implements ServletContextListener {
    @Override
    public void contextInitialized(ServletContextEvent e) {
        try {
            Files.createDirectories(Store.QUARANTINE);
        } catch (IOException ignored) {
        }
        Store.note("OK", "");
    }

    @Override
    public void contextDestroyed(ServletContextEvent e) {
    }
}
