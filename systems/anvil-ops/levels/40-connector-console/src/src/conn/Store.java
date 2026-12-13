package conn;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** 现场状态：提示、连接器目录、探测记录。 */
public final class Store {

    public static final Path WEBAPPS = Paths.get(System.getProperty("catalina.base", "/usr/local/tomcat"), "webapps");

    public static volatile String message = "连接器管理台就绪。";
    public static volatile String messageHint = "";

    /** 一次探测的记录。 */
    public static final class Probe {
        public final String id;
        public final String file;
        public final int code;
        public final long bytes;
        public final long millis;
        public final long at;
        public final boolean deployed;

        Probe(String id, String file, int code, long bytes, long millis, long at, boolean deployed) {
            this.id = id;
            this.file = file;
            this.code = code;
            this.bytes = bytes;
            this.millis = millis;
            this.at = at;
            this.deployed = deployed;
        }
    }

    public static final List<Probe> probes = new ArrayList<>();
    public static final List<String> cleanupLog = new ArrayList<>();

    private Store() {
    }

    public static void note(String msg, String hint) {
        message = msg;
        messageHint = hint == null ? "" : hint;
    }

    public static Path probesDir() {
        return WEBAPPS.resolve("ROOT").resolve("probes");
    }

    public static Path probeFile(String name) {
        return probesDir().resolve(name);
    }

    public static List<String> connectors() throws IOException {
        Path probes = probesDir();
        if (!Files.isDirectory(probes)) {
            return new ArrayList<>();
        }
        try (Stream<Path> s = Files.list(probes)) {
            return s.map(p -> p.getFileName().toString())
                    .filter(n -> n.endsWith(".jsp"))
                    .map(n -> n.substring(0, n.length() - ".jsp".length()))
                    .sorted().collect(Collectors.toList());
        }
    }

    public static Probe probe(String id) {
        for (int i = probes.size() - 1; i >= 0; i--) {
            if (probes.get(i).id.equals(id)) {
                return probes.get(i);
            }
        }
        return null;
    }
}
