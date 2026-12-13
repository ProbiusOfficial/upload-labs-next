# Anvil Ops · 工单附件

## 业务场景

Anvil Ops 协同办公是单位的协同与公文平台。综合办公室与公文管理处在同一套系统里拟稿、会签、签发与归档：工作台显示待办与已办，公文详情页维护正文、附件与流转记录，审批人在这里处理事项。

公文正文支持在浏览器内在线预览。预览由 WPS 助手组件接管：详情页向预览助手取得文件标识，编辑完成后由助手把正文回写服务端缓存，供下一次预览打开。

## 访问方式

- `GET /seeyon/login`：协同账号登录（演示账号 `zhangwei` / `Anvil@2026`）
- `GET /seeyon/workspace`：协同工作台；`?m=gongwen|todo|sent|tools|notice` 为公文管理、待办中心、已发事项、我的工具、通知公告
- `GET /seeyon/collab?id=<文号>`：公文详情（正文、附件、审批、流转记录、在线预览）
- `GET /seeyon/collab?new=1`：新建协同
- `POST /seeyon/collab`：新建（`action=create`）、提交审批（`action=submit`）、审批（`action=approve|reject`）
- `POST /seeyon/collab/attach`：上传公文附件（multipart，字段 `collabId`、`file`）
- `GET /seeyon/attach/download?c=<文号>&att=<附件编号>`：下载附件
- `GET|POST /seeyon/wpsAssistServlet`：WPS 正文预览助手（`flag=get` 取文件标识，`flag=save` 回写预览缓存；参数 `fileId`、`realFileType`）
- `GET /healthz`：服务健康检查

## 目标

读取容器内 `/flag` 的内容，提交 `flag{...}` 形式的字符串。

附件支持 DOC / DOCX / XLS / XLSX / PDF / OFD，单个不超过 5 MB。
