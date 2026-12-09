package id.nefusoft.anime.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import id.nefusoft.anime.data.*
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

private class DHome(val ongoing: List<DCard>, val completed: List<DCard>)
private var dCache: DHome? = null

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DonghuaHomeScreen(open: (String) -> Unit) {
    var q by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var page by remember { mutableIntStateOf(1) }
    var genres by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var home by remember { mutableStateOf(dCache) }
    var homeError by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<DCard>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    val browsing = q.isNotBlank() || genre.isNotEmpty() || category.isNotEmpty()

    LaunchedEffect(retry) {
        if (home == null) {
            homeError = null
            runCatching {
                coroutineScope {
                    val o = async { runCatching { DonghuaApi.archive("/ongoing/") }.getOrDefault(emptyList()) }
                    val c = async { runCatching { DonghuaApi.archive("/completed/") }.getOrDefault(emptyList()) }
                    DHome(o.await(), c.await())
                }
            }.onSuccess { if (it.ongoing.isEmpty() && it.completed.isEmpty()) homeError = "Sumber Donghua tidak mengirim data" else { home = it; dCache = it } }
                .onFailure { homeError = it.message }
        }
        if (genres.isEmpty()) genres = DonghuaApi.genres()
    }
    LaunchedEffect(q, genre, category) { page = 1 }
    LaunchedEffect(q, genre, category, page) {
        if (!browsing) return@LaunchedEffect
        loading = true
        if (q.isNotBlank()) delay(500)
        results = runCatching { DonghuaApi.archive(DonghuaApi.browsePath(page, q, genre, category)) }.getOrDefault(emptyList())
        loading = false
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = { Text("Cari donghua…") }, singleLine = true, shape = RoundedCornerShape(14.dp))
            LazyRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("ongoing" to "Ongoing", "completed" to "Completed")) { (id, name) ->
                    FilterChip(category == id, { category = if (category == id) "" else id }, { Text(name, fontSize = 11.sp) })
                }
                items(genres) { (name, slug) -> FilterChip(genre == slug, { genre = if (genre == slug) "" else slug }, { Text(name, fontSize = 11.sp) }) }
            }
        }
        val h = home
        when {
            browsing -> Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                Spacer(Modifier.height(8.dp))
                if (loading) PosterGridSkeleton(Modifier.weight(1f)) else if (results.isEmpty()) Empty("Tidak ditemukan") else LazyVerticalGrid(GridCells.Adaptive(104.dp), Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(results) { CoverCard(it.title, it.poster, it.sub, it.status) { open(it.url) } }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton({ if (page > 1) page-- }, enabled = page > 1) { Text("Sebelumnya") }
                    Text("Hal. $page", fontSize = 12.sp)
                    OutlinedButton({ page++ }, enabled = results.isNotEmpty()) { Text("Berikutnya") }
                }
            }
            h == null -> if (homeError != null) Column(Modifier.fillMaxSize().padding(24.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                Text("Gagal Memuat Donghua", fontWeight = FontWeight.Black)
                Text(homeError ?: "", fontSize = 11.sp, color = Color.White.copy(alpha = .5f))
                Button({ retry++ }, Modifier.padding(top = 8.dp), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black)) { Text("Coba Lagi") }
            } else HomeSkeleton()
            else -> LazyColumn(contentPadding = PaddingValues(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                val hero = h.ongoing.take(5)
                if (hero.isNotEmpty()) item {
                    val pager = rememberPagerState { hero.size }
                    LaunchedEffect(hero.size) { while (true) { delay(6000); pager.animateScrollToPage((pager.currentPage + 1) % hero.size) } }
                    HorizontalPager(pager, Modifier.fillMaxWidth().height(260.dp)) { i ->
                        val c = hero[i]
                        Box(Modifier.fillMaxSize().clickable { open(c.url) }) {
                            ShimmerImage(c.poster, null, Modifier.fillMaxSize())
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .2f), Bg))))
                            Column(Modifier.align(Alignment.BottomStart).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Badge(c.status.ifEmpty { "Ongoing" })
                                Text(c.title, fontSize = 20.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                listOf("Sedang Tayang" to h.ongoing, "Sudah Tamat" to h.completed).filter { it.second.isNotEmpty() }.forEach { (title, list) ->
                    item {
                        Column {
                            Column(Modifier.padding(horizontal = 16.dp)) { SectionTitle(title) }
                            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(list) { CoverCard(it.title, it.poster, it.sub, it.status, Modifier.width(108.dp)) { open(it.url) } }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DonghuaDetailScreen(url: String, openEpisode: (String, String) -> Unit) {
    var d by remember { mutableStateOf<DDetail?>(null) }
    var error by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(url, retry) { error = false; d = runCatching { DonghuaApi.detail(url) }.getOrNull(); error = d == null }
    val m = d ?: return if (error) Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        Text("Gagal memuat detail", color = Color.White.copy(alpha = .6f)); Button({ retry++ }, Modifier.padding(top = 8.dp)) { Text("Coba Lagi") }
    } else DetailSkeleton()
    val eps = m.episodes.filter { search.isEmpty() || it.label.contains(search, true) }
    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Box(Modifier.fillMaxWidth().height(260.dp)) {
                ShimmerImage(m.poster, null, Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .3f), Bg))))
                Row(Modifier.align(Alignment.BottomStart).padding(16.dp), verticalAlignment = Alignment.Bottom) {
                    ShimmerImage(m.poster, null, Modifier.width(100.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(10.dp)))
                    Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Badge(m.info["status"] ?: "")
                        Text(m.title, fontSize = 18.sp, fontWeight = FontWeight.Black, maxLines = 3)
                        if (m.alt.isNotEmpty()) Text(m.alt, fontSize = 10.sp, color = Color.White.copy(alpha = .5f), maxLines = 2)
                    }
                }
            }
        }
        item { Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            m.info.entries.filter { it.value.isNotEmpty() }.take(8).forEach { (k, v) ->
                Text("${k.replaceFirstChar { it.uppercase() }}: $v", fontSize = 11.sp, color = Color.White.copy(alpha = .7f)) }
            if (m.genres.isNotEmpty()) Text(m.genres.joinToString(" • ") { it.first }, fontSize = 11.sp, color = Gold)
            Text(m.synopsis, fontSize = 12.sp, color = Color.White.copy(alpha = .7f), maxLines = 6, overflow = TextOverflow.Ellipsis)
            m.episodes.lastOrNull()?.let { first -> Button({ openEpisode(first.url, url) }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black)) { Text("Mulai Nonton (${first.label})", fontWeight = FontWeight.Black) } }
            Text("Daftar Episode (${m.episodes.size})", fontWeight = FontWeight.Black, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp))
            OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), placeholder = { Text("Cari episode") }, singleLine = true)
        } }
        items(eps) { ep ->
            Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(GlassFill).clickable { openEpisode(ep.url, url) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(ep.label, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    if (ep.title.isNotEmpty()) Text(ep.title, fontSize = 10.sp, color = Color.White.copy(alpha = .5f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(ep.date, fontSize = 10.sp, color = Gold)
            }
        }
    }
}

@Composable
fun DonghuaWatchScreen(url: String, seriesUrl: String, goEpisode: (String) -> Unit) {
    val ctx = LocalContext.current
    var data by remember { mutableStateOf<Pair<DWatch, List<DEpisode>>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var server by remember { mutableStateOf<DServer?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(url, retry) {
        data = null; failed = false; server = null
        data = runCatching { DonghuaApi.watch(url) }.getOrNull()
        failed = data == null
        server = data?.first?.servers?.firstOrNull()
    }
    val (w, siblings) = data ?: return if (failed) Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        Text("Gagal memuat episode", color = Color.White.copy(alpha = .6f)); Button({ retry++ }, Modifier.padding(top = 8.dp)) { Text("Coba Lagi") }
    } else WatchSkeleton()
    val pos = siblings.indexOfFirst { it.url.trimEnd('/') == url.trimEnd('/') }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black)) {
            val s = server
            if (s == null || s.url.isEmpty()) Text("Server tidak tersedia", Modifier.align(Alignment.Center), color = Color.White.copy(alpha = .6f))
            else key(s.url) { EmbedPlayer(s.url) }
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Text(w.title, fontWeight = FontWeight.Black, fontSize = 16.sp) }
            if (w.servers.size > 1) item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(w.servers) { s -> FilterChip(server == s, { server = s }, { Text(s.name, fontSize = 11.sp) }) } }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    OutlinedButton({ siblings.getOrNull(pos + 1)?.let { goEpisode(it.url) } }, enabled = pos >= 0 && pos < siblings.size - 1) { Text("‹ Sebelumnya") }
                    OutlinedButton({ server?.let { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it.url))) } }) { Text("Buka di browser") }
                    OutlinedButton({ siblings.getOrNull(pos - 1)?.let { goEpisode(it.url) } }, enabled = pos > 0) { Text("Berikutnya ›") }
                }
            }
            if (w.downloads.isNotEmpty()) {
                item { Text("Download", fontWeight = FontWeight.Black, fontSize = 14.sp) }
                w.downloads.forEach { (quality, links) ->
                    item {
                        Text(quality, color = Gold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(links.entries.toList()) { (name, link) -> OutlinedButton({ ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }) { Text(name, fontSize = 11.sp) } }
                        }
                    }
                }
            }
            if (siblings.isNotEmpty()) {
                item { Text("Episode lain", fontWeight = FontWeight.Black, fontSize = 14.sp) }
                items(siblings) { ep ->
                    val on = ep.url.trimEnd('/') == url.trimEnd('/')
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (on) Gold.copy(alpha = .2f) else CardBg).clickable { goEpisode(ep.url) }.padding(12.dp)) {
                        Text(ep.label, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (on) Gold else Color.White)
                    }
                }
            }
        }
    }
}

/** Link langsung .mp4/.m3u8 -> ExoPlayer native; selain itu (iframe embed seperti di web) -> WebView khusus kotak video. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun EmbedPlayer(src: String) {
    val ctx = LocalContext.current
    val u = src.substringBefore("?").lowercase()
    if (u.endsWith(".mp4") || u.endsWith(".m3u8")) {
        val player = remember { ExoPlayer.Builder(ctx).build().apply { setMediaItem(MediaItem.fromUri(src)); prepare(); playWhenReady = true } }
        DisposableEffect(Unit) { onDispose { player.release() } }
        AndroidView({ PlayerView(it).apply { this.player = player } }, Modifier.fillMaxSize())
    } else {
        val host = remember(src) { Uri.parse(src).host ?: "" }
        AndroidView({ c ->
            WebView(c).apply {
                settings.javaScriptEnabled = true; settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.setSupportMultipleWindows(false)
                setBackgroundColor(android.graphics.Color.BLACK)
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    // blokir pengalihan ke situs lain (iklan/popup)
                    override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) =
                        r.isForMainFrame && r.url.host != host
                }
                loadUrl(src, mapOf("Referer" to "${DonghuaApi.BASE}/"))
            }
        }, Modifier.fillMaxSize(), onRelease = { it.destroy() })
    }
}

/** Dibuka dari notifikasi: cari episode terbaru lalu langsung ke halaman nonton. */
@Composable
fun DonghuaLatestScreen(url: String, go: (episodeUrl: String, seriesUrl: String) -> Unit) {
    LaunchedEffect(url) {
        val ep = runCatching { DonghuaApi.detail(url).episodes.firstOrNull() }.getOrNull()
        if (ep != null) go(ep.url, url) else go(url, "")
    }
    WatchSkeleton()
}
