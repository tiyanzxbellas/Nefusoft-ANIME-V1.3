package id.nefusoft.anime.download

import android.content.Context
import androidx.work.*
import id.nefusoft.anime.NativeBridge
import id.nefusoft.anime.data.Anime
import id.nefusoft.anime.data.Server
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class DownloadItem(
    val id: String, val animeId: String, val epId: String, val title: String, val ep: String, val quality: String, val poster: String,
    val url: String, val file: String, val status: String, val bytes: Long, val total: Long, val createdAt: Long,
    val duration: Long = 0L, // durasi video (ms), dibaca dari file setelah selesai diunduh
)

/** Unduhan DI DALAM aplikasi: file disimpan di penyimpanan privat aplikasi (tidak muncul di galeri/file manager), bisa ditonton offline. */
object Downloads {
    const val DOWNLOADING = "downloading"; const val DONE = "done"; const val FAILED = "failed"
    private fun sp(c: Context) = c.getSharedPreferences("nefusoft_downloads", Context.MODE_PRIVATE)

    private fun toJson(i: DownloadItem) = JSONObject().put("id", i.id).put("animeId", i.animeId).put("epId", i.epId).put("title", i.title).put("ep", i.ep)
        .put("quality", i.quality).put("poster", i.poster).put("url", i.url).put("file", i.file).put("status", i.status)
        .put("bytes", i.bytes).put("total", i.total).put("createdAt", i.createdAt).put("duration", i.duration)
    private fun fromJson(o: JSONObject) = DownloadItem(o.optString("id"), o.optString("animeId"), o.optString("epId"), o.optString("title"), o.optString("ep"),
        o.optString("quality"), o.optString("poster"), o.optString("url"), o.optString("file"), o.optString("status"),
        o.optLong("bytes"), o.optLong("total", -1), o.optLong("createdAt"), o.optLong("duration"))

    @Synchronized fun list(c: Context): List<DownloadItem> {
        val a = runCatching { JSONArray(sp(c).getString("items", "[]")) }.getOrDefault(JSONArray())
        return (0 until a.length()).map { fromJson(a.getJSONObject(it)) }.sortedByDescending { it.createdAt }
    }
    @Synchronized fun get(c: Context, id: String) = list(c).firstOrNull { it.id == id }
    @Synchronized fun save(c: Context, item: DownloadItem) {
        val all = list(c).filter { it.id != item.id } + item
        sp(c).edit().putString("items", JSONArray(all.map { toJson(it) }).toString()).apply()
    }
    @Synchronized fun update(c: Context, id: String, f: (DownloadItem) -> DownloadItem) { get(c, id)?.let { save(c, f(it)) } }

    /** Baca durasi video (ms) langsung dari file. */
    fun readDuration(path: String): Long = runCatching {
        val r = android.media.MediaMetadataRetriever()
        try { r.setDataSource(path); r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0L } finally { r.release() }
    }.getOrDefault(0L)

    fun dir(c: Context) = File(c.filesDir, "downloads").apply { mkdirs() }

    /** Return pesan untuk ditampilkan ke pengguna. */
    fun enqueue(c: Context, a: Anime, epId: String, epNum: String, s: Server): String {
        if (!(s.type == "direct" && !s.link.contains("embed=true"))) return "Server embed tidak bisa diunduh ke aplikasi. Pilih resolusi lain."
        val id = "${a.id}_${epNum}_${s.quality}".replace(Regex("[^A-Za-z0-9_.-]"), "_")
        val existing = get(c, id)
        if (existing?.status == DONE && File(existing.file).exists()) return "Sudah ada di Unduhan aplikasi"
        if (existing?.status == DOWNLOADING) return "Sedang diunduh…"
        val item = DownloadItem(id, a.id, epId, a.title, epNum, s.quality, a.poster, s.link, File(dir(c), "$id.mp4").absolutePath,
            DOWNLOADING, existing?.bytes ?: 0L, existing?.total ?: -1L, System.currentTimeMillis())
        save(c, item)
        start(c, id)
        return "Mengunduh ${s.quality} ke aplikasi…"
    }

    fun start(c: Context, id: String) {
        val req = OneTimeWorkRequestBuilder<DownloadWorker>().setInputData(workDataOf("id" to id))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
        WorkManager.getInstance(c).enqueueUniqueWork("dl_$id", ExistingWorkPolicy.REPLACE, req)
    }

    fun retry(c: Context, id: String) { update(c, id) { it.copy(status = DOWNLOADING) }; start(c, id) }

    fun remove(c: Context, id: String) {
        WorkManager.getInstance(c).cancelUniqueWork("dl_$id")
        get(c, id)?.let { File(it.file).delete() }
        sp(c).edit().putString("items", JSONArray(list(c).filter { it.id != id }.map { toJson(it) }).toString()).apply()
    }
}
