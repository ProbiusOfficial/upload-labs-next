package oa;

import com.anvil.shell.Shell;
import java.io.IOException;
import java.util.List;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** 协同工作台、公文管理、待办中心、我的工具。 */
public class WorkspaceServlet extends HttpServlet {

    private static final String[][] NAV = {
        {"/seeyon/workspace", "协同工作"},
        {"/seeyon/workspace?m=gongwen", "公文管理"},
        {"/seeyon/workspace?m=todo", "待办中心"},
        {"/seeyon/workspace?m=sent", "已发事项"},
        {"/seeyon/workspace?m=tools", "我的工具"},
        {"/seeyon/workspace?m=notice", "通知公告"}
    };

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!Web.require(req, resp)) {
            return;
        }
        String user = Web.login(req);
        String m = Web.param(req, "m");
        String active;
        String body;

        if ("gongwen".equals(m)) {
            active = "/seeyon/workspace?m=gongwen";
            body = gongwen();
        } else if ("todo".equals(m)) {
            active = "/seeyon/workspace?m=todo";
            body = todo(user);
        } else if ("sent".equals(m)) {
            active = "/seeyon/workspace?m=sent";
            body = sent(user);
        } else if ("tools".equals(m)) {
            active = "/seeyon/workspace?m=tools";
            body = tools();
        } else if ("notice".equals(m)) {
            active = "/seeyon/workspace?m=notice";
            body = notices();
        } else {
            active = "/seeyon/workspace";
            body = dashboard(user);
        }
        Web.html(resp, Shell.page("Anvil Ops 协同办公", "协同工作平台", "/seeyon/workspace",
                Web.display(user), "/seeyon/logout", NAV, active, strip(), body));
    }

    private String strip() {
        return Shell.quick("d1", "协", "新建协同", "/seeyon/collab?new=1")
                + Shell.quick("d2", "公", "公文管理", "/seeyon/workspace?m=gongwen")
                + Shell.quick("d3", "办", "待办中心", "/seeyon/workspace?m=todo")
                + Shell.quick("d4", "发", "已发事项", "/seeyon/workspace?m=sent")
                + Shell.quick("d5", "具", "我的工具", "/seeyon/workspace?m=tools")
                + Shell.quick("d6", "告", "通知公告", "/seeyon/workspace?m=notice")
                + "<span class=\"note\">工作台数据每 5 分钟同步一次</span>";
    }

    private String dashboard(String user) {
        List<Data.Collab> todo = Data.forApprover(user, "待审批");
        List<Data.Collab> doing = Data.forApprover(user, "办理中");
        List<Data.Collab> sent = Data.byDrafter(user);
        StringBuilder b = new StringBuilder(4096);
        b.append("<div class=\"crumbs\">协同工作 / 工作台</div>\n");
        b.append("<div class=\"kpi\">")
                .append("<div><b>").append(todo.size()).append("</b><small>待我审批</small></div>")
                .append("<div><b>").append(doing.size()).append("</b><small>我经办的</small></div>")
                .append("<div><b>").append(sent.size()).append("</b><small>我发起的</small></div>")
                .append("<div><b>1.6</b><small>平均办理（天）</small></div>")
                .append("</div>\n");
        b.append("<div class=\"grid g2\" style=\"margin-top:14px\">\n");
        b.append(Shell.card("待我审批", "<a class=\"more\" href=\"/seeyon/workspace?m=todo\">全部 &rsaquo;</a>",
                todoTable(todo), true));
        b.append(Shell.card("协同待办", "<a class=\"more\" href=\"/seeyon/workspace?m=todo\">更多</a>",
                noticesMini(), false));
        b.append("</div>\n");
        b.append("<div class=\"grid g2\" style=\"margin-top:14px\">\n");
        b.append(Shell.card("公文流转统计", "<span class=\"more\">本月</span>", chart(), false));
        b.append(Shell.card("已发事项", "", sentTable(Data.byDrafter(user)), true));
        b.append("</div>\n");
        return b.toString();
    }

    private String gongwen() {
        StringBuilder b = new StringBuilder(2048);
        b.append("<div class=\"crumbs\">公文管理 / 公文列表</div>\n");
        String toolbar = "<div class=\"toolbar\"><a class=\"btn primary\" href=\"/seeyon/collab?new=1\">新建公文</a>"
                + "<a class=\"btn\" href=\"/seeyon/workspace?m=gongwen\">刷新</a>"
                + "<span class=\"right\"><span class=\"muted\">共 "
                + Data.list().size() + " 件</span></span></div>";
        b.append(Shell.card("公文台账", "<span class=\"more\">按拟稿时间排序</span>",
                toolbar + gongwenTable(Data.list()), true));
        return b.toString();
    }

    private String todo(String user) {
        List<Data.Collab> all = Data.forApprover(user, null);
        StringBuilder b = new StringBuilder(1024);
        b.append("<div class=\"crumbs\">待办中心 / 我的待办</div>\n");
        b.append(Shell.card("待办与经办事项", "<span class=\"more\">共 " + all.size() + " 件</span>",
                todoTable(all), true));
        return b.toString();
    }

    private String sent(String user) {
        StringBuilder b = new StringBuilder(1024);
        b.append("<div class=\"crumbs\">已发事项 / 我发起的公文</div>\n");
        b.append(Shell.card("我发起的公文", "<span class=\"more\">共 " + Data.byDrafter(user).size() + " 件</span>",
                sentTable(Data.byDrafter(user)), true));
        return b.toString();
    }

    private String tools() {
        StringBuilder b = new StringBuilder(2048);
        b.append("<div class=\"crumbs\">我的工具</div>\n<div class=\"grid g3\">");
        String[][] t = {
            {"公文模板库", "通知、请示、报告等 12 类模板，可在线套用。"},
            {"用印申请", "对外合同与证明用印，需经公文管理处登记。"},
            {"会议室预约", "按周释放，整点起订，最长 4 小时。"},
            {"车辆申请", "跨市用车提前 1 个工作日提交。"},
            {"考勤查询", "本月打卡明细与异常说明。"},
            {"通讯录", "单位内设机构与联系人。"}
        };
        for (String[] row : t) {
            b.append(Shell.card(row[0], "", "<p style=\"margin:0\" class=\"muted\">" + Shell.esc(row[1]) + "</p>", false));
        }
        b.append("</div>");
        return b.toString();
    }

    private String notices() {
        String[][] n = {
            {"2026-12-05", "协同办公系统例行维护通知", "本周日 22:00-24:00 停机维护，期间无法发起协同。"},
            {"2026-12-03", "公文格式检查规则更新", "自 12 月起启用新版格式校验，附件请使用 PDF 或 OFD。"},
            {"2026-11-29", "年度归档工作启动", "各部门请在 12 月 20 日前完成本年度公文归档。"}
        };
        StringBuilder b = new StringBuilder(1024);
        b.append("<div class=\"crumbs\">协同工作 / 通知公告</div>\n");
        StringBuilder rows = new StringBuilder();
        for (String[] row : n) {
            rows.append("<tr><td class=\"num\">").append(row[0]).append("</td><td><b>")
                    .append(Shell.esc(row[1])).append("</b><br><span class=\"muted\">")
                    .append(Shell.esc(row[2])).append("</span></td></tr>");
        }
        b.append(Shell.card("通知公告", "", "<table class=\"data\"><tbody>" + rows + "</tbody></table>", true));
        return b.toString();
    }

    private String noticesMini() {
        return "<ul class=\"attach-list\">"
                + "<li><span class=\"ico\">通</span><span>关于开展季度安全生产检查的通知<br>"
                + "<span class=\"muted\">李云 提交 · 待您会签</span></span></li>"
                + "<li><span class=\"ico\">预</span><span>2027 年度部门预算编制说明<br>"
                + "<span class=\"muted\">王振 提交 · 待您审批</span></span></li>"
                + "<li><span class=\"ico\">巡</span><span>信息中心机房巡检情况说明<br>"
                + "<span class=\"muted\">陈立 提交 · 待您审批</span></span></li>"
                + "<li><span class=\"ico\">用</span><span>公文用印审批单<br>"
                + "<span class=\"muted\">李云 经办 · 待登记</span></span></li>"
                + "</ul>";
    }

    private String chart() {
        StringBuilder b = new StringBuilder();
        b.append("<div class=\"chart\">");
        String[] labels = {"8月", "9月", "10月", "11月", "12月"};
        int[] vals = {42, 58, 71, 63, 88};
        for (int i = 0; i < labels.length; i++) {
            b.append("<div style=\"height:").append(vals[i]).append("%\"><span>")
                    .append(labels[i]).append("</span></div>");
        }
        b.append("</div><div class=\"muted\" style=\"padding:0 14px 14px;font-size:12px\">"
                + "口径：本月收发公文件数，含已归档。</div>");
        return b.toString();
    }

    private String todoTable(List<Data.Collab> list) {
        if (list.isEmpty()) {
            return "<p class=\"muted\" style=\"margin:0;padding:12px\">暂无待办事项。</p>";
        }
        StringBuilder rows = new StringBuilder();
        for (Data.Collab c : list) {
            rows.append("<tr><td><a href=\"/seeyon/collab?id=").append(c.id).append("\">")
                    .append(Shell.esc(c.subject)).append("</a></td>")
                    .append("<td class=\"num\">").append(Shell.esc(c.id)).append("</td>")
                    .append("<td>").append(Shell.esc(Data.shortName(c.drafter))).append("</td>")
                    .append("<td>").append(Shell.esc(c.dept)).append("</td>")
                    .append("<td class=\"num\">").append(Shell.esc(c.createdAt)).append("</td>")
                    .append("<td>").append(Shell.badge(c.status, c.statusKind())).append("</td>")
                    .append("<td><a class=\"btn sm\" href=\"/seeyon/collab?id=").append(c.id).append("\">查看</a></td></tr>");
        }
        return "<table class=\"data\"><thead><tr><th>公文标题</th><th>文号</th><th>拟稿人</th>"
                + "<th>拟稿部门</th><th>拟稿时间</th><th>状态</th><th>操作</th></tr></thead><tbody>"
                + rows + "</tbody></table><div class=\"pager\"><span class=\"on\">1</span>"
                + "<span>2</span><span>3</span><span class=\"muted\">每页 10 条</span></div>";
    }

    private String sentTable(List<Data.Collab> list) {
        if (list.isEmpty()) {
            return "<p class=\"muted\" style=\"margin:0\">暂无发起记录。</p>";
        }
        StringBuilder rows = new StringBuilder();
        for (Data.Collab c : list) {
            rows.append("<tr><td><a href=\"/seeyon/collab?id=").append(c.id).append("\">")
                    .append(Shell.esc(c.subject)).append("</a></td>")
                    .append("<td>").append(Shell.esc(Web.display(c.approver))).append("</td>")
                    .append("<td class=\"num\">").append(Shell.esc(c.updatedAt)).append("</td>")
                    .append("<td>").append(Shell.badge(c.status, c.statusKind())).append("</td></tr>");
        }
        return "<table class=\"data\"><thead><tr><th>标题</th><th>当前处理人</th><th>更新时间</th>"
                + "<th>状态</th></tr></thead><tbody>" + rows + "</tbody></table>";
    }

    private String gongwenTable(List<Data.Collab> list) {
        StringBuilder rows = new StringBuilder();
        for (Data.Collab c : list) {
            rows.append("<tr><td><a href=\"/seeyon/collab?id=").append(c.id).append("\">")
                    .append(Shell.esc(c.subject)).append("</a></td>")
                    .append("<td class=\"num\">").append(Shell.esc(c.id)).append("</td>")
                    .append("<td>").append(Shell.esc(Data.shortName(c.drafter))).append("</td>")
                    .append("<td>").append(Shell.esc(c.dept)).append("</td>")
                    .append("<td>").append(Shell.esc(Web.display(c.approver))).append("</td>")
                    .append("<td class=\"num\">").append(Shell.esc(c.createdAt)).append("</td>")
                    .append("<td>").append(Shell.badge(c.status, c.statusKind())).append("</td></tr>");
        }
        return "<table class=\"data\"><thead><tr><th>公文标题</th><th>文号</th><th>拟稿人</th>"
                + "<th>拟稿部门</th><th>当前处理人</th><th>拟稿时间</th><th>状态</th></tr></thead><tbody>"
                + rows + "</tbody></table>";
    }
}
