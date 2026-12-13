// 维护工具：用修复版解析器（tokio-tar 0.5.6）列出归档条目，供版本对照
use std::path::Path;
use tokio_stream::StreamExt;

fn main() {
    let f = std::env::args().nth(1).unwrap_or_else(|| { eprintln!("usage: ingot-refcheck <archive>"); std::process::exit(2); });
    let rt = tokio::runtime::Builder::new_current_thread().enable_all().build().unwrap();
    let r: Result<(), String> = rt.block_on(async {
        let file = tokio::fs::File::open(Path::new(&f)).await.map_err(|e| e.to_string())?;
        let mut ar = tokio_tar_ref::Archive::new(file);
        let mut entries = ar.entries().map_err(|e| e.to_string())?;
        while let Some(item) = entries.next().await {
            let entry = item.map_err(|e| e.to_string())?;
            let h = entry.header();
            let name = String::from_utf8_lossy(&h.path_bytes()).into_owned();
            let ty = if h.entry_type() == tokio_tar_ref::EntryType::Symlink { "symlink" } else if h.entry_type() == tokio_tar_ref::EntryType::Directory { "dir" } else { "file" };
            println!("{}\t{}\t{}", ty, h.entry_size().unwrap_or(0), name);
        }
        Ok(())
    });
    if let Err(e) = r { eprintln!("refcheck error: {}", e); std::process::exit(1); }
}
