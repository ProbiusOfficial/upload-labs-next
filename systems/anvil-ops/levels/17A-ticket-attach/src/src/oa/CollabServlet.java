package oa;

import com.anvil.shell.Shell;
import java.io.IOException;
import java.util.List;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** 协同事项：新建、详情、提交审批、审批处理。 */
public class CollabServlet extends HttpServlet {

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
        String id = Web.param(req, "id");
        if (!id.isEmpty()) {
            Data.Collab c = Data.get(id);
            if (c == null) {
                resp.setStatus(404);
                Web.html(resp, page(user, "/seeyon/workspace", "<p class=\"muted\">未找到该协同事项。</p>"));
                return;
            }
            Web.html(resp, page(user, "/seeyon/workspace", detail(c, user)));
            return;
        }
        Web.html(resp, page(user, "/seeyon/workspace", createForm(user)));
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!Web.require(req, resp)) {
            return;
        }
        String user = Web.login(req);
        String action = Web.param(req, "action");
        String id = Web.param(req, "id");
        Data.Collab c = Data.get(id);

        if ("create".equals(action)) {
            String subject = Web.param(req, "subject");
            String dept = Web.param(req, "dept");
            String approver = Web.param(req, "approver");
            String body = Web.param(req, "body");
            if (subject.isEmpty() || approver.isEmpty()) {
                resp.setStatus(400);
                Web.html(resp, page(user, "/seeyon/workspace", createForm(user, "主题与审批人不能为空。")));
                return;
            }
            Data.Collab n = new Data.Collab();
            n.id = Data.nextCollabNo();
            n.subject = subject;
            n.dept = Data.DEPTS.getOrDefault(dept, dept.isEmpty() ? "综合办公室" : dept);
            n.drafter = user;
            n.approver = approver;
            n.status = "草稿";
            n.body = body;
            n.createdAt = Data.now();
            n.updatedAt = n.createdAt;
            n.history.add(n.createdAt + " " + Web.display(user) + " 拟稿");
            Data.add(n);
            resp.sendRedirect("/seeyon/collab?id=" + n.id);
            return;
        }

        if (c == null) {
            resp.setStatus(404);
            Web.html(resp, page(user, "/seeyon/workspace", "<p class=\"muted\">未找到该协同事项。</p>"));
            return;
        }

        if ("submit".equals(action) && user.equals(c.drafter)) {
            c.status = "待审批";
            c.updatedAt = Data.now();
            c.history.add(c.updatedAt + " " + Web.display(user) + " 提交审批");
        } else if ("approve".equals(action) && user.equals(c.approver)) {
            c.status = "已办结";
            c.history.add(Data.now() + " " + Web.display(user) + " 审批同意");
            c.updatedAt = Data.now();
        } else if ("reject".equals(action) && user.equals(c.approver)) {
            c.status = "已退回";
            c.history.add(Data.now() + " " + Web.display(user) + " 退回拟稿人");
            c.updatedAt = Data.now();
        }
        resp.sendRedirect("/seeyon/collab?id=" + c.id);
    }

    private String page(String user, String active, String body) throws IOException {
        return Shell.page("Anvil Ops 协同办公", "协同工作平台", "/seeyon/workspace",
                Web.display(user), "/seeyon/logout", NAV, active, "", body);
    }

    private String createForm(String user) {
        return createForm(user, null);
    }

    private String createForm(String user, String error) {
        StringBuilder b = new StringBuilder(2048);
        b.append("<div class=\"crumbs\">协同工作 / 新建协同</div>\n");
        StringBuilder form = new StringBuilder();
        if (error != null) {
            form.append("<div class=\"err\">").append(Shell.esc(error)).append("</div>");
        }
        form.append("<form method=\"post\" action=\"/seeyon/collab\">")
                .append("<input type=\"hidden\" name=\"action\" value=\"create\">")
                .append("<label class=\"field\"><span>主题 <b>*</b></span>")
                .append("<input type=\"text\" name=\"subject\" style=\"width:100%\" placeholder=\"如：关于开展年度档案检查的通知\"></label>")
                .append("<label class=\"field\"><span>拟稿部门</span><select name=\"dept\">")
                .append("<option value=\"zhb\">综合办公室</option><option value=\"gwb\">公文管理处</option>")
                .append("<option value=\"cwb\">财务处</option><option value=\"xxb\">信息中心</option></select></label>")
                .append("<label class=\"field\"><span>审批人 <b>*</b></span><select name=\"approver\">")
                .append("<option value=\"zhangwei\">张伟 · 综合办公室</option>")
                .append("<option value=\"liyun\">李云 · 公文管理处</option></select></label>")
                .append("<label class=\"field\"><span>正文</span>")
                .append("<textarea name=\"body\" rows=\"6\" style=\"width:100%\" placeholder=\"填写事项说明、依据与办理要求\"></textarea></label>")
                .append("<div class=\"muted\" style=\"margin-bottom:12px\">公文可在保存后于详情页添加附件，附件随公文流转。</div>")
                .append("<button class=\"btn primary\" type=\"submit\">保存草稿</button> ")
                .append("<a class=\"btn\" href=\"/seeyon/workspace\">取消</a></form>");
        b.append(Shell.card("新建协同", "<span class=\"more\">拟稿人 " + Shell.esc(Web.display(user)) + "</span>",
                form.toString(), false));
        return b.toString();
    }

    private String detail(Data.Collab c, String user) {
        StringBuilder b = new StringBuilder(4096);
        b.append("<div class=\"crumbs\"><a href=\"/seeyon/workspace\">协同工作</a> / 公文详情</div>\n");
        b.append("<section class=\"card\">");
        b.append("<div class=\"doc-head\"><h1>").append(Shell.esc(c.subject)).append("</h1>");
        b.append("<div class=\"doc-meta\"><span>文号 ").append(Shell.esc(c.id)).append("</span>")
                .append("<span>拟稿部门 ").append(Shell.esc(c.dept)).append("</span>")
                .append("<span>拟稿人 ").append(Shell.esc(Data.shortName(c.drafter))).append("</span>")
                .append("<span>拟稿时间 ").append(Shell.esc(c.createdAt)).append("</span>")
                .append("<span>当前处理人 ").append(Shell.esc(Data.shortName(c.approver))).append("</span>")
                .append("<span>").append(Shell.badge(c.status, c.statusKind())).append("</span></div></div>\n");
        b.append("<div class=\"flow\"><b>拟稿</b><span class=\"arrow\">&rarr;</span><b>审核</b>")
                .append("<span class=\"arrow\">&rarr;</span><b>签发</b><span class=\"arrow\">&rarr;</span>")
                .append("<b>归档</b><span class=\"muted\" style=\"margin-left:16px\">流程状态：")
                .append(Shell.esc(c.status)).append("</span></div>");
        b.append("<div class=\"body\"><p style=\"margin:0 0 14px\">").append(Shell.esc(c.body)).append("</p></div>");
        b.append("</section>\n");

        b.append("<div class=\"grid g2\" style=\"margin-top:14px\">\n");
        b.append(attachments(c, user));
        b.append(approval(c, user));
        b.append("</div>\n");
        b.append("<div class=\"grid g2\" style=\"margin-top:14px\">\n");
        b.append(wpsPanel(c));
        b.append(history(c));
        b.append("</div>\n");
        return b.toString();
    }

    private String attachments(Data.Collab c, String user) {
        StringBuilder list = new StringBuilder();
        list.append("<ul class=\"attach-list\">");
        if (c.atts.isEmpty()) {
            list.append("<li class=\"muted\">暂无附件</li>");
        }
        for (Data.Att a : c.atts) {
            list.append("<li><span class=\"ico\">").append(Shell.esc(ext(a.name))).append("</span>")
                    .append("<span><a href=\"/seeyon/attach/download?c=").append(c.id).append("&amp;att=")
                    .append(Shell.esc(a.id)).append("\">").append(Shell.esc(a.name)).append("</a><br>")
                    .append("<span class=\"muted\">").append(a.sizeText()).append(" · ")
                    .append(Shell.esc(a.uploadedAt)).append("</span></span></li>");
        }
        list.append("</ul>");
        list.append("<form method=\"post\" action=\"/seeyon/collab/attach\" enctype=\"multipart/form-data\" style=\"margin-top:10px\">")
                .append("<input type=\"hidden\" name=\"collabId\" value=\"").append(c.id).append("\">")
                .append("<div class=\"muted\" style=\"margin-bottom:6px\">附件支持 DOC / DOCX / XLS / XLSX / PDF / OFD，单个不超过 5 MB。</div>")
                .append("<input type=\"file\" name=\"file\"> <button class=\"btn\" type=\"submit\">上传附件</button></form>");
        return Shell.card("公文附件", "<span class=\"more\">共 " + c.atts.size() + " 个</span>", list.toString(), false);
    }

    private String approval(Data.Collab c, String user) {
        StringBuilder b = new StringBuilder();
        if (user.equals(c.approver) && ("待审批".equals(c.status) || "办理中".equals(c.status))) {
            b.append("<form method=\"post\" action=\"/seeyon/collab\" class=\"inline\">")
                    .append("<input type=\"hidden\" name=\"id\" value=\"").append(c.id).append("\">")
                    .append("<button class=\"btn primary\" name=\"action\" value=\"approve\">同意</button> ")
                    .append("<button class=\"btn danger\" name=\"action\" value=\"reject\">退回</button>")
                    .append("</form>");
        } else if (user.equals(c.drafter) && "草稿".equals(c.status)) {
            b.append("<form method=\"post\" action=\"/seeyon/collab\">")
                    .append("<input type=\"hidden\" name=\"id\" value=\"").append(c.id).append("\">")
                    .append("<input type=\"hidden\" name=\"action\" value=\"submit\">")
                    .append("<button class=\"btn primary\" type=\"submit\">提交审批</button></form>");
        } else if ("已办结".equals(c.status) || "已退回".equals(c.status)) {
            b.append("<p class=\"muted\" style=\"margin:0\">本事项已处理完毕，如需变更请重新拟稿。</p>");
        } else {
            b.append("<p class=\"muted\" style=\"margin:0\">当前由 ")
                    .append(Shell.esc(Web.display(c.approver))).append(" 处理。</p>");
        }
        return Shell.card("审批处理", "<span class=\"more\">处理人 " + Shell.esc(Web.display(c.approver)) + "</span>",
                b.toString(), false);
    }

    private String wpsPanel(Data.Collab c) {
        String base = "/seeyon/wpsAssistServlet?fileId=preview-" + c.id;
        StringBuilder b = new StringBuilder();
        b.append("<p class=\"muted\" style=\"margin-top:0\">正文预览由 WPS 助手接管，文档在服务端缓存后渲染；")
                .append("预览过程中产生的缓存文件由助手自行清理。</p>");
        b.append("<div id=\"wps\" data-preview=\"").append(base).append("&amp;flag=get\" data-save=\"")
                .append(base).append("&amp;flag=save&amp;realFileType=office_doc\"></div>");
        b.append("<button class=\"btn\" id=\"wps-open\">在线预览</button>");
        b.append("<pre class=\"code\" id=\"wps-out\" style=\"margin-top:10px;display:none\"></pre>");
        b.append("<script>(function(){var el=document.getElementById('wps');")
                .append("var btn=document.getElementById('wps-open'),out=document.getElementById('wps-out');")
                .append("btn.addEventListener('click',function(){out.style.display='block';out.textContent='正在连接预览服务...';")
                .append("fetch(el.getAttribute('data-preview')).then(function(r){return r.text()})")
                .append(".then(function(t){out.textContent=t})")
                .append(".catch(function(){out.textContent='预览服务暂不可用'})});})();</script>");
        return Shell.card("正文在线预览", "<span class=\"more\">WPS 助手</span>", b.toString(), false);
    }

    private String history(Data.Collab c) {
        StringBuilder rows = new StringBuilder();
        for (String h : c.history) {
            rows.append("<tr><td class=\"num\">").append(Shell.esc(h)).append("</td></tr>");
        }
        return Shell.card("流转记录", "", "<table class=\"data\"><tbody>" + rows + "</tbody></table>", true);
    }

    private static String ext(String name) {
        int i = name.lastIndexOf('.');
        if (i < 0 || i + 1 >= name.length()) {
            return "文";
        }
        String e = name.substring(i + 1).toUpperCase();
        return e.length() > 3 ? e.substring(0, 3) : e;
    }
}
