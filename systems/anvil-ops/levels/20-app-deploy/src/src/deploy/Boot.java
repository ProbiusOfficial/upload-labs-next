package deploy;

import java.io.IOException;
import java.nio.file.Files;
import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;

/** 启动时准备投放目录与停机目录，并把部署台消息复位。 */
public class Boot implements ServletContextListener {
    @Override
    public void contextInitialized(ServletContextEvent e) {
        try {
            Files.createDirectories(Store.STOPPED);
            Files.createDirectories(Store.DROP);
        } catch (IOException ignored) {
        }
        Store.note("OK", "");
    }

    @Override
    public void contextDestroyed(ServletContextEvent e) {
    }
}
