<%@ page contentType="text/html;charset=UTF-8" %><%@ page import="java.text.SimpleDateFormat,java.util.Date" %>
<!doctype html>
<html lang="zh-CN"><head><meta charset="utf-8"><title>入库回执 · 沙箱示例应用</title>
<style>
body{margin:0;background:#eef1f6;font:13px/1.6 Tahoma,Arial,sans-serif;color:#222}
.top{background:#3c4456;color:#fff;padding:10px 18px;font-size:15px}
.top span{float:right;font-size:12px;opacity:.8}
.wrap{max-width:760px;margin:22px auto;background:#fff;border:1px solid #d5dce6}
h1{font-size:16px;margin:0;padding:14px 18px;border-bottom:1px solid #e2e7ee;background:#f7f9fc}
table{width:100%;border-collapse:collapse}
th,td{border-bottom:1px solid #eef1f6;padding:8px 18px;text-align:left;font-size:12px}
th{background:#e9eef6;color:#39424f}
td.n{text-align:right;font-variant-numeric:tabular-nums}
.foot{padding:10px 18px;color:#6b7686;font-size:11px}
</style></head><body>
<div class="top">Anvil Ops 沙箱示例应用 · 入库回执<span>sandbox/intake</span></div>
<div class="wrap">
  <h1>今日入库回执</h1>
  <table>
    <tr><th>单号</th><th>物料</th><th>数量</th><th>状态</th></tr>
    <tr><td>RK-20261207-014</td><td>打印纸 A4</td><td class="n">40</td><td>已入库</td></tr>
    <tr><td>RK-20261207-015</td><td>硒鼓（黑）</td><td class="n">6</td><td>已入库</td></tr>
    <tr><td>RK-20261207-016</td><td>档案盒</td><td class="n">120</td><td>待复核</td></tr>
  </table>
  <div class="foot">本页为沙箱中的示例应用，发布后由容器直接提供访问；生成时间
  <%= new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()) %>。</div>
</div>
</body></html>
