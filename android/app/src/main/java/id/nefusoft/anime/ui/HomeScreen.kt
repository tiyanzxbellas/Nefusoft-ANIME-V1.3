package id.nefusoft.anime.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import id.nefusoft.anime.data.Anime
import id.nefusoft.anime.data.Api
import kotlinx.coroutines.delay
import java.util.Calendar

val DAYS = listOf("MINGGU", "SENIN", "SELASA", "RABU", "KAMIS", "JUMAT", "SABTU")
fun todayKey() = DAYS[Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - 1]

private object HomeCache { var schedule: Map<String, List<Anime>>? = null; var ongoing: List<Anime>? = null; var popular: List<Anime>? = null }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(open: (String) -> Unit, seeAll: (String) -> Unit) {
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    var schedule by remember { mutableStateOf(HomeCache.schedule ?: emptyMap()) }
    var ongoing by remember { mutableStateOf(HomeCache.ongoing ?: emptyList()) }
    var popular by remember { mutableStateOf(HomeCache.popular ?: emptyList()) }
    var loading by remember { mutableStateOf(HomeCache.popular == null) }
    LaunchedEffect(Unit) {
        runCatching {
            schedule = Api.schedule(); ongoing = Api.ongoing().shuffled(); popular = Api.popular()
            HomeCache.schedule = schedule; HomeCache.ongoing = ongoing; HomeCache.popular = popular
        }
        loading = false
    }
    if (loading) return HomeSkeleton()

    val today = (schedule[todayKey()] ?: emptyList()).filter { it.status == "ONGOING" }
    val hero = today.ifEmpty { ongoing.take(5) }

    SilkyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        if (hero.isNotEmpty()) item {
            val pager = rememberPagerState { hero.size }
            LaunchedEffect(hero.size) { while (true) { delay(6000); pager.animateScrollToPage((pager.currentPage + 1) % hero.size) } }
            HorizontalPager(pager, Modifier.fillMaxWidth().height(300.dp).graphicsLayer {
                // parallax: banner bergeser lebih lambat dari daftar & memudar saat di-scroll
                val off = if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset.toFloat() else 2000f
                translationY = off * 0.45f; alpha = (1f - off / 900f).coerceIn(0f, 1f)
            }) { i ->
                val a = hero[i]
                Box(Modifier.fillMaxSize().clickable { open(a.id) }) {
                    AsyncImage(a.cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Bg.copy(alpha = .6f), Bg))))
                    Column(Modifier.align(Alignment.BottomStart).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { Badge("Today"); Badge(a.type) }
                        Text(a.title, fontSize = 22.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (a.genre.isNotEmpty()) Text(a.genre.replace(",", " • "), fontSize = 11.sp, color = Color.White.copy(alpha = .6f), maxLines = 1)
                        Button({ open(a.id) }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black),
                            shape = RoundedCornerShape(6.dp), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp), modifier = Modifier.height(36.dp)) {
                            androidx.compose.material3.Icon(Icons.Default.PlayArrow, null, Modifier.size(16.dp))
                            Text("TONTON", fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        item { Row2("Anime yang sedang tayang", "Ongoing", ongoing.take(15), open) { seeAll("ongoing") } }
        if (today.isNotEmpty()) item { Row2("Anime hari ini", "Today", today.take(15), open) { seeAll("schedule") } }
        item { Column(Modifier.padding(horizontal = 16.dp)) { SectionTitle("Anime populer sepanjang waktu") } }
        itemsIndexed(popular.take(10)) { i, a ->
            Row(Modifier.scrollReveal().padding(horizontal = 16.dp).fillMaxWidth().height(96.dp).clip(RoundedCornerShape(16.dp))
                .background(if (i < 3) Brush.horizontalGradient(listOf(Gold.copy(alpha = .2f), CardBg)) else Brush.horizontalGradient(listOf(CardBg, CardBg)))
                .clickable { open(a.id) }.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}", fontSize = 32.sp, fontWeight = FontWeight.Black, color = if (i < 3) Gold else Color.White.copy(alpha = .3f), modifier = Modifier.width(48.dp))
                AsyncImage(a.poster, null, Modifier.height(72.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                Column(Modifier.padding(start = 12.dp)) {
                    Text(a.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(listOf(a.type, a.status).filter { it.isNotEmpty() }.joinToString(" • "), fontSize = 10.sp, color = Color.White.copy(alpha = .5f))
                }
            }
        }
    }
}

@Composable
private fun Row2(title: String, tag: String, list: List<Anime>, open: (String) -> Unit, onSeeAll: () -> Unit) {
    Column {
        Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(title); Spacer(Modifier.width(8.dp)); Badge(tag)
            Spacer(Modifier.weight(1f))
            Row(Modifier.clickable(onClick = onSeeAll).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Lihat Semua", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Default.ChevronRight, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(list) { PosterCard(it, Modifier.width(108.dp)) { open(it.id) } }
        }
    }
}
