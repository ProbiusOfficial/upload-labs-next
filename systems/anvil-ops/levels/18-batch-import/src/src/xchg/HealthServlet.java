package xchg;

import java.io.IOException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** 健康检查。 */
public class HealthServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Xweb.json(resp, 200, "{\"status\":\"ok\",\"app\":\"anvil-exchange\",\"autorun\":"
                + Store.autorun + "}");
    }
}
