package conn;

import java.lang.reflect.Field;
import javax.servlet.ServletContext;
import org.apache.catalina.Host;
import org.apache.catalina.core.StandardContext;

/** 取运行中的 StandardContext（连接器管理台要读过滤链、定位同虚拟主机下的其他应用）。 */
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
