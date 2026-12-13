package conn;

import java.util.concurrent.atomic.AtomicLong;
import javax.servlet.ServletRequestEvent;
import javax.servlet.ServletRequestListener;

/** 请求计数：控制台统计各路径的请求量。 */
public class CountingListener implements ServletRequestListener {

    public static final AtomicLong TOTAL = new AtomicLong();

    @Override
    public void requestInitialized(ServletRequestEvent event) {
        TOTAL.incrementAndGet();
    }

    @Override
    public void requestDestroyed(ServletRequestEvent event) {
    }
}
