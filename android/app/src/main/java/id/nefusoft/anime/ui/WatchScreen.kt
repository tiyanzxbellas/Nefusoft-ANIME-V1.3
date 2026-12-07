package id.nefusoft.anime.ui

import android.Manifest
import android.app.Activity
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import id.nefusoft.anime.NativeBridge
import id.nefusoft.anime.data.*
import kotlinx.coroutines.delay

private fun Server.isDirect() = type == "direct" && !link.contains("embed=true")
private fun fmt(ms: Long): String { val s = ms / 1000; return "%d:%02d".format(s / 60, s % 60) }
private const val SITE = "https://nefusoft2.tiyan.my.id"

private fun openUrl(ctx: Context, url: String) = runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

/** Unduh episode (sama seperti tombol Download di web), disimpan ke folder Download. */
private fun downloadEpisode(ctx: Context, s: Server, title: String, epNum: String, toast: (String) -> Unit) {
    if (!s.isDirect()) { toast("Server ini embed, dibuka di browser"); openUrl(ctx, s.link); return }
    if (Build.VERSION.SDK_INT < 29 && ctx.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
        (ctx as? Activity)?.requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), 77)
        toast("Izinkan penyimpanan lalu tekan unduh lagi"); return
    }
    val name = "$title - Episode $epNum (${s.quality}).mp4".replace(Regex("[\\\\/:*?\"<>|]"), "")
    runCatching {
        val req = DownloadManager.Request(Uri.parse(s.link)).setTitle(name).setDescription("NefuSoft Anime")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
        ctx.getSystemService(DownloadManager::class.java).enqueue(req)
    }.onSuccess { toast("Mulai mengunduh ${s.quality}…") }.onFailure { toast("Gagal mengunduh") }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WatchScreen(animeId: String, startEp: String?, activity: Activity, open: (String) -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("nefusoft_app", Context.MODE_PRIVATE) }
    var detail by remember { mutableStateOf<Detail?>(null) }
    var epId by remember { mutableStateOf(startEp) }
    var servers by remember { mutableStateOf<List<Server>>(emptyList()) }
    var selected by remember { mutableStateOf<Server?>(null) }
    var fav by remember { mutableStateOf(Store.isFavorite(ctx, animeId)) }
    var recs by remember { mutableStateOf<List<Anime>>(emptyList()) }
    var fullscreen by remember { mutableStateOf(false) }
    var autoNext by remember { mutableStateOf(prefs.getBoolean("autonext", false)) }
    var toast by remember { mutableStateOf("") }

    LaunchedEffect(toast) { if (toast.isNotEmpty()) { delay(3000); toast = "" } }
    LaunchedEffect(animeId) {
        detail = runCatching { Api.detail(animeId) }.getOrNull()
        recs = runCatching { Api.popular(1).take(10) }.getOrDefault(emptyList())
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

    val d = detail ?: return WatchSkeleton()
    val a = d.anime
    val eps = d.episodes
    val epIndex = eps.indexOfFirst { it.id == epId }
    val currentEp = eps.getOrNull(epIndex)
    val epNum = currentEp?.index ?: "-"
    val startAt = remember(epId) {
        Store.historyFor(ctx, animeId)?.takeIf { it.optString("episode_id") == epId }?.optDouble("current_time", 0.0)?.let { (it * 1000).toLong() } ?: 0L
    }
    val shareText = "Tonton ${a.title} di NefuSoft, Gratis & Tanpa Iklan !!"
    val shareUrl = "$SITE/anime/${a.id}-${NativeBridge.slug(a.title)}"
    fun share(platform: String) {
        val t = Uri.encode(shareText); val u = Uri.encode(shareUrl)
        when (platform) {
            "copy" -> { (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("NefuSoft", "$shareText \n\n$shareUrl")); toast = "Tautan berhasil disalin!" }
            "api" -> ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "$shareText\n\nLink: $shareUrl"), "Bagikan"))
            "fb" -> openUrl(ctx, "https://www.facebook.com/sharer/sharer.php?u=$u")
            "x" -> openUrl(ctx, "https://twitter.com/intent/tweet?url=$u&text=$t")
            "tg" -> openUrl(ctx, "https://t.me/share/url?url=$u&text=$t")
            "wa" -> openUrl(ctx, "https://wa.me/?text=${Uri.encode("$shareText $shareUrl")}")
        }
    }
    fun goPrev() { eps.getOrNull(epIndex + 1)?.let { epId = it.id } }
    fun goNext() { eps.getOrNull(epIndex - 1)?.let { epId = it.id } }

    Box(Modifier.fillMaxSize().background(Bg)) {
        Column(Modifier.fillMaxSize()) {
            VideoPlayer(
                server = selected, servers = servers, onSelect = { selected = it }, startAt = startAt, fullscreen = fullscreen,
                onFullscreen = { fullscreen = !fullscreen }, title = a.title, typeBadge = a.type, epKey = epId ?: "",
                onProgress = { cur, dur -> if (dur > 0 && epId != null) Store.saveHistory(ctx, a, epId!!, epNum, cur, dur) },
                onEnded = { if (autoNext) goNext() },
                onToast = { toast = it },
                modifier = if (fullscreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth().aspectRatio(16f / 9f),
            )
            if (!fullscreen) LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // PILIH SERVER / RESOLUSI
                if (servers.isNotEmpty()) item {
                    Card16 {
                        Text("PILIH SERVER / RESOLUSI", fontSize = 10.sp, fontWeight = FontWeight.Black, color = Color.White.copy(alpha = .4f), letterSpacing = 1.sp)
                        Spacer(Modifier.height(12.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            servers.forEach { s ->
                                val on = selected == s
                                Text(s.quality.ifEmpty { s.type }, fontSize = 12.sp, fontWeight = FontWeight.Black, color = if (on) Color.Black else Color.White.copy(alpha = .8f),
                                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (on) Gold else Color.White.copy(alpha = .05f))
                                        .clickable { selected = s }.padding(horizontal = 16.dp, vertical = 8.dp))
                            }
                        }
                    }
                }
                // Episode sebelumnya / selanjutnya
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val hasPrev = epIndex in 0 until eps.size - 1; val hasNext = epIndex > 0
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
                // AutoNext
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
                // Sebarkan keseruan
                item {
                    Card16 {
                        Text("SEBARKAN KESERUAN INI!", fontSize = 14.sp, fontWeight = FontWeight.Black)
                        Text("Bagikan keseruan nonton anime ini ke teman-temanmu!", fontSize = 11.sp, color = Color.White.copy(alpha = .6f), modifier = Modifier.padding(top = 2.dp, bottom = 12.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("api" to "Bagikan", "copy" to "Salin Link", "wa" to "WhatsApp", "tg" to "Telegram", "x" to "X", "fb" to "Facebook").forEach { (k, label) ->
                                Text(label, fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color.White,
                                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = .08f)).clickable { share(k) }.padding(horizontal = 14.dp, vertical = 9.dp))
                            }
                        }
                    }
                }
                // Daftar Episode
                item { Card16 {
                    Text("DAFTAR EPISODE", fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    Spacer(Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        eps.reversed().chunked(6).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { ep ->
                                    val on = ep.id == epId
                                    Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(4.dp)).background(if (on) Gold else Bg).clickable { epId = ep.id }, Alignment.Center) {
                                        Text(ep.index, fontWeight = FontWeight.Black, fontSize = 12.sp, color = if (on) Color.Black else Color.White.copy(alpha = .6f))
                                    }
                                }
                                repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                } }
                // Info anime (poster + judul + chip + sinopsis + Studio/Tahun/Genre/Tayang)
                item {
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(CardBg)) {
                        AsyncImage(a.cover.ifEmpty { a.poster }, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop, alpha = .2f)
                        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, CardBg.copy(alpha = .9f), CardBg))))
                        Column(Modifier.padding(24.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            AsyncImage(a.poster, a.title, Modifier.width(128.dp).aspectRatio(3f / 4.2f).clip(RoundedCornerShape(4.dp)), contentScale = ContentScale.Crop)
                            Spacer(Modifier.height(16.dp))
                            Text(a.title, fontSize = 20.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, lineHeight = 24.sp)
                            if (a.synonyms.isNotEmpty()) Text(a.synonyms.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = .5f),
                                textAlign = TextAlign.Center, letterSpacing = 1.sp, modifier = Modifier.padding(top = 6.dp))
                            Spacer(Modifier.height(16.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (a.type.isNotEmpty()) Chip(a.type.uppercase(), Gold, Color.Black)
                                if (a.status.isNotEmpty()) Chip(a.status.uppercase(), Color.White.copy(alpha = .1f), Color.White.copy(alpha = .8f))
                                if (a.airedStart.isNotEmpty()) Chip(a.airedStart.uppercase(), Color.White.copy(alpha = .1f), Color.White.copy(alpha = .8f))
                                if (a.favorites.isNotEmpty()) Chip("★ ${a.favorites}", Color(0x1AFBBF24), Color(0xFFFBBF24))
                                Row(Modifier.clip(RoundedCornerShape(2.dp)).background(if (fav) Color(0x33EF4444) else Color.White.copy(alpha = .05f))
                                    .clickable { fav = Store.toggleFavorite(ctx, a) }.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(if (fav) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null, tint = if (fav) Color(0xFFF87171) else Color.White, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (fav) "FAVORIT" else "TAMBAH FAVORIT", fontSize = 9.sp, fontWeight = FontWeight.Black, color = if (fav) Color(0xFFF87171) else Color.White, letterSpacing = 1.sp)
                                }
                            }
                            Spacer(Modifier.height(20.dp))
                            Text(a.synopsis.ifEmpty { "Sinopsis belum tersedia." }, fontSize = 12.sp, lineHeight = 19.sp, color = Color.White.copy(alpha = .7f), fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(24.dp))
                            InfoRow("Studio", a.studio.ifEmpty { "?" }); InfoRow("Tahun", a.year.ifEmpty { "?" })
                            InfoRow("Genre", a.genre.replace(",", ", ").ifEmpty { "?" }, Gold); InfoRow("Tayang", a.day.ifEmpty { "?" })
                        }
                    }
                }
                // Download
                if (servers.isNotEmpty()) item {
                    Card16 {
                        Text("DOWNLOAD EPISODE $epNum", fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        Text("PILIH RESOLUSI VIDEO", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = .5f), letterSpacing = 1.sp, modifier = Modifier.padding(top = 2.dp, bottom = 12.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            servers.forEach { s ->
                                Row(Modifier.clip(RoundedCornerShape(2.dp)).background(Bg).border(1.dp, Color.White.copy(alpha = .1f), RoundedCornerShape(2.dp))
                                    .clickable { downloadEpisode(ctx, s, a.title, epNum) { toast = it } }.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Download, null, tint = Color.White, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(6.dp))
                                    Text(s.quality.ifEmpty { s.type }, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                                }
                            }
                        }
                        OutlinedButton({ runCatching { ctx.startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } },
                            Modifier.padding(top = 14.dp).fillMaxWidth(), shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, Gold.copy(alpha = .4f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Gold)) {
                            Icon(Icons.Default.FolderOpen, null, Modifier.size(16.dp)); Spacer(Modifier.width(8.dp)); Text("Buka Halaman Unduhan", fontSize = 12.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
                if (recs.isNotEmpty()) {
                    item { Text("REKOMENDASI LAINNYA", fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp) }
                    item { LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) { items(recs) { PosterCard(it, Modifier.width(104.dp)) { open(it.id) } } } }
                }
            }
        }
        if (toast.isNotEmpty()) Text(toast, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 56.dp).clip(RoundedCornerShape(50)).background(Gold).padding(horizontal = 24.dp, vertical = 12.dp),
            color = Color.Black, fontWeight = FontWeight.Black, fontSize = 12.sp)
    }
}

@Composable private fun Card16(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CardBg).border(1.dp, Color.White.copy(alpha = .05f), RoundedCornerShape(12.dp)).padding(16.dp), content = content)

@Composable private fun Chip(text: String, bg: Color, fg: Color) =
    Text(text, fontSize = 9.sp, fontWeight = FontWeight.Black, color = fg, letterSpacing = 1.sp,
        modifier = Modifier.clip(RoundedCornerShape(2.dp)).background(bg).padding(horizontal = 10.dp, vertical = 4.dp))

@Composable private fun InfoRow(label: String, value: String, valueColor: Color = Color.White.copy(alpha = .9f)) = Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
    Row(Modifier.fillMaxWidth()) {
        Text(label.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Black, color = Color.White.copy(alpha = .4f), letterSpacing = 1.sp, modifier = Modifier.width(96.dp))
        Text(value, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = valueColor, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
    Spacer(Modifier.height(8.dp)); Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .05f)))
}

@Composable
private fun VideoPlayer(
    server: Server?, servers: List<Server>, onSelect: (Server) -> Unit, startAt: Long, fullscreen: Boolean,
    onFullscreen: () -> Unit, title: String, typeBadge: String, epKey: String,
    onProgress: (Double, Double) -> Unit, onEnded: () -> Unit, onToast: (String) -> Unit, modifier: Modifier,
) {
    val ctx = LocalContext.current
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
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
    var skipIntro by remember(epKey) { mutableStateOf(true) } // 'intro' <-> 'outro' bergantian, reset tiap ganti episode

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
        if (server == null) SkeletonBox(Modifier.fillMaxSize(), 0.dp)
        else if (!server.isDirect()) Column(Modifier.align(Alignment.Center).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Server ini berupa embed. Pilih server lain atau buka di browser.", fontSize = 12.sp, color = Color.White.copy(alpha = .7f), textAlign = TextAlign.Center)
            OutlinedButton({ openUrl(ctx, server.link) }, Modifier.padding(top = 8.dp)) { Text("Buka di browser") }
        }
        if (showControls) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .35f))) {
            // judul + badge di atas (seperti web)
            Row(Modifier.align(Alignment.TopStart).padding(12.dp).fillMaxWidth(.85f), verticalAlignment = Alignment.CenterVertically) {
                if (typeBadge.isNotEmpty()) Text(typeBadge.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Black, color = Color.Black,
                    modifier = Modifier.clip(RoundedCornerShape(2.dp)).background(Gold).padding(horizontal = 8.dp, vertical = 3.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0)) }) { Icon(Icons.Default.Replay10, "-10 detik", tint = Color.White, modifier = Modifier.size(36.dp)) }
                IconButton({ if (player.isPlaying) player.pause() else player.play() }, Modifier.size(56.dp)) {
                    Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, "Play/Pause", tint = Gold, modifier = Modifier.size(48.dp)) }
                IconButton({ player.seekTo(player.currentPosition + 10_000) }) { Icon(Icons.Default.Forward10, "+10 detik", tint = Color.White, modifier = Modifier.size(36.dp)) }
            }
            // Lompat Intro / Outro: hanya saat landscape / layar penuh, sama seperti web
            if (landscape || fullscreen) Row(
                Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 78.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = .6f))
                    .border(1.dp, Gold.copy(alpha = .3f), RoundedCornerShape(50))
                    .clickable {
                        val d = if (player.duration > 0) player.duration else dur
                        player.seekTo(minOf(d, player.currentPosition + 80_000))
                        onToast(if (skipIntro) "Berhasil Melompati Intro 80 Detik" else "Berhasil Melompati Outro 80 Detik")
                        skipIntro = !skipIntro
                    }.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.FastForward, null, tint = Gold, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(6.dp))
                Text(if (skipIntro) "Lompat Intro" else "Lompat Outro", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Gold)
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
                            listOf(0.5f, 1f, 1.25f, 2f).forEach { s ->
                                DropdownMenuItem({ Text("${s}x", color = if (s == speed) Gold else Color.Unspecified) }, { speed = s; player.setPlaybackSpeed(s); speedMenu = false })
                            }
                        }
                    }
                    Box {
                        TextButton({ qualityMenu = true }) { Text(server?.quality?.ifEmpty { "AUTO" } ?: "AUTO", color = Gold, fontSize = 12.sp) }
                        DropdownMenu(qualityMenu, { qualityMenu = false }) {
                            servers.forEach { s -> DropdownMenuItem({ Text(s.quality.ifEmpty { s.type } + if (s.isDirect()) "" else " (embed)", color = if (s == server) Gold else Color.Unspecified) }, { onSelect(s); qualityMenu = false }) }
                        }
                    }
                    IconButton(onFullscreen) { Icon(if (fullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen, "Layar penuh", tint = Color.White) }
                }
            }
        }
    }
}
