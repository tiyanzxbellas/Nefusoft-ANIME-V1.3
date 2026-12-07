package id.nefusoft.anime.notify

import android.content.Context
import id.nefusoft.anime.data.Api
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URLEncoder
import java.util.Calendar

/**
 * Cek data baru dari API yang sama dengan versi web.
 * Pengecekan pertama tiap kategori hanya menyimpan data (baseline), tidak mengirim notifikasi,
 * supaya tidak membanjiri HP dengan puluhan notifikasi lama.
 */
object UpdateChecker {
    private val DAYS = listOf("MINGGU", "SENIN", "SELASA", "RABU", "KAMIS", "JUMAT", "SABTU")
    private const val MANGA_API = "https://komikindo.ch/wp-json/apk/v2/latest/1"
    private const val DONGHUA_URL = "https://anichin.moe/ongoing/"
    private const val UA = "Mozilla/5.0 (Linux; Android 13; SM-A035F) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

    suspend fun check(ctx: Context): List<Update> {
        val all = mutableListOf<Update>()
        for (cat in NotifPrefs.CATEGORIES) {
            if (!NotifPrefs.enabled(ctx, cat)) continue
            val found = runCatching {
                when (cat) {
                    NotifPrefs.ANIME -> anime(ctx)
                    NotifPrefs.MANGA -> manga(ctx)
                    else -> donghua(ctx)
                }
            }.getOrNull() ?: continue // gagal jaringan: jangan tandai baseline, coba lagi nanti
            all += found
        }
        return all
    }

    /** Pola umum: bandingkan kunci unik dengan yang pernah dilihat. */
    private fun diff(ctx: Context, cat: String, items: List<Pair<String, Update>>): List<Update> {
        if (items.isEmpty()) return emptyList()
        val seen = NotifPrefs.seen(ctx, cat)
        val first = !NotifPrefs.baselineDone(ctx, cat)
        val fresh = items.filter { it.first !in seen }.map { it.second }
        NotifPrefs.saveSeen(ctx, cat, seen + items.map { it.first })
        NotifPrefs.setBaselineDone(ctx, cat)
        return if (first) emptyList() else fresh
    }

    // ANIME: episode terbaru per judul (sama seperti halaman Jadwal di web: episode_list[0]).
    private suspend fun anime(ctx: Context): List<Update> {
        val first = !NotifPrefs.baselineDone(ctx, NotifPrefs.ANIME)
        val today = DAYS[Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - 1]
        val targets = mutableListOf<Pair<String, String>>() // id to title
        val sched = Api.get("/schedule").optJSONObject("data")?.optJSONArray(today)
        sched?.let { for (i in 0 until it.length()) {
            val o = it.getJSONObject(i)
            if (o.optString("status") == "ONGOING") targets += o.optString("id") to o.optString("title")
        } }
        if (first) { // baseline: catat episode terakhir semua judul ongoing halaman pertama
            Api.get("/ongoing?page=0").optJSONArray("data")?.let { for (i in 0 until minOf(it.length(), 40)) {
                val o = it.getJSONObject(i); targets += o.optString("id") to o.optString("title")
            } }
        }
        val items = mutableListOf<Pair<String, Update>>()
        for ((id, title) in targets.distinctBy { it.first }.take(60)) {
            val ep = runCatching { Api.detail(id)?.episodes?.firstOrNull()?.index }.getOrNull() ?: continue
            if (ep.isEmpty()) continue
            items += "$id|$ep" to Update(NotifPrefs.ANIME, title, "Episode $ep sudah rilis", id)
        }
        // Notifikasi hanya untuk judul yang sudah dikenal dan episodenya berubah.
        val seen = NotifPrefs.seen(ctx, NotifPrefs.ANIME)
        val knownIds = seen.map { it.substringBefore("|") }.toSet()
        val fresh = if (first) emptyList() else
            items.filter { it.first !in seen && it.first.substringBefore("|") in knownIds }.map { it.second }
        NotifPrefs.saveSeen(ctx, NotifPrefs.ANIME, seen + items.map { it.first })
        NotifPrefs.setBaselineDone(ctx, NotifPrefs.ANIME)
        return fresh
    }

    // MANGA: chapter terbaru dari API komikindo.
    private suspend fun manga(ctx: Context): List<Update> {
        val arr = withContext(Dispatchers.IO) {
            Api.http.newCall(Request.Builder().url(MANGA_API).build()).execute().use { JSONArray(it.body?.string() ?: "[]") }
        }
        val items = (0 until arr.length()).map { arr.getJSONObject(it) }.mapNotNull { o ->
            val url = o.optString("url"); if (url.isEmpty()) return@mapNotNull null
            val ch = o.optString("chapter").ifEmpty { o.optJSONObject("data")?.optString("chapter") ?: "" }
            "$url|$ch" to Update(NotifPrefs.MANGA, o.optString("title"), if (ch.isEmpty()) "Pembaruan baru" else "Chapter terbaru: $ch")
        }
        return diff(ctx, NotifPrefs.MANGA, items)
    }

    // DONGHUA: scrape daftar /ongoing/ anichin (selector sama dengan Donghua.jsx).
    private suspend fun donghua(ctx: Context): List<Update> {
        val html = fetchHtml(DONGHUA_URL)
        val doc = Jsoup.parse(html, "https://anichin.moe")
        val sel = "article.bs, .listupd .bs, .bixbox .bs, .bsx"
        val items = doc.select(sel).mapNotNull { el ->
            val a = el.selectFirst("a[href]") ?: return@mapNotNull null
            val url = a.absUrl("href"); if (url.isEmpty()) return@mapNotNull null
            val title = a.attr("title").ifEmpty { el.selectFirst(".tt, .title, h2")?.text() ?: "" }
            if (title.isEmpty()) return@mapNotNull null
            val ep = el.selectFirst(".epx, .epxs, .limit")?.text()?.trim() ?: ""
            "$url|$ep" to Update(NotifPrefs.DONGHUA, title, if (ep.isEmpty()) "Pembaruan baru" else "$ep tayang")
        }.distinctBy { it.first }
        return diff(ctx, NotifPrefs.DONGHUA, items)
    }

    private suspend fun fetchHtml(url: String): String = withContext(Dispatchers.IO) {
        val candidates = listOf(url, "https://cf.tiyanstores.workers.dev/?url=${URLEncoder.encode(url, "UTF-8")}")
        var last: Throwable? = null
        for (u in candidates) {
            try {
                val r = Api.http.newCall(Request.Builder().url(u).header("User-Agent", UA).header("Referer", "https://anichin.moe/").build()).execute()
                r.use { if (it.isSuccessful) { val b = it.body?.string() ?: ""; if (b.contains("<html", true)) return@withContext b } }
            } catch (e: Throwable) { last = e }
        }
        throw last ?: IllegalStateException("Donghua tidak dapat dimuat")
    }
}
