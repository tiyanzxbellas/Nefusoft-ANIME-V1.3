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
    var page by remember { mutableIntStateOf(0) }
    var list by remember { mutableStateOf<List<Anime>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(page) {
        loading = true
        val more = runCatching { Api.ongoing(page) }.getOrDefault(emptyList())
        list = (list + more).distinctBy { it.id }; loading = false
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        SectionTitle("Ongoing Anime", "Anime yang sedang tayang saat ini")
        Spacer(Modifier.height(8.dp))
        if (list.isEmpty() && loading) PosterGridSkeleton(Modifier.weight(1f)) else LazyVerticalGrid(GridCells.Adaptive(104.dp), Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            items(list) { PosterCard(it) { open(it.id) } }
            item { OutlinedButton({ page++ }, enabled = !loading) { Text(if (loading) "Memuat…" else "Muat lagi") } }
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
            else -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(list) { a ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CardBg).clickable { open(a.id) }.padding(10.dp)) {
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
        if (items.isEmpty()) Empty("Belum ada anime favorit") else LazyVerticalGrid(GridCells.Adaptive(104.dp),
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

@Composable
fun HistoryScreen(ctx: Context, open: (String, String) -> Unit) {
    var items by remember { mutableStateOf(Store.history(ctx).distinctBy { it.optString("anime_id") }) }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        SectionTitle("Riwayat Nonton", "Lanjutkan anime yang sedang kamu tonton")
        if (items.isEmpty()) Empty("Belum ada riwayat tontonan") else LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(items) { h ->
                val dur = h.optDouble("duration", 0.0); val cur = h.optDouble("current_time", 0.0)
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CardBg)
                    .clickable { open(h.optString("anime_id"), h.optString("episode_id")) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(h.optString("anime_image"), null, Modifier.width(64.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(h.optString("anime_title"), fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("Episode ${h.optString("episode_index")}", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        if (dur > 0) LinearProgressIndicator({ (cur / dur).toFloat().coerceIn(0f, 1f) }, Modifier.fillMaxWidth(), color = Gold)
                    }
                    IconButton({ Store.removeAnimeHistory(ctx, h.optString("anime_id")); items = Store.history(ctx).distinctBy { it.optString("anime_id") } }) {
                        Icon(Icons.Default.Delete, "Hapus Anime", tint = Color70) }
                }
            }
        }
    }
}
