package xchg;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 伙伴连接、收件箱作业与控制台策略。 */
public final class Store {

    public static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static final class Partner {
        public String id;
        public String name;
        public String protocol;
        public String host;
        public String direction;
        public String enabled;
    }

    public static final class Job {
        public String id;
        public String partner;
        public String fileName;
        public long size;
        public String receivedAt;
        public String status;
        public String log = "";
        public String workDir = "";
        public String bundlePath = "";
        public final List<String> entries = new ArrayList<String>();

        public String statusKind() {
            if ("已处理".equals(status)) {
                return "done";
            }
            if ("处理中".equals(status)) {
                return "doing";
            }
            if ("已接收".equals(status)) {
                return "wait";
            }
            if ("处理失败".equals(status)) {
                return "bad";
            }
            return "recv";
        }

        public String sizeText() {
            if (size < 1024) {
                return size + " B";
            }
            return String.format("%.1f KB", size / 1024.0);
        }
    }

    public static final Map<String, Partner> PARTNERS = new LinkedHashMap<String, Partner>();
    public static final Map<String, Job> JOBS = new LinkedHashMap<String, Job>();
    public static final Map<String, String> USERS = new LinkedHashMap<String, String>();
    public static final Map<String, String> PASSWORDS = new LinkedHashMap<String, String>();

    /** 收件箱策略：外来作业自动执行（产品默认开启）。 */
    public static volatile boolean autorun = true;
    public static volatile String autorunChangedAt = "";

    private static int partnerSeq = 0;
    private static int jobSeq = 0;

    public static synchronized String nextPartnerId() {
        partnerSeq++;
        return "PT-" + String.format("%03d", partnerSeq);
    }

    public static synchronized String nextJobId() {
        jobSeq++;
        return "JOB-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-"
                + String.format("%03d", jobSeq);
    }

    public static synchronized String now() {
        return LocalDateTime.now().format(TS);
    }

    public static synchronized List<Job> jobs() {
        return new ArrayList<Job>(JOBS.values());
    }

    public static synchronized Job job(String id) {
        return id == null ? null : JOBS.get(id);
    }

    public static synchronized void addJob(Job j) {
        JOBS.put(j.id, j);
    }

    static {
        USERS.put("opsadmin", "何静 · 数据交换运维");
        PASSWORDS.put("opsadmin", "Anvil@2026");

        Partner p1 = new Partner();
        p1.id = nextPartnerId();
        p1.name = "华东物流";
        p1.protocol = "SFTP";
        p1.host = "10.20.8.14:5022";
        p1.direction = "双向";
        p1.enabled = "启用";
        PARTNERS.put(p1.id, p1);

        Partner p2 = new Partner();
        p2.id = nextPartnerId();
        p2.name = "西南结算中心";
        p2.protocol = "AS2";
        p2.host = "10.20.9.31:5080";
        p2.direction = "接收";
        p2.enabled = "启用";
        PARTNERS.put(p2.id, p2);

        Partner p3 = new Partner();
        p3.id = nextPartnerId();
        p3.name = "档案托管方";
        p3.protocol = "SFTP";
        p3.host = "10.20.9.77:5022";
        p3.direction = "发送";
        p3.enabled = "停用";
        PARTNERS.put(p3.id, p3);
    }
}
