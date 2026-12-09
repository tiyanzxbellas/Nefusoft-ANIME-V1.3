package id.nefusoft.anime.ui

import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.ui.text.style.TextAlign
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import id.nefusoft.anime.data.Anime
import id.nefusoft.anime.data.Server
import id.nefusoft.anime.data.Store
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import id.nefusoft.anime.download.DownloadItem
import id.nefusoft.anime.download.Downloads
import kotlinx.coroutines.delay
import java.io.File

private fun clockSec(sec: Double): String {
    val t = sec.toLong().coerceAtLeast(0); val h = t / 3600; val m = (t % 3600) / 60; val s = t % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

private fun size(b: Long): String = when {
    b >= 1_000_000_000 -> "%.2f GB".format(b / 1e9)
    b >= 1_000_000 -> "%.1f MB".format(b / 1e6)
    else -> "%d KB".format(b / 1000)
}

@Composable
fun DownloadsScreen(play: (String) -> Unit) {
    val ctx = LocalContext.current
    var items by remember { mutableStateOf(Downloads.list(ctx)) }
    var confirmDelete by remember { mutableStateOf<DownloadItem?>(null) }
    var hist by remember { mutableStateOf(Store.history(ctx)) }
    LaunchedEffect(Unit) {
        val tried = HashSet<String>()
        while (true) {
            items = Downloads.list(ctx); hist = Store.history(ctx) // progres & posisi tonton hidup
            // unduhan lama yang belum punya durasi: baca dari file (sekali per item)
            items.filter { it.status == Downloads.DONE && it.duration == 0L && File(it.file).exists() && tried.add(it.id) }.forEach { d ->
                val ms = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Downloads.readDuration(d.file) }
                if (ms > 0) Downloads.update(ctx, d.id) { it.copy(duration = ms) }
            }
            delay(1000)
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        SectionTitle("Unduhan", "Tersimpan di aplikasi • bisa ditonton offline")
        Spacer(Modifier.height(8.dp))
        if (items.isEmpty()) Box(Modifier.weight(1f)) { Empty("Belum ada unduhan di aplikasi.\nPilih \"Di Aplikasi\" saat mengunduh episode.") }
        else RevealColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(items, key = { it.id }) { d ->
                val done = d.status == Downloads.DONE
                Row(Modifier.scrollReveal("dl-${d.id}").fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(GlassFill)
                    .clickable(enabled = done && File(d.file).exists()) { play(d.id) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        AsyncImage(d.poster, null, Modifier.width(64.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                        if (done) Icon(Icons.Default.PlayCircle, null, tint = Gold, modifier = Modifier.align(Alignment.Center).size(28.dp))
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(d.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("Episode ${d.ep} • ${d.quality}", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        when (d.status) {
                            Downloads.DOWNLOADING -> {
                                val p = if (d.total > 0) (d.bytes.toFloat() / d.total).coerceIn(0f, 1f) else 0f
                                if (d.total > 0) LinearProgressIndicator({ p }, Modifier.fillMaxWidth(), color = Gold) else LinearProgressIndicator(Modifier.fillMaxWidth(), color = Gold)
                                Text("Mengunduh… ${size(d.bytes)}${if (d.total > 0) " / ${size(d.total)}" else ""}", fontSize = 10.sp, color = Color.White.copy(alpha = .6f))
                            }
                            Downloads.FAILED -> Text("Gagal • ${size(d.bytes)} terunduh", fontSize = 10.sp, color = MaterialTheme.colorScheme.error)
                            else -> {
                                val h = hist.firstOrNull { it.optString("anime_id") == d.animeId && it.optString("episode_index") == d.ep }
                                val durSec = if (d.duration > 0) d.duration / 1000.0 else (h?.optDouble("duration", 0.0) ?: 0.0)
                                val cur = h?.optDouble("current_time", 0.0) ?: 0.0
                                val pct = if (durSec > 0) (cur / durSec).coerceIn(0.0, 1.0) else 0.0
                                Text("Durasi: ${if (durSec > 0) clockSec(durSec) else "--:--"} • ${size(d.total.coerceAtLeast(d.bytes))}", fontSize = 10.sp, color = Color.White.copy(alpha = .6f))
                                if (cur > 0) {
                                    Text("Ditonton: ${clockSec(cur)} (${(pct * 100).toInt()}%)", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Gold)
                                    LinearProgressIndicator({ pct.toFloat() }, Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)), color = Gold, trackColor = Color(0x1AFFFFFF))
                                } else Text("Belum ditonton • siap offline", fontSize = 10.sp, color = Color.White.copy(alpha = .45f))
                            }
                        }
                    }
                    if (d.status == Downloads.FAILED) IconButton({ Downloads.retry(ctx, d.id) }) { Icon(Icons.Default.Refresh, "Coba lagi", tint = Gold) }
                    IconButton({ confirmDelete = d }) { Icon(Icons.Default.Delete, "Hapus", tint = Color.White.copy(alpha = .6f)) }
                }
            }
        }
        OutlinedButton({ runCatching { ctx.startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } },
            Modifier.fillMaxWidth().padding(vertical = 8.dp), shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, Gold.copy(alpha = .4f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Gold)) {
            Icon(Icons.Default.FolderOpen, null, Modifier.size(16.dp)); Spacer(Modifier.width(8.dp))
            Text("Buka folder Unduhan perangkat", fontSize = 12.sp, fontWeight = FontWeight.Black)
        }
    }
    confirmDelete?.let { d ->
        AlertDialog(onDismissRequest = { confirmDelete = null }, title = { Text("Hapus unduhan?") },
            text = { Text("${d.title} - Episode ${d.ep} (${d.quality}) akan dihapus dari aplikasi.") },
            confirmButton = { TextButton({ Downloads.remove(ctx, d.id); items = Downloads.list(ctx); confirmDelete = null }) { Text("Hapus", color = Gold) } },
            dismissButton = { TextButton({ confirmDelete = null }) { Text("Batal") } })
    }
}

@Composable
fun OfflinePlayerScreen(activity: Activity, id: String) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("nefusoft_app", Context.MODE_PRIVATE) }
    var curId by remember { mutableStateOf(id) }
    var fullscreen by remember { mutableStateOf(false) }
    var autoNext by remember { mutableStateOf(prefs.getBoolean("autonext", false)) }
    var toast by remember { mutableStateOf("") }
    val first = remember(id) { Downloads.get(ctx, id) }
    if (first == null || !File(first.file).exists()) { Empty("File unduhan tidak ditemukan"); return }
    // episode yang sudah diunduh untuk anime yang sama (urut nomor episode)
    val siblings = remember(id) {
        Downloads.list(ctx).filter { it.animeId == first.animeId && it.status == Downloads.DONE && File(it.file).exists() }
            .sortedBy { it.ep.toDoubleOrNull() ?: 0.0 }
    }
    val item = siblings.firstOrNull { it.id == curId } ?: first
    val pos = siblings.indexOfFirst { it.id == item.id }
    val hasPrev = pos > 0; val hasNext = pos in 0 until siblings.size - 1
    fun goPrev() { siblings.getOrNull(pos - 1)?.let { curId = it.id } }
    fun goNext() { siblings.getOrNull(pos + 1)?.let { curId = it.id } }
    val anime = remember(item.animeId) { Anime(item.animeId, item.title, item.poster, item.poster, "", "") }
    val srv = remember(item.id) { Server(Uri.fromFile(File(item.file)).toString(), item.quality, "direct") }
    val startAt = remember(item.id) {
        Store.historyFor(ctx, item.animeId)?.takeIf { it.optString("episode_index") == item.ep }?.optDouble("current_time", 0.0)?.let { (it * 1000).toLong() } ?: 0L
    }

    LaunchedEffect(toast) { if (toast.isNotEmpty()) { delay(3000); toast = "" } }
    LaunchedEffect(fullscreen) {
        activity.requestedOrientation = if (fullscreen) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val c = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        if (fullscreen) c.hide(WindowInsetsCompat.Type.systemBars()) else c.show(WindowInsetsCompat.Type.systemBars())
    }
    DisposableEffect(Unit) { onDispose {
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        WindowCompat.getInsetsController(activity.window, activity.window.decorView).show(WindowInsetsCompat.Type.systemBars())
    } }
    BackHandler(fullscreen) { fullscreen = false }

    Box(Modifier.fillMaxSize().background(Bg)) {
        Column(Modifier.fillMaxSize()) {
            VideoPlayer(
                server = srv, servers = listOf(srv), onSelect = {}, startAt = startAt, fullscreen = fullscreen,
                onFullscreen = { fullscreen = !fullscreen }, title = item.title, typeBadge = "OFFLINE", epKey = item.id,
                onProgress = { cur, dur -> Store.saveHistory(ctx, anime, item.epId.ifEmpty { item.id }, item.ep, cur, dur) },
                onEnded = { if (autoNext) goNext() }, onToast = { toast = it },
                modifier = if (fullscreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth().aspectRatio(16f / 9f),
            )
            if (!fullscreen) RevealColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    Text(item.title, fontSize = 18.sp, fontWeight = FontWeight.Black)
                    Text("Episode ${item.ep} • ${item.quality} • Offline", color = Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton({ goPrev() }, Modifier.weight(1f).height(56.dp), enabled = hasPrev, shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = if (hasPrev) .2f else .08f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White, disabledContentColor = Color.White.copy(alpha = .3f))) {
                            Icon(Icons.Default.ChevronLeft, null); Text("Episode Sebelumnya", fontSize = 12.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, lineHeight = 14.sp)
                        }
                        OutlinedButton({ goNext() }, Modifier.weight(1f).height(56.dp), enabled = hasNext, shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Gold.copy(alpha = if (hasNext) .4f else .15f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Gold, disabledContentColor = Gold.copy(alpha = .3f))) {
                            Text("Episode Selanjutnya", fontSize = 12.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, lineHeight = 14.sp); Icon(Icons.Default.ChevronRight, null)
                        }
                    }
                }
                item {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .border(1.dp, if (autoNext) Gold.copy(alpha = .4f) else Color.White.copy(alpha = .2f), RoundedCornerShape(12.dp))
                        .clickable { autoNext = !autoNext; prefs.edit().putBoolean("autonext", autoNext).apply() }.padding(vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.FastForward, null, tint = if (autoNext) Gold else Color.White.copy(alpha = .6f))
                            Text("AUTONEXT ${if (autoNext) "ON" else "OFF"}", fontSize = 15.sp, fontWeight = FontWeight.Black, color = if (autoNext) Gold else Color.White.copy(alpha = .6f))
                        }
                        Text("hidupkan untuk memutar otomatis episode selanjutnya", fontSize = 10.sp, fontWeight = FontWeight.Bold,
                            color = if (autoNext) Gold.copy(alpha = .7f) else Color.White.copy(alpha = .4f))
                    }
                }
                item {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(GlassFill).padding(16.dp)) {
                        Text("EPISODE TERUNDUH", fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        Spacer(Modifier.height(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            siblings.chunked(6).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    row.forEach { d ->
                                        val on = d.id == item.id
                                        Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(4.dp)).background(if (on) Gold else Bg).clickable { curId = d.id }, Alignment.Center) {
                                            Text(d.ep, fontWeight = FontWeight.Black, fontSize = 12.sp, color = if (on) Color.Black else Color.White.copy(alpha = .6f))
                                        }
                                    }
                                    repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (toast.isNotEmpty()) Text(toast, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 56.dp).clip(RoundedCornerShape(50)).background(Gold).padding(horizontal = 24.dp, vertical = 12.dp),
            color = Color.Black, fontWeight = FontWeight.Black, fontSize = 12.sp)
    }
}
