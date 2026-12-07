package id.nefusoft.anime.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Favorit & riwayat lokal. Nama field sama dengan versi web (siap disinkronkan ke Supabase). */
object Store {
    private fun sp(c: Context) = c.getSharedPreferences("nefusoft_store", Context.MODE_PRIVATE)
    private fun read(c: Context, key: String): List<JSONObject> {
        val a = runCatching { JSONArray(sp(c).getString(key, "[]")) }.getOrDefault(JSONArray())
        return (0 until a.length()).map { a.getJSONObject(it) }
    }
    private fun write(c: Context, key: String, list: List<JSONObject>) =
        sp(c).edit().putString(key, JSONArray(list).toString()).apply()

    // ---- Favorit ----
    fun favorites(c: Context): List<JSONObject> = read(c, "favorites").sortedByDescending { it.optString("added_at") }
    fun isFavorite(c: Context, id: String) = read(c, "favorites").any { it.optString("anime_id") == id }
    fun toggleFavorite(c: Context, a: Anime): Boolean {
        val list = read(c, "favorites").toMutableList()
        val idx = list.indexOfFirst { it.optString("anime_id") == a.id }
        if (idx >= 0) { list.removeAt(idx); write(c, "favorites", list); return false }
        list += JSONObject().put("anime_id", a.id).put("anime_slug", id.nefusoft.anime.NativeBridge.slug(a.title))
            .put("anime_title", a.title).put("anime_image", a.poster).put("type", a.type).put("status", a.status)
            .put("added_at", java.time.Instant.now().toString())
        write(c, "favorites", list); return true
    }
    fun removeFavorite(c: Context, id: String) = write(c, "favorites", read(c, "favorites").filter { it.optString("anime_id") != id })

    // ---- Riwayat ----
    fun history(c: Context): List<JSONObject> = read(c, "history").sortedByDescending { it.optString("updated_at") }
    fun historyFor(c: Context, animeId: String) = history(c).firstOrNull { it.optString("anime_id") == animeId }
    fun saveHistory(c: Context, a: Anime, epId: String, epIndex: String, current: Double, duration: Double) {
        val list = read(c, "history").filterNot { it.optString("anime_id") == a.id && it.optString("episode_index") == epIndex }.toMutableList()
        list += JSONObject().put("anime_id", a.id).put("anime_slug", id.nefusoft.anime.NativeBridge.slug(a.title))
            .put("anime_title", a.title).put("anime_image", a.poster).put("episode_index", epIndex).put("episode_id", epId)
            .put("current_time", current).put("duration", duration).put("updated_at", java.time.Instant.now().toString())
        write(c, "history", list)
    }
    fun removeAnimeHistory(c: Context, animeId: String) = write(c, "history", read(c, "history").filter { it.optString("anime_id") != animeId })
    fun watchedEpisodeCount(c: Context) = read(c, "history").size
}
