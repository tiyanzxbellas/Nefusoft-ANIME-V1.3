package id.nefusoft.anime.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

data class MangaItem(val slug: String, val title: String, val img: String, val type: String, val score: String, val status: String, val chapter: String)
data class MangaChapter(val id: String, val label: String)
data class MangaDetail(
    val title: String, val cover: String, val type: String, val status: String, val score: String,
    val author: String, val released: String, val synopsis: String, val genres: List<String>, val chapters: List<MangaChapter>,
)

/** Sumber: komikindo.ch (sama dengan Manga.jsx). */
object MangaApi {
    private const val BASE = "https://komikindo.ch/wp-json/apk"
    private const val WORKER = "https://cf.tiyanstores.workers.dev/?url="

    fun idFromUrl(url: String) = Regex("[?&]id=([^&]+)").find(url)?.groupValues?.get(1) ?: ""

    // direct dulu, proxy hanya fallback (sama seperti mangaFetch di web)
    private suspend fun fetch(url: String): String = withContext(Dispatchers.IO) {
        var last: Throwable? = null
        for (u in listOf(url, "https://api.allorigins.win/raw?url=" + URLEncoder.encode(url, "UTF-8"))) {
            try {
                Api.http.newCall(Request.Builder().url(u).build()).execute().use { if (it.isSuccessful) return@withContext it.body?.string() ?: "" }
            } catch (e: Throwable) { last = e }
        }
        throw last ?: IllegalStateException("Gagal memuat")
    }

    private fun parse(arr: JSONArray) = (0 until arr.length()).map { arr.getJSONObject(it) }.map {
        MangaItem(idFromUrl(it.optString("url")), it.optString("title"), it.optString("img"), it.optString("type").ifEmpty { "Manga" },
            it.optString("score"), it.optString("status"), it.optString("chapter").ifEmpty { it.optJSONObject("data")?.optString("chapter") ?: "" })
    }.filter { it.slug.isNotEmpty() }

    suspend fun list(path: String): List<MangaItem> = runCatching { parse(JSONArray(fetch("$BASE$path"))) }.getOrDefault(emptyList())
    suspend fun search(q: String, page: Int) = list("/v2/search?s=${URLEncoder.encode(q, "UTF-8")}&paged=$page")
    suspend fun filter(genre: String, type: String, page: Int): List<MangaItem> {
        var p = "/v2/filter?paged=$page"
        if (genre.isNotEmpty()) p += "&genre=${genre.lowercase()}"
        if (type.isNotEmpty()) p += "&type=$type"
        return list(p)
    }

    suspend fun detail(slug: String): MangaDetail? = runCatching {
        val o = JSONArray(fetch("$BASE/v2/manga/$slug")).getJSONObject(0)
        val author = o.optJSONArray("author")?.let { a -> (0 until a.length()).joinToString(", ") { a.getJSONObject(it).optString("name") } } ?: o.optString("author")
        val genres = o.optJSONArray("genre")?.let { a -> (0 until a.length()).map { a.getJSONObject(it).optString("name") } } ?: emptyList()
        val chapters = o.optJSONArray("data")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) }
            .map { MangaChapter(idFromUrl(it.optString("url")), it.optString("chapter")) }.filter { it.id.isNotEmpty() } } ?: emptyList()
        MangaDetail(o.optString("title"), o.optString("cover").ifEmpty { o.optString("img") }, o.optString("type").ifEmpty { "Manga" },
            o.optString("status").ifEmpty { "Ongoing" }, o.optString("score"), author, o.optString("released"), o.optString("synopsis"), genres, chapters)
    }.getOrNull()

    suspend fun chapterImages(id: String): List<String> = runCatching {
        val a = JSONObject(fetch("$BASE/v2/chapter/$id")).optJSONArray("image") ?: JSONArray()
        (0 until a.length()).map { a.getString(it) }
    }.getOrDefault(emptyList())
}
