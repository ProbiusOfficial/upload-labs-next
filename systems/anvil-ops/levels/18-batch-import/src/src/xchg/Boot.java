package xchg;

import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;

/** 启动收件箱扫描。 */
public class Boot implements ServletContextListener {

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        Exchange.start();
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        Exchange.stop();
    }
}
