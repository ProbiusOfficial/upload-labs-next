// 站点网关的分片检查：按 Content-Type 中 boundary 参数切分部件并检查文件名。
var BLOCKED = /\.(php|php3|php4|php5|phtml|phar|jsp|jspx|asp|aspx|exe|sh|cgi|pl|py|rb|war)$/i;

function boundaryOf(ct) {
  var m = /boundary=([^;]+)/.exec(ct || '');
  return m ? m[1].trim() : '';
}

function splitParts(text, boundary) {
  if (!boundary) return [];
  var marker = '--' + boundary;
  var raw = text.split(marker);
  var out = [];
  for (var i = 1; i < raw.length - 1; i += 1) {
    if (raw[i].indexOf('--') === 0) continue;
    out.push(raw[i]);
  }
  return out;
}

function filenameOf(head) {
  var m = /filename="([^"]*)"/i.exec(head);
  return m ? m[1] : '';
}

async function handle(r) {
  try {
    var ct = r.headersIn['Content-Type'] || '';
    var boundary = boundaryOf(ct);
    var body = r.requestBuffer;
    var text = body ? body.toString('utf8') : '';
    var parts = splitParts(text, boundary);
    var names = [];
    var blocked = '';
    for (var i = 0; i < parts.length; i += 1) {
      var idx = parts[i].indexOf('\r\n\r\n');
      if (idx < 0) continue;
      var name = filenameOf(parts[i].slice(0, idx));
      if (name) names.push(name);
      if (name && BLOCKED.test(name)) blocked = name;
    }
    r.log('gate bytes=' + (body ? body.length : -1) + ' boundary=' + boundary + ' parts=' + parts.length + ' names=' + names.join('|') + ' decision=' + (blocked ? 'deny' : 'allow'));
    if (blocked) {
      r.return(403, '文件类型不在允许范围内，请上传图片、文档或压缩包。');
      return;
    }
    var res = await r.subrequest('/internal' + r.uri, {
      method: 'POST',
      body: body,
      headers: { 'Content-Type': ct, 'X-Gate-Parts': String(parts.length) }
    });
    r.return(res.status, res.responseText || '');
  } catch (e) {
    r.log('gate error=' + e.message);
    r.return(500, '分片检查暂时不可用，请稍后重试。');
  }
}

export default { handle };
