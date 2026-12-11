//! Modul Rust NefuSoft: pemformat teks cepat yang dipanggil dari Kotlin lewat JNI.
use jni::objects::JClass;
use jni::sys::{jdouble, jlong, jstring};
use jni::JNIEnv;

/// 74100000 -> "74,1 MB" (koma desimal, sesuai tampilan Indonesia).
fn size_text(bytes: i64) -> String {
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

/// 1540.0 -> "25:40", 3725.0 -> "1:02:05".
fn clock_text(seconds: f64) -> String {
    let t = if seconds.is_finite() { seconds.max(0.0) as i64 } else { 0 };
    let (h, m, s) = (t / 3600, (t % 3600) / 60, t % 60);
    if h > 0 {
        format!("{}:{:02}:{:02}", h, m, s)
    } else {
        format!("{:02}:{:02}", m, s)
    }
}

fn to_jstring(env: &mut JNIEnv, s: String) -> jstring {
    match env.new_string(s) {
        Ok(js) => js.into_raw(),
        Err(_) => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_id_nefusoft_anime_RustBridge_nSize<'local>(mut env: JNIEnv<'local>, _class: JClass<'local>, bytes: jlong) -> jstring {
    to_jstring(&mut env, size_text(bytes))
}

#[no_mangle]
pub extern "system" fn Java_id_nefusoft_anime_RustBridge_nClock<'local>(mut env: JNIEnv<'local>, _class: JClass<'local>, seconds: jdouble) -> jstring {
    to_jstring(&mut env, clock_text(seconds))
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn formats() {
        assert_eq!(size_text(74_100_000), "74,1 MB");
        assert_eq!(size_text(1_500_000_000), "1,50 GB");
        assert_eq!(size_text(2_000), "2 KB");
        assert_eq!(clock_text(1540.0), "25:40");
        assert_eq!(clock_text(3725.0), "1:02:05");
        assert_eq!(clock_text(-5.0), "00:00");
    }
}
