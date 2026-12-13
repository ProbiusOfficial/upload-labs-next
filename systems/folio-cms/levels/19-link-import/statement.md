# Folio CMS · 链接导入

## 业务场景

Folio CMS 的文章封面支持从合作图库直接导入：作者在文章列表选择「导入封面」，粘贴图库地址，服务端取回图片后附加到文章，不需要先下载再上传。

站点刚接入 Lumen Stock 图库。运营需要为《秋季新品预览》设置一张主视觉封面，并从图库的季节专题中挑选备选。

## 访问方式

- `GET /login.php`：作者登录（演示账号 `author / folio2025`）
- `GET /index.php`：文章列表
- `GET /import.php?article=1001`：导入封面
- `POST /import.php`：提交图库地址（字段 `article`、`url`）
- `GET /uploads/<文件名>`：已导入的封面
- 合作图库预览：`http://127.0.0.1:18119/`
- `GET /healthz.php`：服务健康检查

## 目标

读取容器内 `/flag` 的内容，提交 `flag{...}` 形式的字符串。
