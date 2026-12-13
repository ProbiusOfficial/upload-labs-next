// Ingot Repo 27 入库扫描 —— 制品仓库业务应用（RAW hosted 仓库语义）
use std::collections::HashMap;
use std::fs;
use std::io::{Read, Write};
use std::net::{TcpListener, TcpStream};
use std::path::{Component, Path, PathBuf};
use tokio_stream::StreamExt;

const REPO: &str = "ingot-hosted";
const SCAN_ENGINE: &str = "tokio-tar 0.5.5";

fn data_dir() -> PathBuf {
    PathBuf::from(std::env::var("INGOT_DATA").unwrap_or_else(|_| "/data/ingot".into()))
}

/* ---------------- 小工具 ---------------- */

fn pct_encode(s: &str) -> String {
    let mut out = String::new();
    for b in s.as_bytes() {
        if b.is_ascii_alphanumeric() || b"-._/".contains(b) { out.push(*b as char) } else { out.push_str(&format!("%{:02X}", b)) }
    }
    out
}
fn pct_decode(s: &str) -> String {
    let b = s.as_bytes(); let mut out = Vec::new(); let mut i = 0;
    while i < b.len() {
        if b[i] == b'%' && i + 2 < b.len() {
            if let Ok(v) = u8::from_str_radix(&s[i + 1..i + 3], 16) { out.push(v); i += 3; continue; }
        }
        out.push(b[i]); i += 1;
    }
    String::from_utf8_lossy(&out).into_owned()
}
fn esc(s: &str) -> String {
    s.replace('&', "&amp;").replace('<', "&lt;").replace('>', "&gt;").replace('"', "&quot;")
}
fn bytes_fmt(n: u64) -> String {
    if n < 1024 { format!("{} B", n) } else if n < 1_048_576 { format!("{:.1} KB", n as f64 / 1024.0) } else { format!("{:.1} MB", n as f64 / 1_048_576.0) }
}
fn now_stamp() -> String {
    let out = std::process::Command::new("date").arg("+%Y-%m-%d %H:%M").output().ok();
    out.map(|o| String::from_utf8_lossy(&o.stdout).trim().to_string()).unwrap_or_else(|| "-".into())
}

/* ---------------- 组件存储 ---------------- */

struct Comp { id: String, name: String, size: u64, time: String, precheck_ok: bool, scanned: bool }

fn comp_dir(id: &str) -> PathBuf { data_dir().join("components").join(id) }
fn archive_path(id: &str) -> PathBuf { data_dir().join("archives").join(format!("{}.tar", id)) }
fn blobs_root() -> PathBuf { data_dir().join("blobs") }

fn load_comps() -> Vec<Comp> {
    let mut v = Vec::new();
    let dir = data_dir().join("components");
    if let Ok(rd) = fs::read_dir(&dir) {
        for e in rd.flatten() {
            let id = e.file_name().to_string_lossy().into_owned();
            let meta = e.path().join("meta");
            let Ok(txt) = fs::read_to_string(&meta) else { continue };
            let mut m = HashMap::new();
            for line in txt.lines() {
                if let Some((k, val)) = line.split_once('=') { m.insert(k.to_string(), pct_decode(val)); }
            }
            v.push(Comp {
                id: id.clone(),
                name: m.get("name").cloned().unwrap_or_default(),
                size: m.get("size").and_then(|s| s.parse().ok()).unwrap_or(0),
                time: m.get("time").cloned().unwrap_or_default(),
                precheck_ok: m.get("precheck_ok").map(|s| s == "1").unwrap_or(false),
                scanned: e.path().join("scan.entries").exists(),
            });
        }
    }
    v.sort_by(|a, b| b.id.cmp(&a.id));
    v
}
fn save_meta(c: &Comp) {
    let d = comp_dir(&c.id); let _ = fs::create_dir_all(&d);
    let txt = format!("name={}\nsize={}\ntime={}\nprecheck_ok={}\n",
        pct_encode(&c.name), c.size, pct_encode(&c.time), if c.precheck_ok { "1" } else { "0" });
    let _ = fs::write(d.join("meta"), txt);
}
fn load_comp(id: &str) -> Option<Comp> { load_comps().into_iter().find(|c| c.id == id) }

/* 归档内条目路径 → 安全的存储相对路径；拒绝绝对路径与 .. */
fn safe_rel(name: &str) -> Option<PathBuf> {
    let mut out = PathBuf::new();
    for c in Path::new(name).components() {
        match c {
            Component::Normal(p) => out.push(p),
            Component::CurDir => {}
            _ => return None,
        }
    }
    if out.as_os_str().is_empty() { None } else { Some(out) }
}

/* ---------------- 预检（GNU tar 语义） ---------------- */

struct EntryRec { kind: String, size: u64, name: String, link: String }

fn gnu_tar_version() -> String {
    std::process::Command::new("tar").arg("--version").output().ok()
        .map(|o| String::from_utf8_lossy(&o.stdout).lines().next().unwrap_or("tar").to_string())
        .unwrap_or_else(|| "GNU tar".into())
}

fn precheck(archive: &Path) -> (bool, Vec<EntryRec>) {
    // tar -tvf 列出条目；逐条判定策略：仅允许常规文件与目录
    let out = std::process::Command::new("tar").arg("-tvf").arg(archive).output();
    let Ok(out) = out else { return (false, vec![]) };
    if !out.status.success() { return (false, vec![]) };
    let text = String::from_utf8_lossy(&out.stdout).into_owned();
    let mut recs = Vec::new();
    let mut ok = true;
    for line in text.lines() {
        if line.len() < 12 { continue; }
        let flag = line.as_bytes()[0] as char;
        let (kind, allowed) = match flag {
            '-' => ("常规文件", true),
            'd' => ("目录", true),
            'l' => ("符号链接", false),
            'h' => ("硬链接", false),
            _ => ("其他", false),
        };
        if !allowed { ok = false; }
        // -rw-r--r-- 0/0  2048 2026-12-08 00:00 name[ -> target]
        let parts: Vec<&str> = line.split_whitespace().collect();
        let size: u64 = parts.get(2).and_then(|s| s.parse().ok()).unwrap_or(0);
        let rest = parts.get(5..).map(|p| p.join(" ")).unwrap_or_default();
        let (name, link) = match rest.split_once(" -> ") {
            Some((n, t)) => (n.to_string(), t.to_string()),
            None => (rest, String::new()),
        };
        recs.push(EntryRec { kind: kind.into(), size, name, link });
    }
    if recs.is_empty() { ok = false; }
    (ok, recs)
}

/* ---------------- 入库扫描（tokio-tar 0.5.5 语义） ---------------- */

fn ingest_scan(archive: &Path) -> Result<Vec<EntryRec>, String> {
    let rt = tokio::runtime::Builder::new_current_thread().enable_all().build().map_err(|e| e.to_string())?;
    rt.block_on(async {
        let file = tokio::fs::File::open(archive).await.map_err(|e| e.to_string())?;
        let mut ar = tokio_tar_scan::Archive::new(file);
        let mut entries = ar.entries().map_err(|e| e.to_string())?;
        let mut recs = Vec::new();
        while let Some(item) = entries.next().await {
            let mut entry = item.map_err(|e| e.to_string())?;
            let header = entry.header().clone();
            let name = String::from_utf8_lossy(&header.path_bytes()).into_owned();
            let size = header.entry_size().unwrap_or(0);
            let ty = header.entry_type();
            let (kind, link) = if ty == tokio_tar_scan::EntryType::Symlink {
                ("符号链接", header.link_name_bytes().map(|c| String::from_utf8_lossy(&c).into_owned()).unwrap_or_default())
            } else if ty == tokio_tar_scan::EntryType::Link {
                ("硬链接", header.link_name_bytes().map(|c| String::from_utf8_lossy(&c).into_owned()).unwrap_or_default())
            } else if ty == tokio_tar_scan::EntryType::Directory {
                ("目录", String::new())
            } else if ty.is_file() {
                ("常规文件", String::new())
            } else {
                ("其他", String::new())
            };
            // 写入存储：常规文件落盘；链接条目按归档声明保留
            if let Some(rel) = safe_rel(&name) {
                let dst = blobs_root().join(&rel);
                if ty.is_file() {
                    if let Some(parent) = dst.parent() { let _ = fs::create_dir_all(parent); }
                    let mut buf = Vec::new();
                    tokio::io::AsyncReadExt::read_to_end(&mut entry, &mut buf).await.map_err(|e| e.to_string())?;
                    fs::write(&dst, &buf).map_err(|e| e.to_string())?;
                } else if ty == tokio_tar_scan::EntryType::Directory {
                    let _ = fs::create_dir_all(&dst);
                } else if ty == tokio_tar_scan::EntryType::Symlink {
                    if let Some(parent) = dst.parent() { let _ = fs::create_dir_all(parent); }
                    let _ = fs::remove_file(&dst);
                    let target = header.link_name_bytes().map(|c| String::from_utf8_lossy(&c).into_owned()).unwrap_or_default();
                    let _ = std::os::unix::fs::symlink(&target, &dst);
                }
            }
            recs.push(EntryRec { kind: kind.into(), size, name, link });
        }
        Ok(recs)
    })
}

/* ---------------- HTTP ---------------- */

struct Req { method: String, path: String, query: HashMap<String, String>, headers: HashMap<String, String>, body: Vec<u8> }

struct Resp { status: u16, ctype: String, body: Vec<u8>, extra: Vec<(String, String)> }
impl Resp {
    fn html(status: u16, s: String) -> Resp { Resp { status, ctype: "text/html; charset=utf-8".into(), body: s.into_bytes(), extra: vec![] } }
    fn bytes(status: u16, b: Vec<u8>) -> Resp { Resp { status, ctype: "application/octet-stream".into(), body: b, extra: vec![] } }
    fn redirect(loc: &str) -> Resp { Resp { status: 303, ctype: "text/plain".into(), body: vec![], extra: vec![("Location".into(), loc.into())] } }
}

fn read_req(stream: &mut TcpStream) -> Option<Req> {
    stream.set_read_timeout(Some(std::time::Duration::from_secs(30))).ok()?;
    let mut buf = Vec::new();
    let mut tmp = [0u8; 8192];
    let head_end;
    loop {
        let n = stream.read(&mut tmp).ok()?;
        if n == 0 { return None; }
        buf.extend_from_slice(&tmp[..n]);
        if let Some(p) = find_sub(&buf, b"\r\n\r\n") { head_end = p + 4; break; }
        if buf.len() > 65536 { return None; }
    }
    let head = String::from_utf8_lossy(&buf[..head_end]).into_owned();
    let mut lines = head.lines();
    let first = lines.next()?;
    let mut it = first.split_whitespace();
    let method = it.next()?.to_string();
    let target = it.next()?.to_string();
    let mut headers = HashMap::new();
    for line in lines {
        if let Some((k, v)) = line.split_once(':') { headers.insert(k.trim().to_ascii_lowercase(), v.trim().to_string()); }
    }
    let len: usize = headers.get("content-length").and_then(|v| v.parse().ok()).unwrap_or(0);
    if len > 64 * 1024 * 1024 { return None; }
    while buf.len() < head_end + len {
        let n = stream.read(&mut tmp).ok()?;
        if n == 0 { return None; }
        buf.extend_from_slice(&tmp[..n]);
    }
    let body = buf[head_end..head_end + len].to_vec();
    let (path, query) = match target.split_once('?') {
        Some((p, q)) => (p.to_string(), parse_query(q)),
        None => (target, HashMap::new()),
    };
    Some(Req { method, path: pct_decode(&path), query, headers, body })
}
fn find_sub(h: &[u8], n: &[u8]) -> Option<usize> { h.windows(n.len()).position(|w| w == n) }
fn parse_query(q: &str) -> HashMap<String, String> {
    let mut m = HashMap::new();
    for kv in q.split('&') {
        if let Some((k, v)) = kv.split_once('=') { m.insert(pct_decode(k), pct_decode(v)); }
    }
    m
}

fn send_resp(stream: &mut TcpStream, r: Resp) {
    let text = match r.status {
        200 => "200 OK", 303 => "303 See Other", 400 => "400 Bad Request", 404 => "404 Not Found",
        405 => "405 Method Not Allowed", 409 => "409 Conflict", 413 => "413 Payload Too Large", _ => "500 Internal Server Error",
    };
    let mut head = format!("HTTP/1.1 {}\r\nContent-Type: {}\r\nContent-Length: {}\r\nConnection: close\r\n", text, r.ctype, r.body.len());
    for (k, v) in r.extra { head.push_str(&format!("{}: {}\r\n", k, v)); }
    head.push_str("\r\n");
    let _ = stream.write_all(head.as_bytes());
    let _ = stream.write_all(&r.body);
}

/* ---------------- 页面 ---------------- */

fn layout(title: &str, crumbs: &str, body: &str) -> String {
    format!(r#"<!DOCTYPE html>
<html lang="zh-CN"><head><meta charset="utf-8"><title>{title} - Ingot Repo</title>
<link rel="stylesheet" href="/_shell/ingot.css"><script src="/_shell/ingot.js" defer></script></head>
<body>
<div class="topbar">
  <a class="brand" href="/"><span class="mark"></span>Ingot Repo<span class="edition">Community</span></a>
  <div class="spacer"></div>
  <input class="search" placeholder="搜索制品" oninput="filterRows()" id="q">
  <span class="user">admin</span>
</div>
<div class="frame">
  <nav class="side">
    <h3>浏览</h3>
    <a class="tree-item current" href="/browse"><span class="ico">&#128193;</span>{REPO}</a>
    <a class="tree-item" href="/upload"><span class="ico">&#8682;</span>上传制品包</a>
  </nav>
  <div class="main">
    <div class="crumbbar"><span class="crumbs">{crumbs}</span></div>
    <div class="content">{body}</div>
    <div class="footer">Ingot Repo Community · v3.2.1</div>
  </div>
</div>
</body></html>"#, title = esc(title), crumbs = crumbs, body = body, REPO = REPO)
}

fn page_index() -> String {
    let comps = load_comps();
    let body = format!(r#"
<div class="card"><h2>仓库</h2>
<table class="grid"><thead><tr><th>名称</th><th>类型</th><th>格式</th><th>状态</th><th>URL</th><th>健康检查</th></tr></thead>
<tbody><tr><td><a href="/browse">{REPO}</a></td><td>hosted</td><td>raw</td><td><span class="pill ok">Online</span></td>
<td class="mono">/repository/{REPO}</td><td>&#10003; 正常</td></tr></tbody></table></div>
<div class="card"><h2>概况</h2><div class="pad">已入库制品 <b>{}</b> 个。RAW 仓库按路径组织组件，上传后需通过预检与入库扫描方可下载。</div></div>
"#, comps.len(), REPO = REPO);
    layout("仓库", "<a href=\"/\">仓库</a>", &body)
}

fn page_browse() -> String {
    let comps = load_comps();
    let mut rows = String::new();
    for c in &comps {
        let scan = if c.scanned { format!("<a href=\"/scan?id={}\">查看扫描</a>", c.id) } else { "<span class=\"pill mute\">未入库</span>".into() };
        let pre = if c.precheck_ok { "<span class=\"pill ok\">通过</span>" } else { "<span class=\"pill bad\">未通过</span>" };
        rows.push_str(&format!("<tr><td>{}</td><td>{}</td><td>{}</td><td>{}</td><td>{}</td><td>{}</td></tr>",
            esc(&c.name), bytes_fmt(c.size), pre, scan, esc(&c.time),
            format!("<a href=\"/precheck?id={}\">预检报告</a>", c.id)));
    }
    if comps.is_empty() { rows = "<tr><td colspan=\"6\"><div class=\"empty\">暂无制品，点击右上角「上传制品包」入库第一个版本。</div></td></tr>".into(); }
    let body = format!(r#"
<div class="toolbar" style="margin-bottom:14px"><a class="btn primary" href="/upload">上传制品包</a></div>
<div class="card"><h2>{REPO} · 制品列表</h2>
<table class="grid"><thead><tr><th>名称</th><th>大小</th><th>预检</th><th>入库扫描</th><th>上传时间</th><th>操作</th></tr></thead>
<tbody>{rows}</tbody></table></div>
"#, rows = rows, REPO = REPO);
    layout("制品列表", &format!("<a href=\"/\">仓库</a><span class=\"sep\">/</span>{REPO}", REPO = REPO), &body)
}

fn page_upload() -> String {
    let body = r#"
<div class="card"><h2>上传制品包</h2><div class="pad">
<form method="post" action="/upload" enctype="multipart/form-data">
  <div class="form-row"><label>制品包（.tar）</label>
    <div class="filebox"><button type="button" class="btn" onclick="pickFile()">选择文件</button>
    <span id="fname" class="hint">未选择文件</span>
    <input id="file" name="file" type="file" accept=".tar" style="display:none" onchange="fileChosen()"></div>
  </div>
  <p class="hint">入库流程：上传 → 预检（归档完整性校验）→ 入库扫描（条目登记与内容写入存储）→ 通过仓库地址下载。单包不超过 32 MB。</p>
  <button class="btn primary" type="submit">上传并预检</button>
</form></div></div>
"#;
    layout("上传制品包", &format!("<a href=\"/\">仓库</a><span class=\"sep\">/</span><a href=\"/browse\">{REPO}</a><span class=\"sep\">/</span>上传", REPO = REPO), body)
}

fn entries_table(recs: &[EntryRec], show_link: bool) -> String {
    let mut rows = String::new();
    for r in recs {
        let link = if show_link && !r.link.is_empty() { format!(" → {}", esc(&r.link)) } else { String::new() };
        rows.push_str(&format!("<tr><td class=\"mono\">{}{}</td><td>{}</td><td>{}</td></tr>", esc(&r.name), link, r.kind, bytes_fmt(r.size)));
    }
    format!("<table class=\"grid\"><thead><tr><th>条目</th><th>类型</th><th>大小</th></tr></thead><tbody>{}</tbody></table>", rows)
}

fn page_precheck(c: &Comp, recs: &[EntryRec]) -> String {
    let verdict = if c.precheck_ok {
        "<div class=\"notice ok\">预检通过：归档完整，条目均为常规文件或目录，可确认入库。</div>"
    } else {
        "<div class=\"notice err\">预检未通过：归档包含策略不允许的条目（仅允许常规文件与目录），无法入库。</div>"
    };
    let action = if c.precheck_ok {
        format!("<form method=\"post\" action=\"/ingest?id={}\"><button class=\"btn primary\" type=\"submit\">确认入库</button></form>", c.id)
    } else {
        "<button class=\"btn primary disabled\" disabled>确认入库</button>".to_string()
    };
    let body = format!(r#"
<div class="card"><h2>预检报告 · {name}</h2><div class="pad">
<dl class="meta">
<dt>预检引擎</dt><dd>{engine}</dd>
<dt>归档大小</dt><dd>{size}</dd>
<dt>入库策略</dt><dd>仅允许常规文件与目录</dd>
</dl>
{verdict}
{table}
<div style="margin-top:14px">{action} <a class="btn" href="/browse">返回列表</a></div>
</div></div>
"#, name = esc(&c.name), engine = esc(&gnu_tar_version()), size = bytes_fmt(c.size), verdict = verdict, table = entries_table(recs, true), action = action);
    layout("预检报告", &format!("<a href=\"/\">仓库</a><span class=\"sep\">/</span><a href=\"/browse\">{REPO}</a><span class=\"sep\">/</span>预检", REPO = REPO), &body)
}

fn save_entries(id: &str, file: &str, recs: &[EntryRec]) {
    let txt: String = recs.iter().map(|r| format!("{}\t{}\t{}\t{}\n", pct_encode(&r.kind), r.size, pct_encode(&r.name), pct_encode(&r.link))).collect();
    let _ = fs::write(comp_dir(id).join(file), txt);
}

fn page_scan(c: &Comp, recs: &[EntryRec]) -> String {
    let body = format!(r#"
<div class="card"><h2>入库扫描报告 · {name}</h2><div class="pad">
<dl class="meta">
<dt>扫描引擎</dt><dd>{engine}</dd>
<dt>登记条目</dt><dd>{n} 条</dd>
<dt>存储位置</dt><dd class="mono">/repository/{REPO}/&lt;条目路径&gt;</dd>
</dl>
<div class="notice ok">入库完成：条目已登记并写入存储，可通过仓库地址下载。</div>
{table}
<div style="margin-top:14px"><a class="btn" href="/browse">返回列表</a></div>
</div></div>
"#, name = esc(&c.name), engine = SCAN_ENGINE, n = recs.len(), table = entries_table(recs, false), REPO = REPO);
    layout("入库扫描报告", &format!("<a href=\"/\">仓库</a><span class=\"sep\">/</span><a href=\"/browse\">{REPO}</a><span class=\"sep\">/</span>扫描", REPO = REPO), &body)
}

fn err_page(status: u16, title: &str, msg: &str) -> Resp {
    let body = format!("<div class=\"card\"><h2>{}</h2><div class=\"pad\"><div class=\"notice err\">{}</div><a class=\"btn\" href=\"/browse\">返回列表</a></div></div>", title, msg);
    Resp::html(status, layout(title, "<a href=\"/\">仓库</a>", &body))
}

/* ---------------- 路由 ---------------- */

fn handle(req: &Req) -> Resp {
    match (req.method.as_str(), req.path.as_str()) {
        ("GET", "/") => Resp::html(200, page_index()),
        ("GET", "/browse") => Resp::html(200, page_browse()),
        ("GET", "/upload") => Resp::html(200, page_upload()),
        ("POST", "/upload") => handle_upload(req),
        ("GET", "/precheck") => match req.query.get("id").and_then(|id| load_comp(id)) {
            Some(c) => Resp::html(200, page_precheck(&c, &load_precheck_entries_named(&c.id, "precheck.entries"))),
            None => err_page(404, "未找到制品", "该制品不存在或已被移除。"),
        },
        ("POST", "/ingest") => handle_ingest(req),
        ("GET", "/scan") => match req.query.get("id").and_then(|id| load_comp(id)) {
            Some(c) => Resp::html(200, page_scan(&c, &load_precheck_entries_named(&c.id, "scan.entries"))),
            None => err_page(404, "未找到制品", "该制品不存在或已被移除。"),
        },
        ("GET", p) if p.starts_with("/repository/") => handle_download(p),
        ("GET", "/_shell/ingot.css") => serve_static("ingot.css", "text/css"),
        ("GET", "/_shell/ingot.js") => serve_static("ingot.js", "text/javascript"),
        ("GET", _) => err_page(404, "页面不存在", "请求的地址不存在。"),
        _ => err_page(405, "方法不允许", "该接口不支持此请求方法。"),
    }
}
fn load_precheck_entries_named(id: &str, file: &str) -> Vec<EntryRec> {
    let Ok(txt) = fs::read_to_string(comp_dir(id).join(file)) else { return vec![] };
    txt.lines().filter_map(|l| {
        let mut it = l.split('\t');
        Some(EntryRec { kind: pct_decode(it.next()?), size: it.next()?.parse().ok()?, name: pct_decode(it.next()?), link: pct_decode(it.next()?) })
    }).collect()
}

fn serve_static(name: &str, ctype: &str) -> Resp {
    match fs::read(format!("/app/_shell/{}", name)) {
        Ok(b) => Resp { status: 200, ctype: ctype.into(), body: b, extra: vec![] },
        Err(_) => Resp::bytes(404, vec![]),
    }
}

fn handle_download(path: &str) -> Resp {
    let rel = match path.strip_prefix(&format!("/repository/{}/", REPO)) {
        Some(r) => r,
        None => return err_page(404, "仓库不存在", "请求的仓库不存在。"),
    };
    let rel = match safe_rel(rel) {
        Some(r) => r,
        None => return err_page(400, "路径不合法", "请求的制品路径不合法。"),
    };
    let full = blobs_root().join(&rel);
    if full.is_dir() { return err_page(404, "制品不存在", "请求的制品路径不存在。"); }
    match fs::read(&full) {
        Ok(b) => Resp::bytes(200, b),
        Err(_) => err_page(404, "制品不存在", "请求的制品路径不存在。"),
    }
}

fn handle_upload(req: &Req) -> Resp {
    let Some((filename, content)) = parse_multipart(req) else {
        return err_page(400, "上传失败", "未接收到制品包文件。");
    };
    if !filename.ends_with(".tar") {
        return err_page(400, "格式不支持", "仅接受 .tar 归档格式的制品包。");
    }
    if content.len() > 32 * 1024 * 1024 {
        return err_page(413, "制品包过大", "单个制品包不超过 32 MB。");
    }
    // 归档完整性：ustar 魔数
    if content.len() < 1024 || &content[257..262] != b"ustar" {
        return err_page(400, "格式不支持", "归档不完整或不是有效的 tar 格式。");
    }
    let id = new_id();
    let _ = fs::create_dir_all(data_dir().join("archives"));
    let _ = fs::create_dir_all(comp_dir(&id));
    if fs::write(archive_path(&id), &content).is_err() {
        return err_page(500, "保存失败", "制品包保存失败，请重试。");
    }
    let (ok, recs) = precheck(&archive_path(&id));
    let c = Comp { id: id.clone(), name: filename, size: content.len() as u64, time: now_stamp(), precheck_ok: ok, scanned: false };
    save_meta(&c);
    save_entries(&id, "precheck.entries", &recs);
    Resp::redirect(&format!("/precheck?id={}", id))
}

fn handle_ingest(req: &Req) -> Resp {
    let Some(id) = req.query.get("id") else { return err_page(400, "参数缺失", "缺少制品标识。"); };
    let Some(mut c) = load_comp(id) else { return err_page(404, "未找到制品", "该制品不存在或已被移除。"); };
    if !c.precheck_ok {
        return err_page(409, "无法入库", "该制品预检未通过，已禁止入库。请修正归档后重新上传。");
    }
    match ingest_scan(&archive_path(&c.id)) {
        Ok(recs) => {
            save_entries(&c.id, "scan.entries", &recs);
            c.scanned = true;
            save_meta(&c);
            Resp::redirect(&format!("/scan?id={}", c.id))
        }
        Err(e) => err_page(500, "入库扫描失败", &format!("扫描引擎报告错误：{}", esc(&e))),
    }
}

fn parse_multipart(req: &Req) -> Option<(String, Vec<u8>)> {
    let ctype = req.headers.get("content-type")?.clone();
    let boundary = ctype.split("boundary=").nth(1)?.trim().to_string();
    let marker = format!("--{}", boundary);
    let body = &req.body;
    let mut pos = 0;
    while let Some(p) = find_sub(&body[pos..], marker.as_bytes()) {
        let start = pos + p + marker.len();
        if body.get(start..start + 2) == Some(b"--") { break; }
        let part_start = start + 2; // skip CRLF
        let head_end = find_sub(&body[part_start..], b"\r\n\r\n")? + part_start;
        let head = String::from_utf8_lossy(&body[part_start..head_end]).into_owned();
        let content_start = head_end + 4;
        let next = find_sub(&body[content_start..], marker.as_bytes())?;
        let content_end = content_start + next; // 结尾前有 CRLF
        let content_end = content_end.saturating_sub(2);
        if head.contains("name=\"file\"") {
            let fname = head.split("filename=\"").nth(1)?.split('"').next()?.to_string();
            let base = Path::new(&fname).file_name().map(|s| s.to_string_lossy().into_owned())?;
            return Some((base, body[content_start..content_end].to_vec()));
        }
        pos = content_start + next;
    }
    None
}

fn new_id() -> String {
    let out = std::process::Command::new("date").arg("+%Y%m%d-%H%M%S").output().ok()
        .map(|o| String::from_utf8_lossy(&o.stdout).trim().to_string()).unwrap_or_else(|| "rel".into());
    static mut SEQ: u32 = 0;
    let seq = unsafe { SEQ += 1; SEQ };
    let pid = std::process::id();
    format!("{}-{}-{}", out, pid, seq)
}

fn serve() {
    let addr = std::env::var("INGOT_ADDR").unwrap_or_else(|_| "0.0.0.0:8080".into());
    let _ = fs::create_dir_all(data_dir().join("archives"));
    let _ = fs::create_dir_all(data_dir().join("components"));
    let _ = fs::create_dir_all(blobs_root());
    let listener = TcpListener::bind(&addr).expect("bind");
    eprintln!("ingot-repo listening on {}", addr);
    for stream in listener.incoming() {
        if let Ok(mut s) = stream {
            std::thread::spawn(move || {
                if let Some(req) = read_req(&mut s) {
                    let resp = handle(&req);
                    send_resp(&mut s, resp);
                }
            });
        }
    }
}

fn main() {
    let args: Vec<String> = std::env::args().collect();
    match args.get(1).map(|s| s.as_str()) {
        _ => serve(),
    }
}
