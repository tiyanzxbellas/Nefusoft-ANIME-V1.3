package id.nefusoft.anime.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.nefusoft.anime.data.Anime
import id.nefusoft.anime.data.Api
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap

private val DAY_NAMES = listOf("Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab")
private val episodeCache = ConcurrentHashMap<String, String>() // "Episode terakhir" per judul (seperti cache di web)

private class WeekDay(val name: String, val date: Int, val key: String, val isToday: Boolean)

/** Jadwal tayang seperti di web: pemilih hari seminggu, garis waktu dengan jam rilis, kartu dengan episode terakhir. */
@Composable
fun ScheduleScreen(open: (String) -> Unit) {
    var schedule by remember { mutableStateOf<Map<String, List<Anime>>?>(null) }
    var selected by remember { mutableStateOf(todayKey()) }
    val week = remember {
        val todayIdx = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - 1 // 0 = Minggu
        (0..6).map { i ->
            val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, i - todayIdx) }
            WeekDay(DAY_NAMES[i], c.get(Calendar.DAY_OF_MONTH), DAYS[i], i == todayIdx)
        }
    }
    LaunchedEffect(Unit) { schedule = runCatching { Api.schedule() }.getOrDefault(emptyMap()) }

    Column(Modifier.fillMaxSize()) {
        Text("JADWAL TAYANG", Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 14.dp), textAlign = TextAlign.Center,
            fontSize = 22.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            week.forEach { d ->
                val on = d.key == selected
                Column(Modifier.weight(1f).clickable { selected = d.key }.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(d.name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (on) Gold else Color.White.copy(alpha = .45f))
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier.size(38.dp).then(if (on) Modifier.shadow(10.dp, CircleShape, ambientColor = Gold, spotColor = Gold) else Modifier)
                            .clip(CircleShape).background(if (on) Gold else Color.Transparent),
                        Alignment.Center,
                    ) { Text("${d.date}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (on) Color.Black else Color.White.copy(alpha = .65f)) }
                    Box(Modifier.padding(top = 6.dp).size(5.dp).clip(CircleShape).background(if (d.isToday) Gold else Color.Transparent))
                }
            }
        }
        Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .06f)))

        val list = schedule?.get(selected).orEmpty()
        when {
            schedule == null -> ListSkeleton()
            list.isEmpty() -> Empty("Belum ada jadwal")
            else -> MotionColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)) {
                items(list) { a -> ScheduleItem(a, open) }
            }
        }
    }
}

@Composable
private fun ScheduleItem(a: Anime, open: (String) -> Unit) {
    val timeText = a.keyTime.substringAfter(' ', "").take(5).ifEmpty { "--:--" }
    var ep by remember(a.id) { mutableStateOf(episodeCache[a.id]) }
    var loadingEp by remember(a.id) { mutableStateOf(ep == null) }
    LaunchedEffect(a.id) {
        if (ep == null) {
            val e = runCatching { Api.detail(a.id)?.episodes?.firstOrNull()?.index }.getOrNull()
            if (!e.isNullOrEmpty()) { episodeCache[a.id] = e; ep = e }
            loadingEp = false
        }
    }
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.batchReveal("sch-${a.id}").fillMaxWidth().drawBehind {
            val x = 56.dp.toPx() + 10.dp.toPx() // garis waktu vertikal
            drawLine(Color.White.copy(alpha = .10f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
        },
    ) {
        Text(timeText, Modifier.width(56.dp).padding(top = 24.dp, end = 10.dp), textAlign = TextAlign.End,
            fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = .55f))
        Box(Modifier.width(20.dp)) { Box(Modifier.padding(top = 27.dp).align(Alignment.TopCenter).size(8.dp).clip(CircleShape).background(Color.White.copy(alpha = .35f))) }
        Row(
            Modifier.weight(1f).padding(start = 4.dp, bottom = 18.dp).clip(shape).background(GlassFill)
                .border(1.dp, Color.White.copy(alpha = .06f), shape).clickable { open(a.id) }.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ShimmerImage(a.poster, a.title, Modifier.width(88.dp).aspectRatio(3f / 4f).clip(RoundedCornerShape(10.dp)))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                when {
                    ep != null -> Text("EPISODE TERAKHIR : $ep", Modifier.clip(RoundedCornerShape(6.dp)).background(Gold).padding(horizontal = 8.dp, vertical = 3.dp),
                        color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Black, maxLines = 1)
                    loadingEp -> Text("memuat episode…", fontSize = 10.sp, color = Color.White.copy(alpha = .35f))
                }
                Text(a.title, fontSize = 16.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 20.sp)
                InfoLine("GENRE", a.genre.replace(",", ", ").ifEmpty { "-" })
                InfoLine("AIRED", a.airedStart.ifEmpty { "-" })
                InfoLine("TIME", a.time.ifEmpty { "-" }, Gold)
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String, valueColor: Color = Color.White.copy(alpha = .9f)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(58.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = .4f), letterSpacing = 0.8.sp)
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = valueColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
