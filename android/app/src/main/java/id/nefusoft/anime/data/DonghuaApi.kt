package id.nefusoft.anime.data

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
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

    /** Proxy milik web sendiri (domain Vercel kamu). Jalur paling andal: tidak kena blokir DNS operator (mis. workers.dev di XL). */
    const val WEB_ORIGIN = "https://nefusoft2.tiyan.my.id"

    fun webProxy(url: String): String? = runCatching {
        val u = java.net.URI(url)
        if (u.host?.contains("anichin", true) != true) return null
        WEB_ORIGIN + "/api/anichin?path=" + URLEncoder.encode(u.rawPath + (u.rawQuery?.let { "?$it" } ?: ""), "UTF-8")
    }.getOrNull()

    private fun usable(body: String): Boolean {
        val l = body.lowercase()
        if (!l.contains("<html") || l.take(800).contains("just a moment") || l.take(800).contains("access denied")) return false
        return l.contains("listupd") || l.contains("bixbox") || l.contains("entry-title") || l.contains("eplister") || l.contains("swiper-slide") || Regex("class=[\"'][^\"']*\\bbs\\b").containsMatchIn(l)
    }

    /** Semua jalur dicoba PARALEL; HTML valid pertama langsung dipakai (seperti api/anichin.js di web). */
    suspend fun html(url: String): String {
        val enc = URLEncoder.encode(url, "UTF-8")
        val candidates = listOfNotNull(
            webProxy(url), url,
            "https://api.allorigins.win/raw?url=$enc", "https://api.codetabs.com/v1/proxy?quest=$enc", "https://corsproxy.io/?url=$enc",
        )
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
        val ch = kotlinx.coroutines.channels.Channel<String?>(candidates.size)
        candidates.forEach { c ->
            scope.launch {
                val r = try {
                    client.newCall(Request.Builder().url(c).header("User-Agent", UA).header("Referer", "$BASE/").build()).execute().use {
                        val b = it.body?.string() ?: ""
                        if (it.isSuccessful && usable(b)) b else null
                    }
                } catch (_: Throwable) { null }
                ch.send(r)
            }
        }
        try {
            repeat(candidates.size) { ch.receive()?.let { return it } }
        } finally { scope.cancel() }
        throw IllegalStateException("Sumber Donghua tidak dapat dimuat")
    }

    /** Cari URL poster dari semua tempat yang mungkin (img/lazy attr/noscript/background-image). */
    private fun posterOf(el: Element): String {
        val cands = mutableListOf<String>()
        el.select("img").forEach { img ->
            listOf("src", "data-lazy-src", "data-src", "data-original", "data-lazy").forEach { k -> img.attr(k).trim().takeIf { it.isNotEmpty() }?.let(cands::add) }
            listOf("srcset", "data-lazy-srcset", "data-srcset").forEach { k ->
                img.attr(k).split(",").firstOrNull()?.trim()?.split(" ")?.firstOrNull()?.takeIf { it.isNotEmpty() }?.let(cands::add) }
        }
        el.select("noscript").forEach { ns -> Jsoup.parse(ns.html()).select("img").forEach { i -> i.attr("src").takeIf { it.isNotEmpty() }?.let(cands::add) } }
        Regex("url\\(['\"]?([^'\")]+)").findAll(el.html()).forEach { cands += it.groupValues[1] }
        val abs = cands.map { abs(it) }.filter { it.isNotEmpty() && !it.startsWith("data:") }
        val img = Regex("\\.(webp|jpe?g|png|avif|gif)(\\?|$)", RegexOption.IGNORE_CASE)
        val bad = Regex("blank|placeholder|loading|spinner|lazy\\.", RegexOption.IGNORE_CASE)
        return abs.firstOrNull { img.containsMatchIn(it) && !bad.containsMatchIn(it) } ?: abs.firstOrNull { img.containsMatchIn(it) } ?: abs.firstOrNull() ?: ""
    }

    /** Teks status/episode kartu: utamakan .epx; kalau tidak ada, bersihkan teks .limit dari kata tipe/sub. */
    fun statusOf(el: Element): String {
        (el.selectFirst(".bt .epx") ?: el.selectFirst(".epx, .epxs"))?.text()?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        val limit = el.selectFirst(".limit")?.text()?.trim() ?: return ""
        return limit.replace("Donghua", "", ignoreCase = true).replace(Regex("Sub$", RegexOption.IGNORE_CASE), "").trim()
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
            val poster = posterOf(el)
            out += DCard(title, url, poster, el.selectFirst(".sb, .bt .sb")?.text()?.trim() ?: "", statusOf(el))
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
