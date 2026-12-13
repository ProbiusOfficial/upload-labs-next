# Lantern Cloud · 头像上传

## 业务场景

Lantern Cloud 的成员资料页支持头像上传。运营在个人资料里上传头像，审核员确认后头像才会在控制台生效；头像文件由文件服务按原文件名提供访问。

上传表单提示支持 JPG / PNG / GIF / WebP，单文件不超过 2 MB。上传后资料页会显示头像、声明类型与审核状态，审核结果保留在页面右侧。

## 访问方式

- `GET /`：成员列表
- `GET /profile/<用户 ID>`：成员资料与头像上传
- `POST /api/avatar`：上传头像（字段 `uid`、`avatar`）
- `GET /avatars/<文件名>`：头像文件
- `POST /admin/review/<用户 ID>`：提交审核
- `GET /healthz`：服务健康检查

## 目标

读取容器内 `/flag` 的内容，提交 `flag{...}` 形式的字符串。
