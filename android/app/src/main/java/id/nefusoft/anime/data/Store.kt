package id.nefusoft.anime.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Favorit & riwayat lokal (+ backup/restore file JSON). */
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
            .put("anime_title", a.title).put("anime_image", a.poster).put("anime_cover", a.cover).put("episode_index", epIndex).put("episode_id", epId)
            .put("current_time", current).put("duration", duration).put("updated_at", java.time.Instant.now().toString())
        write(c, "history", list)
    }
    fun removeAnimeHistory(c: Context, animeId: String) = write(c, "history", read(c, "history").filter { it.optString("anime_id") != animeId })
    fun watchedEpisodeCount(c: Context) = read(c, "history").size

    // ---- Backup / restore (file JSON) ----
    fun exportAll(c: Context): String = JSONObject()
        .put("app", "nefusoft-anime").put("version", 1).put("exported_at", java.time.Instant.now().toString())
        .put("favorites", JSONArray(read(c, "favorites"))).put("history", JSONArray(read(c, "history"))).toString(2)

    /** Gabungkan (merge) isi backup ke data sekarang. Return (favorit baru, riwayat baru/lebih baru). */
    fun importAll(c: Context, text: String): Pair<Int, Int> {
        val root = JSONObject(text)
        require(root.optString("app") == "nefusoft-anime") { "File bukan backup NefuSoft" }
        fun arr(k: String) = root.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } } ?: emptyList()
        val favs = read(c, "favorites").toMutableList(); var addedF = 0
        arr("favorites").forEach { f -> if (favs.none { it.optString("anime_id") == f.optString("anime_id") }) { favs += f; addedF++ } }
        write(c, "favorites", favs)
        val hist = read(c, "history").toMutableList(); var addedH = 0
        arr("history").forEach { h ->
            val i = hist.indexOfFirst { it.optString("anime_id") == h.optString("anime_id") && it.optString("episode_index") == h.optString("episode_index") }
            if (i < 0) { hist += h; addedH++ }
            else if (h.optString("updated_at") > hist[i].optString("updated_at")) { hist[i] = h; addedH++ }
        }
        write(c, "history", hist)
        return addedF to addedH
    }
}
