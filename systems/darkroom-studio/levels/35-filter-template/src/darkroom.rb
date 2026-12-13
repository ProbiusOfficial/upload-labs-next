# Darkroom Studio 35 滤镜模板 —— 摄影后期工作台业务应用
require 'socket'
require 'json'
require 'fileutils'
require 'mini_magick'

DATA = ENV['DARKROOM_DATA'] || '/data/darkroom'
PHOTOS = File.join(DATA, 'photos')
TEMPLATES = File.join(DATA, 'templates')
PREVIEWS = File.join(DATA, 'previews')
JOBS = File.join(DATA, 'jobs.log')
RENDER_ENGINE = 'ImageMagick 6.9.11'

# ---------------- 小工具 ----------------

def esc(s) = s.to_s.gsub('&', '&amp;').gsub('<', '&lt;').gsub('>', '&gt;').gsub('"', '&quot;')

def pct_decode(s)
  s.gsub(/%([0-9A-Fa-f]{2})/) { [$1].pack('H2') }.force_encoding('UTF-8')
end

def bytes_fmt(n)
  return "#{n} B" if n < 1024
  return format('%.1f KB', n / 1024.0) if n < 1_048_576
  format('%.1f MB', n / 1_048_576.0)
end

def now_stamp = Time.now.strftime('%Y-%m-%d %H:%M')

def safe_name(name)
  base = File.basename(name.to_s)
  return nil if base.empty? || base.start_with?('.') || base.include?('..')
  base
end

# ---------------- 数据 ----------------

def list_photos
  Dir.glob(File.join(PHOTOS, '*')).sort.reverse.map do |f|
    meta = File.join(f + '.meta')
    m = File.exist?(meta) ? JSON.parse(File.read(meta)) : {}
    { id: File.basename(f), name: m['name'] || File.basename(f), fmt: m['fmt'] || 'unknown',
      size: File.size(f), time: m['time'] || '-' }
  end
end

def list_templates
  Dir.glob(File.join(TEMPLATES, '*.json')).sort.reverse.map do |f|
    t = JSON.parse(File.read(f))
    t.merge(id: File.basename(f, '.json'))
  end
end

def load_template(id)
  f = File.join(TEMPLATES, "#{File.basename(id)}.json")
  return nil unless File.exist?(f)
  JSON.parse(File.read(f)).merge(id: File.basename(id, '.json'))
end

def list_jobs
  return [] unless File.exist?(JOBS)
  File.readlines(JOBS).map(&:chomp).reverse.map do |l|
    t, w, tpl, status, pid = l.split("\t")
    { time: t, work: w, template: tpl, status: status, preview: pid }
  end
end

def photo_path(id) = File.join(PHOTOS, File.basename(id))
def photo_exists?(id) = File.exist?(photo_path(id))

# ---------------- 渲染 ----------------

def render_preview(work_id, tpl)
  src = photo_path(work_id)
  pid = "#{Time.now.strftime('%Y%m%d%H%M%S')}-#{rand(10000)}"
  out = File.join(PREVIEWS, "#{pid}.png")
  begin
    MiniMagick::Tool::Convert.new do |c|
      c << src
      c.resize '960x720>'
      c.font 'DejaVu-Sans'
      c.pointsize '28'
      c.fill '#f5f5f5'
      c.annotate '+24+48', tpl['overlay'].to_s
      c.set 'label', tpl['credit'].to_s
      c << out
    end
    [true, pid]
  rescue StandardError
    [false, pid]
  end
end

# ---------------- HTTP ----------------

Req = Struct.new(:method, :path, :query, :headers, :body)
Resp = Struct.new(:status, :ctype, :body, :location)

def html_resp(status, body) = Resp.new(status, 'text/html; charset=utf-8', body, nil)
def bytes_resp(status, body, ctype = 'application/octet-stream') = Resp.new(status, ctype, body, nil)
def redirect(loc) = Resp.new(303, 'text/plain', '', loc)

STATUS_TEXT = {
  200 => '200 OK', 303 => '303 See Other', 400 => '400 Bad Request', 404 => '404 Not Found',
  405 => '405 Method Not Allowed', 409 => '409 Conflict', 413 => '413 Payload Too Large',
  500 => '500 Internal Server Error'
}.freeze

def read_req(sock)
  head = +''
  until head.include?("\r\n\r\n")
    chunk = sock.readpartial(8192)
    head << chunk
    return nil if head.bytesize > 65536
  end
  header_text, rest = head.split("\r\n\r\n", 2)
  lines = header_text.split("\r\n")
  method, target, = lines[0].split(' ')
  headers = {}
  lines[1..].each do |l|
    k, v = l.split(':', 2)
    headers[k.strip.downcase] = v.strip if k && v
  end
  len = headers['content-length'].to_i
  return nil if len > 64 * 1024 * 1024
  body = rest || +''
  while body.bytesize < len
    body << sock.readpartial(8192)
  end
  body = body[0, len]
  path, qs = target.split('?', 2)
  query = {}
  qs&.split('&')&.each do |kv|
    k, v = kv.split('=', 2)
    query[pct_decode(k)] = pct_decode(v || '') if k
  end
  Req.new(method, pct_decode(path), query, headers, body)
rescue EOFError, IOError
  nil
end

def send_resp(sock, r)
  head = "HTTP/1.1 #{STATUS_TEXT[r.status] || '500 Internal Server Error'}\r\n"
  head << "Content-Type: #{r.ctype}\r\n"
  head << "Content-Length: #{r.body.bytesize}\r\n"
  head << "Location: #{r.location}\r\n" if r.location
  head << "Connection: close\r\n\r\n"
  sock.write(head)
  sock.write(r.body)
end

# ---------------- 页面 ----------------

def layout(title, crumbs, body)
  <<~HTML
    <!DOCTYPE html>
    <html lang="zh-CN"><head><meta charset="utf-8"><title>#{esc(title)} - Darkroom Studio</title>
    <link rel="stylesheet" href="/_shell/darkroom.css"><script src="/_shell/darkroom.js" defer></script></head>
    <body>
    <div class="topbar">
      <a class="brand" href="/"><span class="mark"></span>Darkroom Studio<span class="edition">Local</span></a>
      <div class="spacer"></div>
      <input class="search" placeholder="搜索作品与模板" oninput="filterRows()" id="q">
      <span class="user">editor</span>
    </div>
    <div class="frame">
      <nav class="side">
        <h3>工作台</h3>
        <a class="tree-item current" href="/"><span class="ico">&#128248;</span>作品墙</a>
        <a class="tree-item" href="/works"><span class="ico">&#128193;</span>作品管理</a>
        <a class="tree-item" href="/templates"><span class="ico">&#127912;</span>滤镜模板库</a>
        <h3>任务</h3>
        <a class="tree-item" href="/jobs"><span class="ico">&#8987;</span>渲染任务</a>
        <a class="tree-item" href="/works/upload"><span class="ico">&#8682;</span>上传作品</a>
      </nav>
      <div class="main">
        <div class="crumbbar"><span class="crumbs">#{crumbs}</span></div>
        <div class="content">#{body}</div>
        <div class="footer">Darkroom Studio Local · 渲染引擎 #{RENDER_ENGINE}</div>
      </div>
    </div>
    </body></html>
  HTML
end

def page_index
  photos = list_photos
  wall = photos.map do |p|
    %(<div class="photo"><img src="/photos/#{p[:id]}" alt=""><div class="cap">#{esc(p[:name])}</div><div class="sub">#{p[:fmt]} · #{bytes_fmt(p[:size])}</div></div>)
  end.join
  wall = '<div class="empty">还没有作品，先去「上传作品」导入第一批照片。</div>' if photos.empty?
  tpls = list_templates.length
  jobs = list_jobs.length
  body = <<~HTML
    <div class="card"><h2>作品墙</h2><div class="wall">#{wall}</div></div>
    <div class="card"><h2>工作台概况</h2><div class="pad">作品 <b>#{photos.length}</b> 件，滤镜模板 <b>#{tpls}</b> 套，渲染任务 <b>#{jobs}</b> 条。选择作品与模板即可生成滤镜预览。</div></div>
  HTML
  layout('作品墙', '<a href="/">工作台</a>', body)
end

def page_works
  rows = list_photos.map do |p|
    "<tr><td>#{esc(p[:name])}</td><td>#{p[:fmt]}</td><td>#{bytes_fmt(p[:size])}</td><td>#{esc(p[:time])}</td>"     "<td><a href=\"/photos/#{p[:id]}\">查看</a></td></tr>"
  end.join
  rows = '<tr><td colspan="5"><div class="empty">暂无作品。</div></td></tr>' if rows.empty?
  body = <<~HTML
    <div class="toolbar" style="margin-bottom:14px"><a class="btn primary" href="/works/upload">上传作品</a></div>
    <div class="card"><h2>作品管理</h2>
    <table class="grid"><thead><tr><th>名称</th><th>格式</th><th>大小</th><th>导入时间</th><th>操作</th></tr></thead>
    <tbody>#{rows}</tbody></table></div>
  HTML
  layout('作品管理', '<a href="/">工作台</a><span class="sep">/</span>作品', body)
end

def page_upload_photo
  body = <<~HTML
    <div class="card"><h2>上传作品</h2><div class="pad">
    <form method="post" action="/works/upload" enctype="multipart/form-data">
      <div class="form-row"><label>照片文件（PNG / JPG / SVG）</label>
        <div class="filebox"><button type="button" class="btn" onclick="pickFile()">选择文件</button>
        <span id="fname" class="hint">未选择文件</span>
        <input id="file" name="file" type="file" accept=".png,.jpg,.jpeg,.svg" style="display:none" onchange="fileChosen()"></div>
      </div>
      <p class="hint">支持常见栅格格式与 SVG 矢量稿，单文件不超过 16 MB。SVG 会由渲染引擎统一转成栅格预览。</p>
      <button class="btn primary" type="submit">导入作品</button>
    </form></div></div>
  HTML
  layout('上传作品', '<a href="/">工作台</a><span class="sep">/</span><a href="/works">作品</a><span class="sep">/</span>上传', body)
end

def page_templates
  rows = list_templates.map do |t|
    uses = list_jobs.count { |j| j[:template] == t[:name] }
    "<tr><td>#{esc(t['name'])}</td><td class=\"mono\">#{esc(t['overlay'])}</td><td class=\"mono\">#{esc(t['credit'])}</td>"     "<td>#{uses}</td><td>#{esc(t['created'])}</td><td><a href=\"/templates/detail?id=#{t[:id]}\">详情</a></td></tr>"
  end.join
  rows = '<tr><td colspan="6"><div class="empty">暂无模板。</div></td></tr>' if rows.empty?
  body = <<~HTML
    <div class="toolbar" style="margin-bottom:14px"><a class="btn primary" href="/templates/upload">上传模板</a></div>
    <div class="card"><h2>滤镜模板库</h2>
    <table class="grid"><thead><tr><th>名称</th><th>叠加文字</th><th>署名</th><th>使用次数</th><th>创建时间</th><th>操作</th></tr></thead>
    <tbody>#{rows}</tbody></table></div>
  HTML
  layout('滤镜模板库', '<a href="/">工作台</a><span class="sep">/</span>模板', body)
end

def page_upload_template
  body = <<~HTML
    <div class="card"><h2>上传滤镜模板</h2><div class="pad">
    <form method="post" action="/templates/upload" enctype="multipart/form-data">
      <div class="form-row"><label>模板文件（.json）</label>
        <div class="filebox"><button type="button" class="btn" onclick="pickFile()">选择文件</button>
        <span id="fname" class="hint">未选择文件</span>
        <input id="file" name="file" type="file" accept=".json" style="display:none" onchange="fileChosen()"></div>
      </div>
      <p class="hint">模板为 JSON 描述文件，字段：<span class="mono">name</span>（模板名）、<span class="mono">overlay</span>（叠加文字）、<span class="mono">credit</span>（署名）。渲染时叠加文字绘制在预览左上角，署名写入预览的元数据。</p>
      <button class="btn primary" type="submit">导入模板</button>
    </form></div></div>
  HTML
  layout('上传滤镜模板', '<a href="/">工作台</a><span class="sep">/</span><a href="/templates">模板</a><span class="sep">/</span>上传', body)
end

def page_template_detail(t)
  works = list_photos.map { |p| %(<option value="#{p[:id]}">#{esc(p[:name])}</option>) }.join
  body = <<~HTML
    <div class="card"><h2>模板详情 · #{esc(t['name'])}</h2><div class="pad">
    <dl class="meta">
      <dt>叠加文字</dt><dd class="mono">#{esc(t['overlay'])}</dd>
      <dt>署名</dt><dd class="mono">#{esc(t['credit'])}</dd>
      <dt>创建时间</dt><dd>#{esc(t['created'])}</dd>
      <dt>渲染引擎</dt><dd>#{RENDER_ENGINE}</dd>
    </dl>
    <form method="post" action="/render" class="toolbar">
      <input type="hidden" name="template_id" value="#{t[:id]}">
      <select name="work_id" style="background:var(--panel2);color:var(--text);border:1px solid var(--line);border-radius:6px;padding:6px 10px">#{works}</select>
      <button class="btn primary" type="submit">生成滤镜预览</button>
    </form>
    <div style="margin-top:14px"><a class="btn" href="/templates">返回模板库</a></div>
    </div></div>
  HTML
  layout('模板详情', '<a href="/">工作台</a><span class="sep">/</span><a href="/templates">模板</a><span class="sep">/</span>详情', body)
end

def page_jobs
  rows = list_jobs.map do |j|
    status = j[:status] == 'ok' ? '<span class="pill ok">完成</span>' : '<span class="pill bad">失败</span>'
    link = j[:status] == 'ok' ? %(<a href="/previews/#{j[:preview]}.png">下载预览</a>) : '<span class="pill mute">无产出</span>'
    "<tr><td>#{esc(j[:time])}</td><td>#{esc(j[:work])}</td><td>#{esc(j[:template])}</td><td>#{status}</td><td>#{link}</td></tr>"
  end.join
  rows = '<tr><td colspan="5"><div class="empty">暂无渲染任务，到模板详情页发起。</div></td></tr>' if rows.empty?
  body = <<~HTML
    <div class="card"><h2>渲染任务</h2>
    <table class="grid"><thead><tr><th>时间</th><th>作品</th><th>模板</th><th>状态</th><th>产出</th></tr></thead>
    <tbody>#{rows}</tbody></table></div>
    <div class="card"><h2>说明</h2><div class="pad"><span class="hint">渲染失败通常意味着模板参数不被渲染引擎接受，请检查叠加文字与署名后重试。</span></div></div>
  HTML
  layout('渲染任务', '<a href="/">工作台</a><span class="sep">/</span>渲染任务', body)
end

def err_page(status, title, msg)
  body = %(<div class="card"><h2>#{title}</h2><div class="pad"><div class="notice err">#{msg}</div><a class="btn" href="/">返回工作台</a></div></div>)
  html_resp(status, layout(title, '<a href="/">工作台</a>', body))
end

# ---------------- 处理 ----------------

def parse_multipart(req)
  ctype = req.headers['content-type'] or return nil
  boundary = ctype.split('boundary=', 2)[1]&.strip or return nil
  marker = "--#{boundary}"
  parts = req.body.split(marker)
  parts.each do |part|
    next if part.empty? || part.start_with?('--')
    head, content = part.split("\r\n\r\n", 2)
    next unless head && content
    content = content[0...-2] if content.end_with?("\r\n")
    if head.include?('name="file"')
      fname = head.split('filename="', 2)[1]&.split('"', 2)&.[](0) or return nil
      base = safe_name(fname) or return nil
      return [base, content]
    end
  end
  nil
end

def handle_upload_photo(req)
  pair = parse_multipart(req) or return err_page(400, '导入失败', '未接收到照片文件。')
  name, content = pair
  ext = File.extname(name).downcase
  unless %w[.png .jpg .jpeg .svg].include?(ext)
    return err_page(400, '格式不支持', '仅接受 PNG / JPG / SVG 格式的作品文件。')
  end
  return err_page(413, '文件过大', '单个作品文件不超过 16 MB。') if content.bytesize > 16 * 1024 * 1024
  id = "#{Time.now.strftime('%Y%m%d%H%M%S')}-#{rand(10000)}#{ext}"
  File.write(photo_path(id), content)
  File.write(photo_path(id) + '.meta', JSON.generate({ name: name, fmt: ext.delete('.').upcase, time: now_stamp }))
  redirect('/works')
end

def handle_upload_template(req)
  pair = parse_multipart(req) or return err_page(400, '导入失败', '未接收到模板文件。')
  name, content = pair
  return err_page(400, '格式不支持', '仅接受 .json 格式的模板描述文件。') unless name.end_with?('.json')
  return err_page(413, '文件过大', '模板描述文件不超过 64 KB。') if content.bytesize > 64 * 1024
  begin
    t = JSON.parse(content)
  rescue StandardError
    return err_page(400, '模板无效', '模板描述文件不是有效的 JSON。')
  end
  unless t.is_a?(Hash) && t['name'].is_a?(String) && t['overlay'].is_a?(String) && t['credit'].is_a?(String)
    return err_page(400, '模板无效', '模板缺少 name / overlay / credit 字段。')
  end
  if [t['name'], t['overlay'], t['credit']].any? { |s| s.bytesize > 200 }
    return err_page(400, '模板无效', '字段长度不能超过 200 字节。')
  end
  id = "#{Time.now.strftime('%Y%m%d%H%M%S')}-#{rand(10000)}"
  File.write(File.join(TEMPLATES, "#{id}.json"), JSON.generate({ 'name' => t['name'], 'overlay' => t['overlay'], 'credit' => t['credit'], 'created' => now_stamp }))
  redirect("/templates/detail?id=#{id}")
end

def handle_render(req)
  body = req.body.unpack('A*')[0] || ''
  params = {}
  body.split('&').each do |kv|
    k, v = kv.split('=', 2)
    params[pct_decode(k)] = pct_decode(v || '') if k
  end
  work_id = params['work_id'] or return err_page(400, '参数缺失', '缺少作品标识。')
  tpl_id = params['template_id'] or return err_page(400, '参数缺失', '缺少模板标识。')
  return err_page(404, '未找到作品', '该作品不存在或已被移除。') unless photo_exists?(work_id)
  tpl = load_template(tpl_id) or return err_page(404, '未找到模板', '该模板不存在或已被移除。')
  ok, pid = render_preview(work_id, tpl)
  work_name = list_photos.find { |p| p[:id] == work_id }&.[](:name) || work_id
  File.open(JOBS, 'a') do |f|
    f.puts([now_stamp, work_name, tpl['name'], ok ? 'ok' : 'fail', ok ? pid : '-'].join("\t"))
  end
  redirect('/jobs')
end

def serve_file(path, ctype)
  return bytes_resp(404, '') unless File.exist?(path)
  bytes_resp(200, File.binread(path), ctype)
end

def handle(req)
  case [req.method, req.path]
  in ['GET', '/'] then html_resp(200, page_index)
  in ['GET', '/works'] then html_resp(200, page_works)
  in ['GET', '/works/upload'] then html_resp(200, page_upload_photo)
  in ['POST', '/works/upload'] then handle_upload_photo(req)
  in ['GET', '/templates'] then html_resp(200, page_templates)
  in ['GET', '/templates/upload'] then html_resp(200, page_upload_template)
  in ['POST', '/templates/upload'] then handle_upload_template(req)
  in ['GET', '/templates/detail']
    t = load_template(req.query['id'])
    t ? html_resp(200, page_template_detail(t)) : err_page(404, '未找到模板', '该模板不存在或已被移除。')
  in ['POST', '/render'] then handle_render(req)
  in ['GET', '/jobs'] then html_resp(200, page_jobs)
  in ['GET', p] if p.start_with?('/photos/')
    id = File.basename(p.sub('/photos/', ''))
    photo_exists?(id) ? serve_file(photo_path(id), 'application/octet-stream') : bytes_resp(404, '')
  in ['GET', p] if p.start_with?('/previews/')
    fname = File.basename(p.sub('/previews/', ''))
    fname.end_with?('.png') ? serve_file(File.join(PREVIEWS, fname), 'image/png') : bytes_resp(404, '')
  in ['GET', '/_shell/darkroom.css'] then serve_file('/app/_shell/darkroom.css', 'text/css')
  in ['GET', '/_shell/darkroom.js'] then serve_file('/app/_shell/darkroom.js', 'text/javascript')
  in ['GET', _] then err_page(404, '页面不存在', '请求的地址不存在。')
  else err_page(405, '方法不允许', '该接口不支持此请求方法。')
  end
end

# ---------------- 启动 ----------------

FileUtils.mkdir_p([PHOTOS, TEMPLATES, PREVIEWS])
host = ENV['DARKROOM_HOST'] || '0.0.0.0'
port = (ENV['DARKROOM_PORT'] || '8080').to_i
server = TCPServer.new(host, port)
warn("darkroom-studio listening on #{host}:#{port}")
loop do
  sock = server.accept
  Thread.new(sock) do |s|
    begin
      req = read_req(s)
      send_resp(s, handle(req)) if req
    rescue StandardError
      begin
        send_resp(s, err_page(500, '服务错误', '请求处理失败，请重试。'))
      rescue StandardError
        nil
      end
    ensure
      s.close rescue nil
    end
  end
end
