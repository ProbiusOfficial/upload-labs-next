package appx;

import java.lang.reflect.Field;
import javax.servlet.ServletContext;
import org.apache.catalina.Host;
import org.apache.catalina.core.StandardContext;
import org.apache.catalina.session.StandardManager;

/** 从 ServletContext 取到运行中的 StandardContext（Manager 控制台需要读会话、改刷新策略）。 */
public final class Ctx {

    private Ctx() {
    }

    public static StandardContext self(ServletContext sc) {
        try {
            Object appCtx = field(sc, "context");
            return (StandardContext) field(appCtx, "context");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("无法取得容器上下文", e);
        }
    }

    public static StandardManager manager(StandardContext ctx) {
        return (StandardManager) ctx.getManager();
    }

    public static Host host(StandardContext ctx) {
        return (Host) ctx.getParent();
    }

    private static Object field(Object target, String name) throws ReflectiveOperationException {
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(target);
            } catch (NoSuchFieldException ignored) {
                // 继续向父类查找
            }
        }
        throw new NoSuchFieldException(name);
    }
}
