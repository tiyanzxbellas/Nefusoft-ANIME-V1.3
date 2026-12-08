package id.nefusoft.anime.data

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class DCard(val title: String, val url: String, val poster: String, val sub: String, val status: String)
data class DEpisode(val label: String, val url: String, val title: String, val date: String)
data class DServer(val name: String, val url: String)
data class DDetail(val title: String, val alt: String, val poster: String, val synopsis: String,
                   val info: Map<String, String>, val genres: List<Pair<String, String>>, val episodes: List<DEpisode>)
data class DWatch(val title: String, val servers: List<DServer>, val seriesUrl: String, val downloads: Map<String, Map<String, String>>)

/** Sumber: anichin.moe (di-scrape, sama dengan Donghua.jsx). */
object DonghuaApi {
    const val BASE = "https://anichin.moe"
    private const val UA = "Mozilla/5.0 (Linux; Android 13; SM-A035F) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    private val client = Api.http.newBuilder().callTimeout(12, TimeUnit.SECONDS).build()
    private val CARD_SEL = "article.bs, .listupd .bs, .bixbox .bs, .bsx, .listupd .utao, .animatpost, .serieslist li"

    fun abs(u: String): String = when {
        u.isEmpty() -> ""
        u.startsWith("http") || u.startsWith("data:") -> u
        u.startsWith("//") -> "https:$u"
        else -> BASE + (if (u.startsWith("/")) "" else "/") + u
    }

    /** Beberapa jalur dicoba berurutan; HTML valid pertama dipakai. */
    suspend fun html(url: String): String = withContext(Dispatchers.IO) {
        val enc = URLEncoder.encode(url, "UTF-8")
        val candidates = listOf(url, "https://cf.tiyanstores.workers.dev/?url=$enc",
            "https://api.allorigins.win/raw?url=$enc", "https://api.codetabs.com/v1/proxy?quest=$enc", "https://corsproxy.io/?url=$enc")
        for (u in candidates) {
            try {
                client.newCall(Request.Builder().url(u).header("User-Agent", UA).header("Referer", "$BASE/").build()).execute().use {
                    val b = it.body?.string() ?: ""
                    if (it.isSuccessful && b.contains("<html", true) && !b.contains("Just a moment", true)) return@withContext b
                }
            } catch (_: Throwable) { }
        }
        throw IllegalStateException("Sumber Donghua tidak dapat dimuat")
    }

    private fun slugOf(url: String) = url.trimEnd('/').substringAfterLast('/')

    fun cards(doc: Document): List<DCard> {
        val seen = HashSet<String>(); val out = mutableListOf<DCard>()
        for (el in doc.select(CARD_SEL)) {
            val a = el.selectFirst("a.tip[href], h2 a[href], h3 a[href], h4 a[href], a[title][href], a[href]") ?: continue
            val href = a.attr("href"); if (href.isEmpty() || href == "#") continue
            val url = abs(href); if (!seen.add(url)) continue
            val img = el.selectFirst("img")
            val title = a.attr("title").ifEmpty { el.selectFirst(".tt, .title, h2, h3, h4")?.text()?.trim() ?: "" }.ifEmpty { img?.attr("alt") ?: "" }
            if (title.isEmpty()) continue
            val poster = abs(listOf("src", "data-lazy-src", "data-src", "data-original").map { img?.attr(it) ?: "" }.firstOrNull { it.isNotEmpty() && !it.startsWith("data:") }
                ?: img?.attr("srcset")?.split(",")?.firstOrNull()?.trim()?.split(" ")?.firstOrNull() ?: "")
            out += DCard(title, url, poster, el.selectFirst(".sb, .bt .sb")?.text()?.trim() ?: "", (el.selectFirst(".bt .epx") ?: el.selectFirst(".epx, .epxs") ?: el.selectFirst(".limit"))?.text()?.trim() ?: "")
        }
        return out
    }

    suspend fun archive(path: String): List<DCard> = cards(Jsoup.parse(html(BASE + path), BASE))
    fun browsePath(page: Int, query: String, genre: String, category: String): String {
        val suffix = if (page > 1) "page/$page/" else ""
        return when {
            query.isNotBlank() -> (if (page > 1) "/page/$page/" else "/") + "?s=" + URLEncoder.encode(query.trim(), "UTF-8")
            genre.isNotEmpty() -> "/genres/$genre/$suffix"
            category == "ongoing" || category == "completed" -> "/$category/$suffix"
            else -> "/$suffix"
        }
    }
    suspend fun genres(): List<Pair<String, String>> = runCatching {
        val doc = Jsoup.parse(html(BASE + "/"), BASE)
        doc.select("a[href*=/genres/]").map { it.text().trim() to slugOf(it.attr("href")) }
            .filter { it.first.isNotEmpty() && it.second.isNotEmpty() }.distinctBy { it.second }.take(30)
    }.getOrDefault(emptyList())

    private fun episodes(doc: Document) = doc.select(".eplister ul li").mapNotNull { li ->
        val a = li.selectFirst("a") ?: return@mapNotNull null
        DEpisode("Episode ${li.selectFirst(".epl-num")?.text()?.trim() ?: ""}", abs(a.attr("href")),
            li.selectFirst(".epl-title")?.text()?.trim() ?: "", li.selectFirst(".epl-date")?.text()?.trim() ?: "")
    }

    suspend fun detail(url: String): DDetail {
        val doc = Jsoup.parse(html(url), BASE)
        val info = LinkedHashMap<String, String>()
        doc.select(".spe span").forEach { span ->
            val b = span.selectFirst("b") ?: return@forEach
            info[b.text().replace(":", "").trim().lowercase()] = span.text().removePrefix(b.text()).trim()
        }
        val synEl = doc.selectFirst(".entry-content[itemprop=description]") ?: doc.selectFirst(".entry-content")
        return DDetail(
            doc.selectFirst("h1.entry-title")?.text()?.trim() ?: doc.selectFirst("h1")?.text()?.trim() ?: "",
            doc.selectFirst(".alter")?.text()?.trim() ?: "", abs(doc.selectFirst(".thumb img")?.attr("src") ?: ""),
            synEl?.text()?.trim() ?: "", info, doc.select(".genxed a").map { it.text().trim() to slugOf(it.attr("href")) }, episodes(doc))
    }

    suspend fun watch(url: String): Pair<DWatch, List<DEpisode>> {
        val doc = Jsoup.parse(html(url), BASE)
        val main = doc.selectFirst(".player-embed iframe")?.attr("src") ?: doc.selectFirst("#embed_holder iframe")?.attr("src") ?: ""
        val servers = doc.select("select.mirror option").mapNotNull { opt ->
            val v = opt.attr("value"); if (v.isEmpty()) return@mapNotNull null
            val decoded = runCatching { String(Base64.decode(v, Base64.DEFAULT)) }.getOrDefault(v)
            DServer(opt.text().trim(), Regex("src=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE).find(decoded)?.groupValues?.get(1) ?: decoded)
        }.ifEmpty { if (main.isNotEmpty()) listOf(DServer("Default", main)) else emptyList() }
        val dl = LinkedHashMap<String, Map<String, String>>()
        doc.select(".soraurlx").forEach { el ->
            val q = el.selectFirst("strong")?.text()?.trim() ?: return@forEach
            val links = el.select("a").associate { it.text().trim() to it.attr("href") }.filterValues { it.isNotEmpty() }
            if (links.isNotEmpty()) dl[q.uppercase()] = links
        }
        val seriesUrl = doc.selectFirst(".naveps .nvsc a")?.attr("href") ?: ""
        val title = doc.selectFirst("h1.entry-title")?.text()?.trim() ?: ""
        val eps = if (seriesUrl.isNotEmpty()) runCatching { episodes(Jsoup.parse(html(abs(seriesUrl)), BASE)) }.getOrDefault(emptyList()) else emptyList()
        return DWatch(title, servers, abs(seriesUrl), dl) to eps
    }
}
