package id.nefusoft.anime.ui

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import id.nefusoft.anime.data.*
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import java.net.URLEncoder

private val GENRES = listOf("Action", "Adventure", "Comedy", "Drama", "Fantasy", "Romance", "Slice-of-life", "Supernatural")
private val FORMATS = listOf("Manga", "Manhwa", "Manhua")

private class MangaHomeData(val banners: List<MangaItem>, val rows: List<Pair<String, List<MangaItem>>>)
private var mangaCache: MangaHomeData? = null

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MangaHomeScreen(open: (String) -> Unit) {
    var q by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf("") }
    var format by remember { mutableStateOf("") }
    var page by remember { mutableIntStateOf(1) }
    var data by remember { mutableStateOf(mangaCache) }
    var results by remember { mutableStateOf<List<MangaItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    val browsing = q.isNotBlank() || genre.isNotEmpty() || format.isNotEmpty()

    LaunchedEffect(Unit) {
        if (data == null) {
            data = coroutineScope {
                val l = listOf("/v2/rekomendasi/1", "/v2/rekomendasi/2", "/v2/terpopuler/1", "/v2/terpopuler/2", "/v2/latest/1",
                    "/v2/type/Manhwa/1", "/v2/type/Manhua/1", "/v2/type/Manga/1").map { async { MangaApi.list(it) } }.map { it.await() }
                MangaHomeData(l[0], listOf("Populer" to l[2], "Terbaru" to l[4], "Trending" to l[3], "Rekomendasi" to l[1],
                    "Manhwa Teratas" to l[5], "Manhua Teratas" to l[6], "Manga Teratas" to l[7]).filter { it.second.isNotEmpty() })
            }.also { mangaCache = it }
        }
    }
    LaunchedEffect(q, genre, format) { page = 1 }
    LaunchedEffect(q, genre, format, page) {
        if (!browsing) return@LaunchedEffect
        loading = true
        if (q.isNotBlank()) delay(400)
        results = if (q.isNotBlank()) MangaApi.search(q, page) else MangaApi.filter(genre, format, page)
        loading = false
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = { Text("Cari manga, manhwa, manhua…") }, singleLine = true, shape = RoundedCornerShape(14.dp))
            LazyRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(FORMATS) { f -> FilterChip(format == f, { format = if (format == f) "" else f }, { Text(f, fontSize = 11.sp) }) }
                items(GENRES) { g -> FilterChip(genre == g, { genre = if (genre == g) "" else g }, { Text(g, fontSize = 11.sp) }) }
            }
        }
        val d = data
        when {
            browsing -> Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                Spacer(Modifier.height(8.dp))
                if (loading) PosterGridSkeleton(Modifier.weight(1f)) else if (results.isEmpty()) Empty("Tidak ditemukan") else LazyVerticalGrid(GridCells.Adaptive(104.dp), Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(results) { CoverCard(it.title, it.img, it.type, it.chapter) { open(it.slug) } }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton({ if (page > 1) page-- }, enabled = page > 1) { Text("Sebelumnya") }
                    Text("Hal. $page", fontSize = 12.sp)
                    OutlinedButton({ page++ }, enabled = results.size >= 10) { Text("Berikutnya") }
                }
            }
            d == null -> HomeSkeleton()
            else -> LazyColumn(contentPadding = PaddingValues(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                if (d.banners.isNotEmpty()) item {
                    val banners = d.banners.take(5)
                    val pager = rememberPagerState { banners.size }
                    LaunchedEffect(banners.size) { while (true) { delay(6000); pager.animateScrollToPage((pager.currentPage + 1) % banners.size) } }
                    HorizontalPager(pager, Modifier.fillMaxWidth().height(260.dp)) { i ->
                        val m = banners[i]
                        Box(Modifier.fillMaxSize().clickable { open(m.slug) }) {
                            AsyncImage(m.img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Bg))))
                            Column(Modifier.align(Alignment.BottomStart).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { Badge(m.type); Badge(m.status) }
                                Text(m.title, fontSize = 20.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (m.score.isNotEmpty()) Text("★ ${m.score}", color = Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
                items(d.rows) { (title, list) ->
                    Column {
                        Column(Modifier.padding(horizontal = 16.dp)) { SectionTitle(title) }
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(list) { CoverCard(it.title, it.img, it.type, it.chapter, Modifier.width(108.dp)) { open(it.slug) } }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MangaDetailScreen(slug: String, openChapter: (String) -> Unit) {
    var d by remember { mutableStateOf<MangaDetail?>(null) }
    var failed by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(slug, retry) { failed = false; d = MangaApi.detail(slug); failed = d == null }
    val m = d ?: return if (failed) Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        Text("Gagal memuat detail", color = Color.White.copy(alpha = .6f)); Button({ retry++ }, Modifier.padding(top = 8.dp)) { Text("Coba Lagi") }
    } else DetailSkeleton()
    val chapters = m.chapters.filter { search.isEmpty() || it.label.contains(search) }
    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Box(Modifier.fillMaxWidth().height(260.dp)) {
                AsyncImage(m.cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .3f), Bg))))
                Row(Modifier.align(Alignment.BottomStart).padding(16.dp), verticalAlignment = Alignment.Bottom) {
                    AsyncImage(m.cover, null, Modifier.width(100.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)
                    Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { Badge(m.type); Badge(m.status) }
                        Text(m.title, fontSize = 18.sp, fontWeight = FontWeight.Black, maxLines = 3)
                        if (m.score.isNotEmpty()) Text("★ ${m.score}", color = Gold, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item { Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (m.author.isNotEmpty()) Text("Author: ${m.author}", fontSize = 11.sp, color = Color.White.copy(alpha = .7f))
            if (m.released.isNotEmpty()) Text("Rilis: ${m.released}", fontSize = 11.sp, color = Color.White.copy(alpha = .7f))
            if (m.genres.isNotEmpty()) Text(m.genres.joinToString(" • "), fontSize = 11.sp, color = Gold)
            Text(m.synopsis, fontSize = 12.sp, color = Color.White.copy(alpha = .7f), maxLines = if (expanded) Int.MAX_VALUE else 4, modifier = Modifier.clickable { expanded = !expanded })
            m.chapters.lastOrNull()?.let { first -> Button({ openChapter(first.id) }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black)) { Text("Mulai Baca (Ch. ${first.label})", fontWeight = FontWeight.Black) } }
            Text("Daftar Chapter (${m.chapters.size})", fontWeight = FontWeight.Black, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp))
            OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), placeholder = { Text("Cari nomor chapter") }, singleLine = true)
        } }
        items(chapters) { ch ->
            Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(GlassFill).clickable { openChapter(ch.id) }.padding(14.dp)) {
                Text("Chapter ${ch.label}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun ChapterImage(url: String) {
    val sources = remember(url) { listOf(url, "https://wsrv.nl/?url=${URLEncoder.encode(url, "UTF-8")}", "https://api.allorigins.win/raw?url=${URLEncoder.encode(url, "UTF-8")}") }
    var idx by remember(url) { mutableIntStateOf(0) }
    var failed by remember(url) { mutableStateOf(false) }
    if (failed) Box(Modifier.fillMaxWidth().height(120.dp), Alignment.Center) { Text("Gambar gagal dimuat", color = Color.White.copy(alpha = .4f), fontSize = 11.sp) }
    else AsyncImage(sources[idx], null, Modifier.fillMaxWidth().heightIn(min = 240.dp), contentScale = ContentScale.FillWidth,
        onError = { if (idx + 1 < sources.size) idx++ else failed = true })
}

@Composable
fun MangaReaderScreen(slug: String, chapterIdArg: String, goChapter: (String) -> Unit) {
    var chapterId by remember(chapterIdArg) { mutableStateOf(chapterIdArg) } // "latest" = chapter terbaru (dari notifikasi)
    var detail by remember { mutableStateOf<MangaDetail?>(null) }
    var images by remember { mutableStateOf<List<String>?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(slug) {
        detail = MangaApi.detail(slug)
        if (chapterId == "latest") chapterId = detail?.chapters?.firstOrNull()?.id ?: ""
    }
    LaunchedEffect(chapterId, retry) {
        if (chapterId == "latest" || chapterId.isEmpty()) return@LaunchedEffect
        images = null; images = MangaApi.chapterImages(chapterId)
    }
    val chapters = detail?.chapters ?: emptyList()
    val pos = chapters.indexOfFirst { it.id == chapterId }
    val label = chapters.getOrNull(pos)?.label ?: ""
    val nav: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton({ chapters.getOrNull(pos + 1)?.let { goChapter(it.id) } }, enabled = pos >= 0 && pos < chapters.size - 1) { Text("‹ Sebelumnya") }
            Text(if (label.isNotEmpty()) "Ch. $label" else "", fontWeight = FontWeight.Black, color = Gold, fontSize = 12.sp)
            OutlinedButton({ chapters.getOrNull(pos - 1)?.let { goChapter(it.id) } }, enabled = pos > 0) { Text("Berikutnya ›") }
        }
    }
    val imgs = images
    when {
        imgs == null -> ReaderSkeleton()
        imgs.isEmpty() -> Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
            Text("Gambar Gagal Dimuat", fontWeight = FontWeight.Black)
            Text("Lembar chapter gagal diambil dari server.", fontSize = 11.sp, color = Color.White.copy(alpha = .5f))
            Button({ retry++ }, Modifier.padding(top = 8.dp), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black)) { Text("Coba Lagi") }
        }
        else -> LazyColumn(Modifier.fillMaxSize().background(Color.Black)) {
            item { Spacer(Modifier.statusBarsPadding()); nav() }
            items(imgs) { ChapterImage(it) }
            item { nav() }
        }
    }
}
