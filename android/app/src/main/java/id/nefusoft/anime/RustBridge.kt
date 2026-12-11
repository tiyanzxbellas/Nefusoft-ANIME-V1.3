package id.nefusoft.anime

/** Jembatan Kotlin -> Rust (libnefusoft_rust.so). Kalau library tidak ada, otomatis pakai versi Kotlin (tidak crash). */
object RustBridge {
    private val loaded: Boolean = runCatching { System.loadLibrary("nefusoft_rust") }.isSuccess

    @JvmStatic external fun nativeSafeFileName(input: String): String
    @JvmStatic external fun nativeHumanSize(bytes: Long): String

    fun safeFileName(input: String): String {
        if (loaded) runCatching { return nativeSafeFileName(input) }
        return input.replace(Regex("[\\\\/:*?\"<>|]"), " ").trim().ifEmpty { "NefuSoft" }
    }

    fun humanSize(bytes: Long): String {
        if (loaded) runCatching { return nativeHumanSize(bytes) }
        return when {
            bytes >= 1_000_000_000 -> "%.2f GB".format(bytes / 1e9)
            bytes >= 1_000_000 -> "%.1f MB".format(bytes / 1e6)
            else -> "%d KB".format(bytes / 1000)
        }
    }
}
