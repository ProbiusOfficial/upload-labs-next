// Ingot Repo 准入校验组件：读取归档并输出条目清单（tar-rs 0.4.45 语义）
// 输出：首行 OK / REJECT；随后每条目一行：kind\tsize\tname\tlink（name/link 百分号编码）
use std::fs;

fn pct_encode(s: &str) -> String {
    let mut out = String::new();
    for b in s.as_bytes() {
        if b.is_ascii_alphanumeric() || b"-._/".contains(b) { out.push(*b as char) } else { out.push_str(&format!("%{:02X}", b)) }
    }
    out
}

fn main() {
    let f = std::env::args().nth(1).unwrap_or_else(|| { eprintln!("usage: ingot-gate <archive>"); std::process::exit(2); });
    let f = match fs::File::open(&f) { Ok(f) => f, Err(e) => { eprintln!("open: {}", e); std::process::exit(2); } };
    let mut ar = tar_gate::Archive::new(f);
    let entries = match ar.entries() { Ok(e) => e, Err(e) => { eprintln!("entries: {}", e); std::process::exit(2); } };
    let mut ok = true;
    let mut n = 0usize;
    let mut lines = String::new();
    for item in entries {
        let entry = match item { Ok(e) => e, Err(_) => { ok = false; continue; } };
        let h = entry.header();
        let ty = h.entry_type();
        let name = String::from_utf8_lossy(&entry.path_bytes()).into_owned();
        let size = h.entry_size().unwrap_or(0);
        let (kind, link, allowed) = if ty == tar_gate::EntryType::Symlink {
            ("符号链接", String::from_utf8_lossy(&h.link_name_bytes().unwrap_or_default()).into_owned(), false)
        } else if ty == tar_gate::EntryType::Link {
            ("硬链接", String::from_utf8_lossy(&h.link_name_bytes().unwrap_or_default()).into_owned(), false)
        } else if ty == tar_gate::EntryType::Directory {
            ("目录", String::new(), true)
        } else if ty.is_file() {
            ("常规文件", String::new(), true)
        } else {
            ("其他", String::new(), false)
        };
        if !allowed { ok = false; }
        n += 1;
        lines.push_str(&format!("{}\t{}\t{}\t{}\n", kind, size, pct_encode(&name), pct_encode(&link)));
    }
    if n == 0 { ok = false; }
    println!("{}", if ok { "OK" } else { "REJECT" });
    print!("{}", lines);
}
