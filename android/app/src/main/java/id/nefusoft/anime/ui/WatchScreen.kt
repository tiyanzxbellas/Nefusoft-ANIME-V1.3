package id.nefusoft.anime.ui

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import id.nefusoft.anime.data.*
import kotlinx.coroutines.delay

private fun Server.isDirect() = type == "direct" && !link.contains("embed=true")
private fun fmt(ms: Long): String { val s = ms / 1000; return "%d:%02d".format(s / 60, s % 60) }

@Composable
fun WatchScreen(animeId: String, startEp: String?, activity: Activity, open: (String) -> Unit) {
    val ctx = LocalContext.current
    var detail by remember { mutableStateOf<Detail?>(null) }
    var epId by remember { mutableStateOf(startEp) }
    var servers by remember { mutableStateOf<List<Server>>(emptyList()) }
    var selected by remember { mutableStateOf<Server?>(null) }
    var fav by remember { mutableStateOf(Store.isFavorite(ctx, animeId)) }
    var recs by remember { mutableStateOf<List<Anime>>(emptyList()) }
    var fullscreen by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }

    LaunchedEffect(animeId) {
        detail = runCatching { Api.detail(animeId) }.getOrNull()
        recs = runCatching { Api.popular(1).take(8) }.getOrDefault(emptyList())
        if (epId == null) epId = Store.historyFor(ctx, animeId)?.optString("episode_id")?.takeIf { it.isNotEmpty() }
            ?: detail?.episodes?.lastOrNull()?.id
    }
    LaunchedEffect(epId) {
        val id = epId ?: return@LaunchedEffect
        servers = emptyList(); selected = null
        servers = runCatching { Api.servers(id) }.getOrDefault(emptyList())
        selected = servers.firstOrNull { it.quality == "720p" && it.isDirect() } ?: servers.firstOrNull { it.quality == "720p" } ?: servers.firstOrNull()
    }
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

    val d = detail ?: return Loading()
    val eps = d.episodes
    val currentEp = eps.firstOrNull { it.id == epId }
    val startAt = remember(epId) {
        Store.historyFor(ctx, animeId)?.takeIf { it.optString("episode_id") == epId }?.optDouble("current_time", 0.0)?.let { (it * 1000).toLong() } ?: 0L
    }

    Column(Modifier.fillMaxSize().background(Bg)) {
        VideoPlayer(
            server = selected, servers = servers, onSelect = { selected = it }, startAt = startAt, fullscreen = fullscreen,
            onFullscreen = { fullscreen = !fullscreen },
            onProgress = { cur, dur -> if (dur > 0 && epId != null) Store.saveHistory(ctx, d.anime, epId!!, currentEp?.index ?: "1", cur, dur) },
            onEnded = { val i = eps.indexOfFirst { it.id == epId }; eps.getOrNull(i - 1)?.let { epId = it.id } }, // auto-next
            modifier = if (fullscreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth().aspectRatio(16f / 9f),
        )
        if (!fullscreen) LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Text(d.anime.title, fontSize = 20.sp, fontWeight = FontWeight.Black)
                Text("Episode ${currentEp?.index ?: "-"}", color = Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Badge(d.anime.type); Badge(d.anime.status)
                    Spacer(Modifier.weight(1f))
                    IconButton({ fav = Store.toggleFavorite(ctx, d.anime) }) {
                        Icon(if (fav) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Favorit", tint = Gold) }
                    IconButton({
                        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, "Tonton ${d.anime.title} - NefuSoft"), "Bagikan"))
                    }) { Icon(Icons.Default.Share, "Bagikan", tint = Color.White) }
                }
            }
            if (d.anime.genre.isNotEmpty()) item { Text(d.anime.genre.replace(",", " • "), fontSize = 11.sp, color = Color.White.copy(alpha = .6f)) }
            item {
                Text(d.anime.synopsis, fontSize = 12.sp, color = Color.White.copy(alpha = .7f), maxLines = if (expanded) Int.MAX_VALUE else 4,
                    modifier = Modifier.clickable { expanded = !expanded })
            }
            item { Text("Daftar Episode", fontWeight = FontWeight.Black, fontSize = 16.sp) }
            items(eps.reversed().chunked(6)) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { ep ->
                        val on = ep.id == epId
                        Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(4.dp))
                            .background(if (on) Gold else Color(0xFF0A0A0C)).clickable { epId = ep.id }, Alignment.Center) {
                            Text(ep.index, fontWeight = FontWeight.Black, fontSize = 12.sp, color = if (on) Color.Black else Color.White.copy(alpha = .6f))
                        }
                    }
                    repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (recs.isNotEmpty()) {
                item { Text("Rekomendasi", fontWeight = FontWeight.Black, fontSize = 16.sp) }
                item { LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) { items(recs) { PosterCard(it, Modifier.width(104.dp)) { open(it.id) } } } }
            }
        }
    }
}

@Composable
private fun VideoPlayer(
    server: Server?, servers: List<Server>, onSelect: (Server) -> Unit, startAt: Long, fullscreen: Boolean,
    onFullscreen: () -> Unit, onProgress: (Double, Double) -> Unit, onEnded: () -> Unit, modifier: Modifier,
) {
    val ctx = LocalContext.current
    val player = remember { ExoPlayer.Builder(ctx).build() }
    val endedCb by rememberUpdatedState(onEnded)
    val progressCb by rememberUpdatedState(onProgress)
    var playing by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(true) }
    var pos by remember { mutableLongStateOf(0L) }
    var dur by remember { mutableLongStateOf(0L) }
    var seeking by remember { mutableStateOf<Float?>(null) }
    var showControls by remember { mutableStateOf(true) }
    var speed by remember { mutableFloatStateOf(1f) }
    var speedMenu by remember { mutableStateOf(false) }
    var qualityMenu by remember { mutableStateOf(false) }

    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) { buffering = state == Player.STATE_BUFFERING; if (state == Player.STATE_ENDED) endedCb() }
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
        }
        player.addListener(l)
        onDispose { player.removeListener(l); player.release() }
    }
    LaunchedEffect(server, startAt) {
        if (server != null && server.isDirect()) {
            player.setMediaItem(MediaItem.fromUri(server.link)); player.prepare()
            if (startAt > 5000) player.seekTo(startAt)
            player.setPlaybackSpeed(speed); player.playWhenReady = true
        } else player.stop()
    }
    LaunchedEffect(player) {
        var tick = 0
        while (true) {
            delay(1000)
            pos = player.currentPosition; dur = player.duration.coerceAtLeast(0)
            if (player.isPlaying && ++tick % 5 == 0) progressCb(pos / 1000.0, dur / 1000.0)
        }
    }
    LaunchedEffect(showControls, playing) { if (showControls && playing) { delay(3000); showControls = false } }

    Box(modifier.background(Color.Black).clickable { showControls = !showControls }) {
        AndroidView({ PlayerView(it).apply { this.player = player; useController = false } }, Modifier.fillMaxSize())
        if (buffering && server?.isDirect() == true) CircularProgressIndicator(Modifier.align(Alignment.Center), color = Gold)
        if (server == null) Text("Memuat server…", Modifier.align(Alignment.Center), color = Color.White.copy(alpha = .6f))
        else if (!server.isDirect()) Column(Modifier.align(Alignment.Center).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Server ini berupa embed. Pilih server lain atau buka di browser.", fontSize = 12.sp, color = Color.White.copy(alpha = .7f))
            OutlinedButton({ ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(server.link))) }, Modifier.padding(top = 8.dp)) { Text("Buka di browser") }
        }
        if (showControls) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .35f))) {
            Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0)) }) { Icon(Icons.Default.Replay10, "-10 detik", tint = Color.White, modifier = Modifier.size(36.dp)) }
                IconButton({ if (player.isPlaying) player.pause() else player.play() }, Modifier.size(56.dp)) {
                    Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, "Play/Pause", tint = Gold, modifier = Modifier.size(48.dp)) }
                IconButton({ player.seekTo(player.currentPosition + 10_000) }) { Icon(Icons.Default.Forward10, "+10 detik", tint = Color.White, modifier = Modifier.size(36.dp)) }
            }
            Column(Modifier.align(Alignment.BottomCenter).padding(horizontal = 8.dp)) {
                Slider(seeking ?: if (dur > 0) pos.toFloat() / dur else 0f, { seeking = it; pos = (it * dur).toLong() },
                    onValueChangeFinished = { seeking?.let { player.seekTo((it * dur).toLong()) }; seeking = null },
                    colors = SliderDefaults.colors(thumbColor = Gold, activeTrackColor = Gold))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${fmt(pos)} / ${fmt(dur)}", fontSize = 11.sp, color = Color.White)
                    Spacer(Modifier.weight(1f))
                    Box {
                        TextButton({ speedMenu = true }) { Text("${speed}x", color = Gold, fontSize = 12.sp) }
                        DropdownMenu(speedMenu, { speedMenu = false }) {
                            listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { s ->
                                DropdownMenuItem({ Text("${s}x") }, { speed = s; player.setPlaybackSpeed(s); speedMenu = false })
                            }
                        }
                    }
                    Box {
                        TextButton({ qualityMenu = true }) { Text(server?.quality?.ifEmpty { "Auto" } ?: "Auto", color = Gold, fontSize = 12.sp) }
                        DropdownMenu(qualityMenu, { qualityMenu = false }) {
                            servers.forEach { s -> DropdownMenuItem({ Text(s.quality.ifEmpty { s.type } + if (s.isDirect()) "" else " (embed)") }, { onSelect(s); qualityMenu = false }) }
                        }
                    }
                    IconButton(onFullscreen) { Icon(if (fullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen, "Layar penuh", tint = Color.White) }
                }
            }
        }
    }
}
