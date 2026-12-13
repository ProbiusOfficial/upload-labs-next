# Lantern Cloud · 缩略图生成

## 业务场景

Lantern Cloud 的图片处理队列接收原图，读取尺寸与标题，生成缩略图记录。运营在控制台上传图片，随后在详情页确认尺寸、标题与处理状态；原图可以从详情页打开。

队列支持 SVG、PNG、JPEG、GIF、WebP。SVG 的标题会显示在详情页，方便运营核对活动素材的文案。

## 访问方式

- `GET /`：缩略图列表与上传表单
- `POST /api/thumb`：上传原图（字段 `image`），可选 `?safe=1`
- `GET /thumb/<对象 ID>`：处理结果
- `GET /raw/<对象 ID>`：原图
- `GET /healthz`：服务健康检查

## 目标

读取容器内 `/flag` 的内容，提交 `flag{...}` 形式的字符串。
