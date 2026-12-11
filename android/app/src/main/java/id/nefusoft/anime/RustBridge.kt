package id.nefusoft.anime

/** Jembatan Kotlin -> Rust (JNI). Kalau pustaka Rust gagal dimuat, otomatis pakai cadangan Kotlin. */
object RustBridge {
    private val loaded = runCatching { System.loadLibrary("nefusoft_rs") }.isSuccess

    // Catatan: sengaja public (bukan internal) agar nama fungsi JNI tidak diubah kompilator.
    @JvmStatic external fun nSize(bytes: Long): String
    @JvmStatic external fun nClock(seconds: Double): String

    fun size(bytes: Long): String =
        (if (loaded) runCatching { nSize(bytes) }.getOrNull() else null) ?: fallbackSize(bytes)

    fun clock(seconds: Double): String =
        (if (loaded) runCatching { nClock(seconds) }.getOrNull() else null) ?: fallbackClock(seconds)

    private fun fallbackSize(b: Long): String = when {
        b >= 1_000_000_000 -> "%.2f GB".format(b / 1e9)
        b >= 1_000_000 -> "%.1f MB".format(b / 1e6)
        else -> "%d KB".format(b / 1000)
    }

    private fun fallbackClock(sec: Double): String {
        val t = sec.toLong().coerceAtLeast(0); val h = t / 3600; val m = (t % 3600) / 60; val s = t % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }
}
