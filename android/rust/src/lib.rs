//! Modul Rust NefuSoft (dipanggil dari Kotlin lewat JNI: RustBridge.kt).
//! - safe_file_name : membuat nama file aman untuk unduhan (membuang karakter terlarang, merapikan spasi, membatasi panjang)
//! - human_size     : mengubah byte menjadi teks "74,1 MB" (format Indonesia)

use jni::objects::{JClass, JString};
use jni::sys::{jlong, jstring};
use jni::JNIEnv;

pub fn safe_file_name(input: &str) -> String {
    let cleaned: String = input
        .chars()
        .map(|c| match c {
            '\\' | '/' | ':' | '*' | '?' | '"' | '<' | '>' | '|' => ' ',
            c if c.is_control() => ' ',
            c => c,
        })
        .collect();
    let collapsed = cleaned.split_whitespace().collect::<Vec<_>>().join(" ");
    let trimmed = collapsed.trim_matches('.').trim();
    let mut out: String = trimmed.chars().take(120).collect();
    out = out.trim().to_string();
    if out.is_empty() {
        out = "NefuSoft".to_string();
    }
    out
}

pub fn human_size(bytes: i64) -> String {
    let b = bytes.max(0) as f64;
    let s = if b >= 1e9 {
        format!("{:.2} GB", b / 1e9)
    } else if b >= 1e6 {
        format!("{:.1} MB", b / 1e6)
    } else {
        format!("{} KB", (b / 1e3) as i64)
    };
    s.replace('.', ",")
}

#[no_mangle]
pub extern "system" fn Java_id_nefusoft_anime_RustBridge_nativeSafeFileName<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    input: JString<'local>,
) -> jstring {
    let s: String = match env.get_string(&input) {
        Ok(j) => j.into(),
        Err(_) => return std::ptr::null_mut(),
    };
    match env.new_string(safe_file_name(&s)) {
        Ok(o) => o.into_raw(),
        Err(_) => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_id_nefusoft_anime_RustBridge_nativeHumanSize<'local>(
    env: JNIEnv<'local>,
    _class: JClass<'local>,
    bytes: jlong,
) -> jstring {
    match env.new_string(human_size(bytes)) {
        Ok(o) => o.into_raw(),
        Err(_) => std::ptr::null_mut(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn nama_file_dibersihkan() {
        assert_eq!(safe_file_name("Judul: Anime? / Ep*1 <720p>"), "Judul Anime Ep 1 720p");
        assert_eq!(safe_file_name("   ...   "), "NefuSoft");
        assert_eq!(safe_file_name("A  B\tC"), "A B C");
        assert_eq!(safe_file_name(&"x".repeat(300)).chars().count(), 120);
    }

    #[test]
    fn ukuran_terbaca() {
        assert_eq!(human_size(74_100_000), "74,1 MB");
        assert_eq!(human_size(2_500_000_000), "2,50 GB");
        assert_eq!(human_size(512_000), "512 KB");
        assert_eq!(human_size(-5), "0 KB");
    }
}
