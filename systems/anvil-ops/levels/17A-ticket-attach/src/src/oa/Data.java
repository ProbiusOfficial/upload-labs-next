package oa;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 协同事项与公文的业务数据（单实例内存存储，重启即清空）。 */
public final class Data {

    public static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public static final class Att {
        public final String id;
        public final String name;
        public final String stored;
        public final long size;
        public final String uploadedAt;

        public Att(String id, String name, String stored, long size, String uploadedAt) {
            this.id = id;
            this.name = name;
            this.stored = stored;
            this.size = size;
            this.uploadedAt = uploadedAt;
        }

        public String sizeText() {
            if (size < 1024) {
                return size + " B";
            }
            return String.format("%.1f KB", size / 1024.0);
        }
    }

    public static final class Collab {
        public String id;
        public String subject;
        public String dept;
        public String drafter;
        public String approver;
        public String status;
        public String body;
        public String createdAt;
        public String updatedAt;
        public final List<Att> atts = new ArrayList<Att>();
        public final List<String> history = new ArrayList<String>();

        public String statusKind() {
            if ("已办结".equals(status)) {
                return "done";
            }
            if ("待审批".equals(status) || "待阅".equals(status)) {
                return "wait";
            }
            if ("办理中".equals(status)) {
                return "doing";
            }
            return "recv";
        }
    }

    public static final Map<String, Collab> COLLABS = new LinkedHashMap<String, Collab>();
    public static final Map<String, String> USERS = new LinkedHashMap<String, String>();
    public static final Map<String, String> PASSWORDS = new LinkedHashMap<String, String>();
    public static final Map<String, String> DEPTS = new LinkedHashMap<String, String>();
    public static final Map<String, String> SHORT = new LinkedHashMap<String, String>();

    private static int collabSeq = 120;
    private static int attSeq = 5000;

    private Data() {
    }

    public static synchronized String nextCollabNo() {
        collabSeq++;
        return "GZ-2026-0" + collabSeq;
    }

    public static synchronized String nextAttNo() {
        attSeq++;
        return "att-" + attSeq;
    }

    public static synchronized String now() {
        return LocalDateTime.now().format(TS);
    }

    public static synchronized Collab get(String id) {
        return id == null ? null : COLLABS.get(id);
    }

    public static synchronized List<Collab> list() {
        return new ArrayList<Collab>(COLLABS.values());
    }

    public static synchronized List<Collab> forApprover(String user, String status) {
        List<Collab> out = new ArrayList<Collab>();
        for (Collab c : COLLABS.values()) {
            if (user.equals(c.approver) && (status == null || status.equals(c.status))) {
                out.add(c);
            }
        }
        return out;
    }

    public static synchronized List<Collab> byDrafter(String user) {
        List<Collab> out = new ArrayList<Collab>();
        for (Collab c : COLLABS.values()) {
            if (user.equals(c.drafter)) {
                out.add(c);
            }
        }
        return out;
    }

    public static synchronized String shortName(String login) {
        String s = SHORT.get(login);
        return s == null ? login : s;
    }

    public static synchronized void add(Collab c) {
        COLLABS.put(c.id, c);
    }

    private static Collab seed(String id, String subject, String dept, String drafter, String approver,
                               String status, String body, String when) {
        Collab c = new Collab();
        c.id = id;
        c.subject = subject;
        c.dept = dept;
        c.drafter = drafter;
        c.approver = approver;
        c.status = status;
        c.body = body;
        c.createdAt = when;
        c.updatedAt = when;
        String who = USERS.get(drafter);
        c.history.add(when + " " + (who == null ? drafter : who) + " 拟稿");
        COLLABS.put(id, c);
        return c;
    }

    static {
        DEPTS.put("zhb", "综合办公室");
        DEPTS.put("gwb", "公文管理处");
        DEPTS.put("cwb", "财务处");
        DEPTS.put("xxb", "信息中心");

        USERS.put("zhangwei", "张伟 · 综合办公室");
        SHORT.put("zhangwei", "张伟");
        PASSWORDS.put("zhangwei", "Anvil@2026");
        USERS.put("liyun", "李云 · 公文管理处");
        SHORT.put("liyun", "李云");
        PASSWORDS.put("liyun", "Anvil@2026");
        USERS.put("wangzhen", "王振 · 财务处");
        SHORT.put("wangzhen", "王振");
        PASSWORDS.put("wangzhen", "Anvil@2026");
        USERS.put("chenli", "陈立 · 信息中心");
        SHORT.put("chenli", "陈立");
        PASSWORDS.put("chenli", "Anvil@2026");

        seed("GZ-2026-0107", "关于开展季度安全生产检查的通知", "综合办公室", "liyun", "zhangwei",
                "待审批", "请审阅并会签后下发各部门。附件为检查方案与分工表。", "2026-12-02 09:20");
        seed("GZ-2026-0111", "2027 年度部门预算编制说明", "财务处", "wangzhen", "zhangwei",
                "待审批", "预算口径较上年有调整，请重点核对信息化项目部分。", "2026-12-03 14:05");
        seed("GZ-2026-0113", "信息中心机房巡检情况说明", "信息中心", "chenli", "zhangwei",
                "待审批", "十月与十一月巡检记录已汇总，遗留问题两项。", "2026-12-04 10:41");
        seed("GZ-2026-0114", "公文用印审批单", "公文管理处", "liyun", "zhangwei",
                "办理中", "用印事由：对外合同盖章。请审批后交综合办公室登记。", "2026-12-05 16:12");
        seed("GZ-2026-0116", "关于调整会议室使用规则的通知", "综合办公室", "zhangwei", "liyun",
                "待审批", "会议室预约改为按周释放，附件为修订后的规则。", "2026-12-05 17:30");
        seed("GZ-2026-0104", "国庆值班安排确认函", "综合办公室", "zhangwei", "liyun",
                "已办结", "值班表已确认，归档。", "2026-11-28 08:50");
    }
}
