# Folio CMS · 插件配置

## 业务场景

Folio CMS 的插件通过「插件 → 配置」维护自己的资源文件。站点管理员会上传 JSON、INI 或 YAML 配置来调整插件行为，上传后的文件出现在插件资源列表中，可以直接打开查看。

站点最近安装了 SEO Toolkit，运营需要把一份新的站点地图配置交给它。插件页同时会展示该插件的全部资源文件，方便排查配置是否生效。

## 访问方式

- `GET /`、`GET /index.php`：插件列表
- `GET /plugin.php?id=seo-toolkit`：插件详情与配置上传
- `POST /upload.php`：提交配置（字段 `plugin`、`config`）
- `GET /healthz.php`：服务健康检查

## 目标

读取容器内 `/flag` 的内容，提交 `flag{...}` 形式的字符串。
