package id.nefusoft.anime.ui

import android.app.DownloadManager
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
    LaunchedEffect(Unit) { while (true) { items = Downloads.list(ctx); delay(1000) } } // progres hidup

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        SectionTitle("Unduhan", "Tersimpan di aplikasi • bisa ditonton offline")
        Spacer(Modifier.height(8.dp))
        if (items.isEmpty()) Box(Modifier.weight(1f)) { Empty("Belum ada unduhan di aplikasi.\nPilih \"Di Aplikasi\" saat mengunduh episode.") }
        else LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(items, key = { it.id }) { d ->
                val done = d.status == Downloads.DONE
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CardBg)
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
                            else -> Text("Siap ditonton offline • ${size(d.total.coerceAtLeast(d.bytes))}", fontSize = 10.sp, color = Color.White.copy(alpha = .6f))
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
fun OfflinePlayerScreen(id: String) {
    val ctx = LocalContext.current
    val item = remember(id) { Downloads.get(ctx, id) }
    if (item == null || !File(item.file).exists()) { Empty("File unduhan tidak ditemukan"); return }
    val player = remember { ExoPlayer.Builder(ctx).build().apply { setMediaItem(MediaItem.fromUri(Uri.fromFile(File(item.file)))); prepare(); playWhenReady = true } }
    DisposableEffect(Unit) { onDispose { player.release() } }
    Column(Modifier.fillMaxSize().background(Bg)) {
        AndroidView({ PlayerView(it).apply { this.player = player; useController = true } }, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(item.title, fontSize = 18.sp, fontWeight = FontWeight.Black)
            Text("Episode ${item.ep} • ${item.quality} • Offline", color = Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
    }
}
