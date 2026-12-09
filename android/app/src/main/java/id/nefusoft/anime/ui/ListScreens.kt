package id.nefusoft.anime.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import id.nefusoft.anime.data.Anime
import id.nefusoft.anime.data.Api
import id.nefusoft.anime.data.Store

@Composable
fun OngoingScreen(open: (String) -> Unit) {
    // Sama seperti web: hanya satu halaman data (page=0), tanpa "muat lagi".
    var list by remember { mutableStateOf<List<Anime>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        list = runCatching { Api.ongoing(0) }.getOrDefault(emptyList())
        loading = false
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        SectionTitle("Ongoing Anime", "Anime yang sedang tayang saat ini")
        Spacer(Modifier.height(8.dp))
        when {
            loading -> PosterGridSkeleton(Modifier.weight(1f))
            list.isEmpty() -> Empty("Belum ada anime ongoing")
            else -> RevealGrid(GridCells.Adaptive(104.dp), Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                items(list) { PosterCard(it) { open(it.id) } }
            }
        }
    }
}

@Composable
fun ScheduleScreen(open: (String) -> Unit) {
    var schedule by remember { mutableStateOf<Map<String, List<Anime>>?>(null) }
    var day by remember { mutableStateOf(todayKey()) }
    LaunchedEffect(Unit) { schedule = runCatching { Api.schedule() }.getOrDefault(emptyMap()) }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp)) { SectionTitle("JADWAL TAYANG", "Rilis anime tiap hari") }
        ScrollableTabRow(DAYS.drop(1).plus(DAYS[0]).indexOf(day), edgePadding = 12.dp, containerColor = Bg, contentColor = Gold) {
            DAYS.drop(1).plus(DAYS[0]).forEach { d ->
                Tab(day == d, { day = d }, text = { Text(d, fontSize = 11.sp, fontWeight = FontWeight.Black) })
            }
        }
        val list = schedule?.get(day)
        when {
            schedule == null -> ListSkeleton()
            list.isNullOrEmpty() -> Empty("Belum ada jadwal")
            else -> RevealColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(list) { a ->
                    Row(Modifier.scrollReveal("sch-${a.id}").fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(GlassFill).clickable { open(a.id) }.padding(10.dp)) {
                        AsyncImage(a.poster, null, Modifier.width(72.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                        Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(a.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("Time  ${a.time.ifEmpty { "-" }}", color = Gold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            Text("Genre  ${a.genre.replace(",", ", ").ifEmpty { "-" }}", fontSize = 11.sp, color = Color70)
                            Badge(a.status)
                        }
                    }
                }
            }
        }
    }
}
private val Color70 = androidx.compose.ui.graphics.Color.White.copy(alpha = .7f)

@Composable
fun FavoritesScreen(ctx: Context, open: (String) -> Unit) {
    var items by remember { mutableStateOf(Store.favorites(ctx)) }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        SectionTitle("Daftar Favorit", "Koleksi anime favorit pilihan kamu")
        if (items.isEmpty()) Empty("Belum ada anime favorit") else RevealGrid(GridCells.Adaptive(104.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            items(items) { f ->
                val a = Anime(f.optString("anime_id"), f.optString("anime_title"), f.optString("anime_image"), f.optString("anime_image"), f.optString("status"), f.optString("type"))
                Box { PosterCard(a) { open(a.id) }
                    IconButton({ Store.removeFavorite(ctx, a.id); items = Store.favorites(ctx) }, Modifier.align(Alignment.TopEnd).size(32.dp)) {
                        Icon(Icons.Default.Delete, "Hapus", tint = Gold, modifier = Modifier.size(18.dp)) }
                }
            }
        }
    }
}

private fun clock(sec: Double): String {
    val t = sec.toLong().coerceAtLeast(0); val h = t / 3600; val m = (t % 3600) / 60; val ss = t % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, ss) else "%02d:%02d".format(m, ss)
}

@Composable
fun HistoryScreen(ctx: Context, open: (String, String) -> Unit) {
    fun load(): List<Pair<String, List<org.json.JSONObject>>> =
        Store.history(ctx).groupBy { it.optString("anime_id") }.map { (id, eps) -> id to eps }  // anime terbaru dulu
    var groups by remember { mutableStateOf(load()) }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        SectionTitle("Riwayat Nonton", "Lanjutkan anime yang sedang kamu tonton")
        Spacer(Modifier.height(8.dp))
        if (groups.isEmpty()) Empty("Belum ada riwayat tontonan") else RevealColumn(verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
            items(groups, key = { it.first }) { (animeId, eps) ->
                val first = eps.first()
                val sorted = eps.sortedBy { it.optString("episode_index").toDoubleOrNull() ?: 0.0 }
                Column(Modifier.scrollReveal("his-$animeId").fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(GlassFill).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AsyncImage(first.optString("anime_image"), null, Modifier.width(56.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(first.optString("anime_title"), fontWeight = FontWeight.Black, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${eps.size} EPISODE DITONTON", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0x99FFFFFF), letterSpacing = 1.sp)
                        }
                        IconButton({ Store.removeAnimeHistory(ctx, animeId); groups = load() }) { Icon(Icons.Default.Delete, "Hapus", tint = Color(0x99FFFFFF)) }
                    }
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(sorted, key = { it.optString("episode_index") }) { h ->
                            val dur = h.optDouble("duration", 0.0); val cur = h.optDouble("current_time", 0.0)
                            val pct = if (dur > 0) (cur / dur).coerceIn(0.0, 1.0) else 0.0
                            Column(Modifier.width(230.dp).clip(RoundedCornerShape(14.dp)).background(Bg)
                                .clickable { open(animeId, h.optString("episode_id")) }.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)).background(GlassFill)) {
                                    AsyncImage(h.optString("anime_cover").ifEmpty { h.optString("anime_image") }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = .75f)
                                    Text("EPS ${h.optString("episode_index")}", Modifier.align(Alignment.BottomStart).padding(8.dp).clip(RoundedCornerShape(6.dp)).background(Gold).padding(horizontal = 8.dp, vertical = 3.dp),
                                        color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                    Text(clock(cur), Modifier.align(Alignment.BottomEnd).padding(8.dp), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                                }
                                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Durasi: ${clock(dur)}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0x99FFFFFF))
                                    Text("${(pct * 100).toInt()}%", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Gold)
                                }
                                LinearProgressIndicator({ pct.toFloat() }, Modifier.fillMaxWidth().padding(horizontal = 4.dp).height(4.dp).clip(RoundedCornerShape(2.dp)), color = Gold, trackColor = Color(0x1AFFFFFF))
                            }
                        }
                    }
                }
            }
        }
    }
}
