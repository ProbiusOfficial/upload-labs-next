// Ingot Repo 28 索引重建 —— 制品仓库业务应用（RAW hosted 仓库语义）
use std::collections::HashMap;
use std::fs;
use std::io::{Read, Write};
use std::net::{TcpListener, TcpStream};
use std::path::{Component, Path, PathBuf};

const REPO: &str = "ingot-hosted";
const GATE_ENGINE: &str = "tar-rs 0.4.45";
const INDEX_ENGINE: &str = "tar-rs 0.4.44（兼容模式）";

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

struct Comp { id: String, name: String, size: u64, time: String, admit_ok: bool, indexed: bool }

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
                admit_ok: m.get("admit_ok").map(|s| s == "1").unwrap_or(false),
                indexed: e.path().join("index.entries").exists(),
            });
        }
    }
    v.sort_by(|a, b| b.id.cmp(&a.id));
    v
}
fn save_meta(c: &Comp) {
    let d = comp_dir(&c.id); let _ = fs::create_dir_all(&d);
    let txt = format!("name={}\nsize={}\ntime={}\nadmit_ok={}\n",
        pct_encode(&c.name), c.size, pct_encode(&c.time), if c.admit_ok { "1" } else { "0" });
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

/* ---------------- 条目记录 ---------------- */

struct EntryRec { kind: String, size: u64, name: String, link: String }

fn kind_of(ty_is_file: bool, ty_is_dir: bool, ty_is_sym: bool, ty_is_link: bool) -> &'static str {
    if ty_is_sym { "符号链接" } else if ty_is_link { "硬链接" } else if ty_is_dir { "目录" } else if ty_is_file { "常规文件" } else { "其他" }
}

/* ---------------- 准入校验（独立组件 ingot-gate，tar-rs 0.4.45 语义） ---------------- */

fn admit_check(archive: &Path) -> (bool, Vec<EntryRec>) {
    let out = std::process::Command::new("ingot-gate").arg(archive).output();
    let Ok(out) = out else { return (false, vec![]) };
    if !out.status.success() { return (false, vec![]) };
    let text = String::from_utf8_lossy(&out.stdout).into_owned();
    let mut lines = text.lines();
    let verdict = lines.next().unwrap_or("REJECT");
    let mut recs = Vec::new();
    for line in lines {
        let mut it = line.split('\t');
        let (Some(kind), Some(size), Some(name), Some(link)) = (it.next(), it.next(), it.next(), it.next()) else { continue };
        recs.push(EntryRec {
            kind: kind.to_string(),
            size: size.parse().unwrap_or(0),
            name: pct_decode(name),
            link: pct_decode(link),
        });
    }
    (verdict == "OK", recs)
}

/* ---------------- 重建索引（tar-rs 0.4.44 兼容模式语义） ---------------- */

fn rebuild_index(archive: &Path) -> Result<Vec<EntryRec>, String> {
    let f = fs::File::open(archive).map_err(|e| e.to_string())?;
    let mut ar = tar_indexer::Archive::new(f);
    let mut recs = Vec::new();
    let entries = ar.entries().map_err(|e| e.to_string())?;
    for item in entries {
        let mut entry = item.map_err(|e| e.to_string())?;
        let (name, size, is_file, is_dir, is_sym, link) = {
            let h = entry.header();
            let ty = h.entry_type();
            let link = if ty == tar_indexer::EntryType::Symlink || ty == tar_indexer::EntryType::Link {
                String::from_utf8_lossy(&h.link_name_bytes().unwrap_or_default()).into_owned()
            } else { String::new() };
            (
                String::from_utf8_lossy(&entry.path_bytes()).into_owned(),
                h.entry_size().unwrap_or(0),
                ty.is_file(),
                ty == tar_indexer::EntryType::Directory,
                ty == tar_indexer::EntryType::Symlink,
                link,
            )
        };
        let kind = kind_of(is_file, is_dir, is_sym, false);
        // 写入存储：常规文件落盘；链接条目按归档声明保留
        if let Some(rel) = safe_rel(&name) {
            let dst = blobs_root().join(&rel);
            if is_file {
                if let Some(parent) = dst.parent() { let _ = fs::create_dir_all(parent); }
                let mut buf = Vec::new();
                entry.read_to_end(&mut buf).map_err(|e| e.to_string())?;
                fs::write(&dst, &buf).map_err(|e| e.to_string())?;
            } else if is_dir {
                let _ = fs::create_dir_all(&dst);
            } else if is_sym {
                if let Some(parent) = dst.parent() { let _ = fs::create_dir_all(parent); }
                let _ = fs::remove_file(&dst);
                let _ = std::os::unix::fs::symlink(&link, &dst);
            }
        }
        recs.push(EntryRec { kind: kind.into(), size, name, link });
    }
    Ok(recs)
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
    <a class="tree-item" href="/upload"><span class="ico">&#8682;</span>上传制品版本</a>
    <h3>维护</h3>
    <a class="tree-item" href="/search"><span class="ico">&#128269;</span>索引搜索</a>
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
    let indexed = comps.iter().filter(|c| c.indexed).count();
    let body = format!(r#"
<div class="card"><h2>仓库</h2>
<table class="grid"><thead><tr><th>名称</th><th>类型</th><th>格式</th><th>状态</th><th>URL</th><th>健康检查</th></tr></thead>
<tbody><tr><td><a href="/browse">{REPO}</a></td><td>hosted</td><td>raw</td><td><span class="pill ok">Online</span></td>
<td class="mono">/repository/{REPO}</td><td>&#10003; 正常</td></tr></tbody></table></div>
<div class="card"><h2>索引概况</h2><div class="pad">已入库版本 <b>{}</b> 个，其中 <b>{}</b> 个已完成索引重建。历史版本的索引可通过「重建索引」作业重新生成。</div></div>
"#, comps.len(), indexed, REPO = REPO);
    layout("仓库", "<a href=\"/\">仓库</a>", &body)
}

fn page_browse() -> String {
    let comps = load_comps();
    let mut rows = String::new();
    for c in &comps {
        let idx = if c.indexed {
            let n = load_entries(&c.id, "index.entries").len();
            format!("<a href=\"/index?id={}\">已索引（{} 条）</a>", c.id, n)
        } else { "<span class=\"pill mute\">未索引</span>".into() };
        let pre = if c.admit_ok { "<span class=\"pill ok\">通过</span>" } else { "<span class=\"pill bad\">未通过</span>" };
        rows.push_str(&format!("<tr><td>{}</td><td>{}</td><td>{}</td><td>{}</td><td>{}</td><td><a href=\"/admit?id={}\">准入报告</a></td></tr>",
            esc(&c.name), bytes_fmt(c.size), pre, idx, esc(&c.time), c.id));
    }
    if comps.is_empty() { rows = "<tr><td colspan=\"6\"><div class=\"empty\">暂无版本，点击上方「上传制品版本」入库第一个版本。</div></td></tr>".into(); }
    let body = format!(r#"
<div class="toolbar" style="margin-bottom:14px"><a class="btn primary" href="/upload">上传制品版本</a></div>
<div class="card"><h2>{REPO} · 版本列表</h2>
<table class="grid"><thead><tr><th>名称</th><th>大小</th><th>准入校验</th><th>索引状态</th><th>上传时间</th><th>操作</th></tr></thead>
<tbody>{rows}</tbody></table></div>
"#, rows = rows, REPO = REPO);
    layout("版本列表", &format!("<a href=\"/\">仓库</a><span class=\"sep\">/</span>{REPO}", REPO = REPO), &body)
}

fn page_upload() -> String {
    let body = r#"
<div class="card"><h2>上传制品版本</h2><div class="pad">
<form method="post" action="/upload" enctype="multipart/form-data">
  <div class="form-row"><label>制品包（.tar）</label>
    <div class="filebox"><button type="button" class="btn" onclick="pickFile()">选择文件</button>
    <span id="fname" class="hint">未选择文件</span>
    <input id="file" name="file" type="file" accept=".tar" style="display:none" onchange="fileChosen()"></div>
  </div>
  <p class="hint">入库流程：上传 → 准入校验（归档完整性与条目策略）→ 重建索引（登记条目并写入存储）→ 通过仓库地址下载。单包不超过 32 MB。</p>
  <button class="btn primary" type="submit">上传并校验</button>
</form></div></div>
"#;
    layout("上传制品版本", &format!("<a href=\"/\">仓库</a><span class=\"sep\">/</span><a href=\"/browse\">{REPO}</a><span class=\"sep\">/</span>上传", REPO = REPO), body)
}

fn entries_table(recs: &[EntryRec], show_link: bool) -> String {
    let mut rows = String::new();
    for r in recs {
        let link = if show_link && !r.link.is_empty() { format!(" → {}", esc(&r.link)) } else { String::new() };
        rows.push_str(&format!("<tr><td class=\"mono\">{}{}</td><td>{}</td><td>{}</td></tr>", esc(&r.name), link, r.kind, bytes_fmt(r.size)));
    }
    format!("<table class=\"grid\"><thead><tr><th>条目</th><th>类型</th><th>大小</th></tr></thead><tbody>{}</tbody></table>", rows)
}

fn page_admit(c: &Comp, recs: &[EntryRec]) -> String {
    let verdict = if c.admit_ok {
        "<div class=\"notice ok\">准入校验通过：归档完整，条目均为常规文件或目录，可确认入库并重建索引。</div>"
    } else {
        "<div class=\"notice err\">准入校验未通过：归档包含策略不允许的条目（仅允许常规文件与目录），无法入库。</div>"
    };
    let action = if c.admit_ok {
        format!("<form method=\"post\" action=\"/reindex?id={}\"><button class=\"btn primary\" type=\"submit\">确认入库并重建索引</button></form>", c.id)
    } else {
        "<button class=\"btn primary disabled\" disabled>确认入库并重建索引</button>".to_string()
    };
    let body = format!(r#"
<div class="card"><h2>准入校验报告 · {name}</h2><div class="pad">
<dl class="meta">
<dt>校验组件</dt><dd>{engine}</dd>
<dt>归档大小</dt><dd>{size}</dd>
<dt>准入策略</dt><dd>仅允许常规文件与目录</dd>
</dl>
{verdict}
{table}
<div style="margin-top:14px">{action} <a class="btn" href="/browse">返回列表</a></div>
</div></div>
"#, name = esc(&c.name), engine = GATE_ENGINE, size = bytes_fmt(c.size), verdict = verdict, table = entries_table(recs, true), action = action);
    layout("准入校验报告", &format!("<a href=\"/\">仓库</a><span class=\"sep\">/</span><a href=\"/browse\">{REPO}</a><span class=\"sep\">/</span>准入", REPO = REPO), &body)
}

fn save_entries(id: &str, file: &str, recs: &[EntryRec]) {
    let txt: String = recs.iter().map(|r| format!("{}\t{}\t{}\t{}\n", pct_encode(&r.kind), r.size, pct_encode(&r.name), pct_encode(&r.link))).collect();
    let _ = fs::write(comp_dir(id).join(file), txt);
}

fn load_entries(id: &str, file: &str) -> Vec<EntryRec> {
    let Ok(txt) = fs::read_to_string(comp_dir(id).join(file)) else { return vec![] };
    txt.lines().filter_map(|l| {
        let mut it = l.split('\t');
        Some(EntryRec { kind: pct_decode(it.next()?), size: it.next()?.parse().ok()?, name: pct_decode(it.next()?), link: pct_decode(it.next()?) })
    }).collect()
}

fn page_indexed(c: &Comp, recs: &[EntryRec]) -> String {
    let jobs = fs::read_to_string(comp_dir(&c.id).join("jobs.log")).unwrap_or_default();
    let mut job_rows = String::new();
    for line in jobs.lines() {
        let cols: Vec<&str> = line.split('\t').collect();
        if cols.len() >= 3 {
            job_rows.push_str(&format!("<tr><td>{}</td><td>{}</td><td>{}</td><td><span class=\"pill ok\">完成</span></td></tr>", esc(cols[0]), esc(cols[1]), esc(cols[2])));
        }
    }
    let body = format!(r#"
<div class="card"><h2>索引报告 · {name}</h2><div class="pad">
<dl class="meta">
<dt>索引组件</dt><dd>{engine}</dd>
<dt>登记条目</dt><dd>{n} 条</dd>
<dt>存储位置</dt><dd class="mono">/repository/{REPO}/&lt;条目路径&gt;</dd>
</dl>
<div class="notice ok">索引重建完成：条目已登记并写入存储，可通过索引搜索或仓库地址访问。</div>
{table}
<div style="margin-top:14px"><a class="btn" href="/browse">返回列表</a> <a class="btn" href="/search">索引搜索</a></div>
</div></div>
<div class="card"><h2>作业日志</h2>
<table class="grid"><thead><tr><th>时间</th><th>作业</th><th>结果</th><th>状态</th></tr></thead>
<tbody>{job_rows}</tbody></table></div>
"#, name = esc(&c.name), engine = INDEX_ENGINE, n = recs.len(), table = entries_table(recs, false), job_rows = job_rows, REPO = REPO);
    layout("索引报告", &format!("<a href=\"/\">仓库</a><span class=\"sep\">/</span><a href=\"/browse\">{REPO}</a><span class=\"sep\">/</span>索引", REPO = REPO), &body)
}

fn page_search(q: &str) -> String {
    let mut rows = String::new();
    let mut total = 0usize;
    if !q.is_empty() {
        for c in load_comps() {
            for r in load_entries(&c.id, "index.entries") {
                if r.name.contains(q) {
                    total += 1;
                    rows.push_str(&format!("<tr><td class=\"mono\">{}</td><td>{}</td><td>{}</td><td>{}</td><td><a href=\"/repository/{}/{}\">下载</a></td></tr>",
                        esc(&r.name), r.kind, bytes_fmt(r.size), esc(&c.name), REPO, pct_encode(&r.name)));
                }
            }
        }
    }
    let result = if q.is_empty() {
        "<div class=\"empty\">输入关键词检索已重建索引的条目。</div>".to_string()
    } else if total == 0 {
        format!("<div class=\"empty\">未找到与「{}」匹配的索引条目。</div>", esc(q))
    } else {
        format!("<p class=\"hint\">找到 {} 条匹配条目。</p><table class=\"grid\"><thead><tr><th>条目</th><th>类型</th><th>大小</th><th>所属版本</th><th>操作</th></tr></thead><tbody>{}</tbody></table>", total, rows)
    };
    let body = format!(r#"
<div class="card"><h2>索引搜索</h2><div class="pad">
<form method="get" action="/search" class="toolbar">
  <input class="search" style="position:static;width:320px" name="q" value="{q}" placeholder="条目路径关键词">
  <button class="btn primary" type="submit">搜索</button>
</form>
{result}
</div></div>
"#, q = esc(q), result = result);
    layout("索引搜索", "<a href=\"/\">仓库</a><span class=\"sep\">/</span>索引搜索", &body)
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
        ("GET", "/admit") => match req.query.get("id").and_then(|id| load_comp(id)) {
            Some(c) => Resp::html(200, page_admit(&c, &load_entries(&c.id, "admit.entries"))),
            None => err_page(404, "未找到版本", "该版本不存在或已被移除。"),
        },
        ("POST", "/reindex") => handle_reindex(req),
        ("GET", "/index") => match req.query.get("id").and_then(|id| load_comp(id)) {
            Some(c) => {
                if c.indexed { Resp::html(200, page_indexed(&c, &load_entries(&c.id, "index.entries"))) }
                else { err_page(409, "尚未重建索引", "该版本尚未执行索引重建作业。") }
            }
            None => err_page(404, "未找到版本", "该版本不存在或已被移除。"),
        },
        ("GET", "/search") => Resp::html(200, page_search(req.query.get("q").cloned().unwrap_or_default().as_str())),
        ("GET", p) if p.starts_with("/repository/") => handle_download(p),
        ("GET", "/_shell/ingot.css") => serve_static("ingot.css", "text/css"),
        ("GET", "/_shell/ingot.js") => serve_static("ingot.js", "text/javascript"),
        ("GET", _) => err_page(404, "页面不存在", "请求的地址不存在。"),
        _ => err_page(405, "方法不允许", "该接口不支持此请求方法。"),
    }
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
    let (ok, recs) = admit_check(&archive_path(&id));
    let c = Comp { id: id.clone(), name: filename, size: content.len() as u64, time: now_stamp(), admit_ok: ok, indexed: false };
    save_meta(&c);
    save_entries(&id, "admit.entries", &recs);
    Resp::redirect(&format!("/admit?id={}", id))
}

fn handle_reindex(req: &Req) -> Resp {
    let Some(id) = req.query.get("id") else { return err_page(400, "参数缺失", "缺少版本标识。"); };
    let Some(mut c) = load_comp(id) else { return err_page(404, "未找到版本", "该版本不存在或已被移除。"); };
    if !c.admit_ok {
        return err_page(409, "无法入库", "该版本准入校验未通过，已禁止入库。请修正归档后重新上传。");
    }
    match rebuild_index(&archive_path(&c.id)) {
        Ok(recs) => {
            save_entries(&c.id, "index.entries", &recs);
            let line = format!("{}\t重建索引\t登记条目 {} 条\n", now_stamp(), recs.len());
            let _ = fs::OpenOptions::new().create(true).append(true).open(comp_dir(&c.id).join("jobs.log")).map(|mut f| f.write_all(line.as_bytes()));
            c.indexed = true;
            save_meta(&c);
            Resp::redirect(&format!("/index?id={}", c.id))
        }
        Err(e) => err_page(500, "索引重建失败", &format!("索引组件报告错误：{}", esc(&e))),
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
