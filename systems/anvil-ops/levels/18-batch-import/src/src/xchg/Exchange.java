package xchg;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Comparator;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** 收件箱作业处理：解包同步包，按作业清单执行随包作业指令。 */
public final class Exchange {

    public static final String INBOUND = System.getProperty("anvil.inbound.dir", "/var/anvil/inbound");
    public static final String WORK = System.getProperty("anvil.work.dir", "/var/anvil/work");

    private static ScheduledExecutorService runner;

    private Exchange() {
    }

    public static synchronized void start() {
        if (runner != null) {
            return;
        }
        runner = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "autorun-scan");
            t.setDaemon(true);
            return t;
        });
        runner.scheduleWithFixedDelay(Exchange::scan, 1, 2, TimeUnit.SECONDS);
    }

    public static synchronized void stop() {
        if (runner != null) {
            runner.shutdownNow();
            runner = null;
        }
    }

    static void scan() {
        for (Store.Job j : Store.jobs()) {
            if (!"已接收".equals(j.status)) {
                continue;
            }
            synchronized (j) {
                if (!"已接收".equals(j.status)) {
                    continue;
                }
                if (!Store.autorun) {
                    j.log = append(j.log, "[" + Store.now() + "] 自动作业已关闭，作业等待人工处理");
                    j.status = "待人工处理";
                    continue;
                }
                j.status = "处理中";
            }
            try {
                process(j);
            } catch (Exception e) {
                j.status = "处理失败";
                j.log = append(j.log, "[" + Store.now() + "] 处理异常：" + e.getMessage());
            }
        }
    }

    static void process(Store.Job job) throws IOException, InterruptedException {
        Path dir = Paths.get(WORK, job.id);
        deleteTree(dir);
        Files.createDirectories(dir);
        job.workDir = dir.toString();
        job.log = append(job.log, "[" + Store.now() + "] 收到同步包 " + job.fileName
                + "（" + job.sizeText() + "，伙伴 " + job.partner + "）");

        Path bundle = Paths.get(job.bundlePath);
        unzip(bundle, dir, job);
        job.log = append(job.log, "[" + Store.now() + "] 解包完成，条目：" + String.join("、", job.entries));

        Path manifest = dir.resolve("MANIFEST.TXT");
        if (!Files.isRegularFile(manifest)) {
            job.status = "待人工处理";
            job.log = append(job.log, "[" + Store.now() + "] 包内没有作业清单，转入人工处理队列");
            return;
        }
        String text = new String(Files.readAllBytes(manifest), StandardCharsets.UTF_8);
        String action = value(text, "action");
        String script = value(text, "script");
        job.log = append(job.log, "[" + Store.now() + "] 作业清单：action=" + action
                + (script.isEmpty() ? "" : "，script=" + script));

        if (script.isEmpty()) {
            job.status = "待人工处理";
            job.log = append(job.log, "[" + Store.now() + "] 清单未指定作业脚本，作业转入人工处理队列");
            return;
        }
        Path scriptPath = dir.resolve(script).normalize();
        if (!scriptPath.startsWith(dir) || !Files.isRegularFile(scriptPath)) {
            job.status = "处理失败";
            job.log = append(job.log, "[" + Store.now() + "] 作业脚本缺失或路径不合法");
            return;
        }
        job.log = append(job.log, "[" + Store.now() + "] 开始执行作业脚本 " + script);
        String out = run(scriptPath, dir);
        job.log = append(job.log, out);
        job.status = "已处理";
        job.log = append(job.log, "[" + Store.now() + "] 作业处理完成");
    }

    private static String run(Path script, Path dir) throws IOException, InterruptedException {
        ProcessBuilder pb = new ProcessBuilder("sh", script.getFileName().toString());
        pb.directory(dir.toFile());
        pb.redirectErrorStream(true);
        Process proc = pb.start();
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        InputStream in = proc.getInputStream();
        byte[] chunk = new byte[4096];
        long deadline = System.currentTimeMillis() + 10000;
        int n;
        while ((n = in.read(chunk)) > 0) {
            buf.write(chunk, 0, n);
            if (System.currentTimeMillis() > deadline) {
                proc.destroyForcibly();
                break;
            }
        }
        proc.waitFor();
        return new String(buf.toByteArray(), StandardCharsets.UTF_8).trim();
    }

    static void unzip(Path bundle, Path dir, Store.Job job) throws IOException {
        if (!Files.isRegularFile(bundle)) {
            throw new IOException("同步包已丢失");
        }
        ZipInputStream zin = new ZipInputStream(new FileInputStream(bundle.toFile()), StandardCharsets.UTF_8);
        try {
            ZipEntry e;
            while ((e = zin.getNextEntry()) != null) {
                String name = e.getName();
                Path target = dir.resolve(name).normalize();
                if (!target.startsWith(dir)) {
                    throw new IOException("包内条目路径不合法：" + name);
                }
                if (e.isDirectory()) {
                    Files.createDirectories(target);
                    continue;
                }
                if (target.getParent() != null) {
                    Files.createDirectories(target.getParent());
                }
                FileOutputStream out = new FileOutputStream(target.toFile());
                try {
                    byte[] chunk = new byte[8192];
                    int n;
                    while ((n = zin.read(chunk)) > 0) {
                        out.write(chunk, 0, n);
                    }
                } finally {
                    out.close();
                }
                if (job.entries.size() < 12) {
                    job.entries.add(name);
                }
            }
        } finally {
            zin.close();
        }
    }

    static String value(String text, String key) {
        for (String line : text.split("\\R")) {
            int i = line.indexOf('=');
            if (i > 0 && line.substring(0, i).trim().equalsIgnoreCase(key)) {
                return line.substring(i + 1).trim();
            }
        }
        return "";
    }

    static String append(String log, String line) {
        if (line == null || line.isEmpty()) {
            return log;
        }
        String next = log + line + "\n";
        return next.length() > 12000 ? next.substring(next.length() - 12000) : next;
    }

    static void deleteTree(Path dir) throws IOException {
        if (!Files.exists(dir)) {
            return;
        }
        try (var walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).map(Path::toFile).forEach(File::delete);
        }
    }
}
