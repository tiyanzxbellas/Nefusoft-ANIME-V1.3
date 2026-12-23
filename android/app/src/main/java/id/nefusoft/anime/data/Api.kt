package id.nefusoft.anime.data

import id.nefusoft.anime.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

data class Anime(
    val id: String, val title: String, val poster: String, val cover: String,
    val status: String, val type: String, val synopsis: String = "", val genre: String = "", val time: String = "",
    val synonyms: String = "", val airedStart: String = "", val favorites: String = "", val studio: String = "", val year: String = "", val day: String = "", val keyTime: String = "",
)
data class Episode(val id: String, val index: String)
data class Server(val link: String, val quality: String, val type: String)
data class Detail(val anime: Anime, val episodes: List<Episode>)

object Api {
    val http: OkHttpClient = OkHttpClient()
    private val base get() = BuildConfig.API_BASE

    suspend fun get(path: String): JSONObject = withContext(Dispatchers.IO) {
        http.newCall(Request.Builder().url("$base$path").build()).execute().use {
            JSONObject(it.body?.string() ?: "{}")
        }
    }

    private fun JSONObject.toAnime() = Anime(
        id = optString("id"), title = optString("title"),
        poster = optString("image_poster").ifEmpty { optString("image_cover") },
        cover = optString("image_cover").ifEmpty { optString("image_poster") },
        status = optString("status"), type = optString("type"),
        synopsis = optString("synopsis"), genre = optString("genre"), time = optString("time"),
        synonyms = optString("synonyms"), airedStart = optString("aired_start"), keyTime = optString("key_time"), favorites = optString("favorites"),
        studio = optString("studio"), year = optString("year"), day = optString("day"),
    )
    private fun JSONArray?.toAnimeList(): List<Anime> =
        if (this == null) emptyList() else (0 until length()).map { getJSONObject(it).toAnime() }

    suspend fun schedule(): Map<String, List<Anime>> {
        val d = get("/schedule").optJSONObject("data") ?: return emptyMap()
        return d.keys().asSequence().associateWith { d.optJSONArray(it).toAnimeList() }
    }
    suspend fun genres(): List<Pair<String, String>> {
        val a = get("/genre").optJSONArray("data") ?: return emptyList()
        return (0 until a.length()).map { a.getJSONObject(it) }.map {
            it.optString("id") to it.optString("name").ifEmpty { it.optString("title") }
        }
    }
    suspend fun byGenres(ids: List<String>, page: Int = 0) =
        get("/genre?" + ids.joinToString("&") { "id=$it" } + "&page=$page").optJSONArray("data").toAnimeList()

    suspend fun ongoing(page: Int = 0) = get("/ongoing?page=$page").optJSONArray("data").toAnimeList()
    suspend fun popular(page: Int = 0) = get("/popular?page=$page").optJSONArray("data").toAnimeList()
    suspend fun search(q: String, page: Int = 0) =
        get("/search?q=${URLEncoder.encode(q, "UTF-8")}&page=$page").optJSONArray("data").toAnimeList()

    suspend fun detail(id: String): Detail? {
        val d = get("/detail?id=$id").optJSONObject("data") ?: return null
        val eps = d.optJSONArray("episode_list")?.let { a ->
            (0 until a.length()).map { val o = a.getJSONObject(it); Episode(o.optString("id"), o.optString("index")) }
        } ?: emptyList()
        return Detail(d.toAnime(), eps)
    }

    /** Pilihan server sama seperti Watch.jsx: .mp4 direct -> direct lain -> semua. */
    suspend fun servers(episodeId: String): List<Server> {
        val arr = get("/episode?id=$episodeId").optJSONObject("data")?.optJSONArray("server") ?: return emptyList()
        val all = (0 until arr.length()).map { arr.getJSONObject(it) }
            .map { Server(it.optString("link"), it.optString("quality"), it.optString("type")) }
            .filter { it.link.isNotEmpty() }
        val mp4 = all.filter { it.type == "direct" && !it.link.contains("embed=true") && it.link.substringBefore("?").endsWith(".mp4") }
        return mp4.ifEmpty { all.filter { it.type == "direct" } }.ifEmpty { all }
    }
}
