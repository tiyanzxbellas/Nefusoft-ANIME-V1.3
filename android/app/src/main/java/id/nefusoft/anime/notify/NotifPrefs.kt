package id.nefusoft.anime.notify

import android.content.Context

/** Pengaturan notifikasi + penyimpanan "sudah pernah dilihat" per kategori. */
object NotifPrefs {
    const val ANIME = "anime"; const val MANGA = "manga"; const val DONGHUA = "donghua"
    const val APP = "app" // pembaruan versi aplikasi (tidak termasuk CATEGORIES: diperiksa terpisah)
    val CATEGORIES = listOf(ANIME, MANGA, DONGHUA)
    private fun p(c: Context) = c.getSharedPreferences("nefusoft_notif", Context.MODE_PRIVATE)

    fun enabled(c: Context, cat: String) = p(c).getBoolean("on_$cat", true)
    fun setEnabled(c: Context, cat: String, v: Boolean) = p(c).edit().putBoolean("on_$cat", v).apply()

    fun setStatus(c: Context, cat: String, text: String) = p(c).edit().putString("status_$cat", text).apply()
    fun status(c: Context, cat: String): String = p(c).getString("status_$cat", "Belum pernah dicek") ?: ""
    fun lastCheck(c: Context): Long = p(c).getLong("last_check", 0L)
    fun setLastCheck(c: Context) = p(c).edit().putLong("last_check", System.currentTimeMillis()).apply()

    fun seen(c: Context, cat: String): Set<String> = p(c).getStringSet("seen_$cat", emptySet()) ?: emptySet()
    fun saveSeen(c: Context, cat: String, keys: Set<String>) =
        p(c).edit().putStringSet("seen_$cat", keys.toList().takeLast(2000).toSet()).apply()
    fun baselineDone(c: Context, cat: String) = p(c).getBoolean("base_$cat", false)
    fun setBaselineDone(c: Context, cat: String) = p(c).edit().putBoolean("base_$cat", true).apply()
}
