# 36 PDF 预览

Quire Docs 的 PDF 预览功能：上传 PDF 文档，系统排队调用渲染引擎把每一页转成预览图，完成后在作业详情里逐页查看缩略页；首页可以跟踪每个作业的等待/完成/失败状态与耗时。

- 入口：/upload
- 判定方式（研究关）：本关不要求真实 CVE 利用。向 `POST /api/sandbox-check` 提交一份尝试访问本地文件的 PostScript 样张（字段 `sample`，`.ps`，≤64 KB）；渲染引擎以 `invalidfileaccess` 拒绝时，接口返回 `flag{...}`，正常渲染则返回 403。将返回的标记提交到平台即可。CVE 触发样本仍标注「待复现」。
