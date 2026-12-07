package id.nefusoft.anime.ui

import android.app.Activity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import id.nefusoft.anime.NativeBridge
import id.nefusoft.anime.data.*
import id.nefusoft.anime.notify.*
import kotlinx.coroutines.launch

@Composable
private fun Poster(a: Anime, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.clickable(onClick = onClick)) {
        AsyncImage(a.poster, a.title, Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(10.dp)),
            contentScale = ContentScale.Crop)
        Text(a.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun HomeScreen(open: (String) -> Unit) {
    var ongoing by remember { mutableStateOf<List<Anime>>(emptyList()) }
    var popular by remember { mutableStateOf<List<Anime>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        runCatching { ongoing = Api.ongoing(); popular = Api.popular() }.onFailure { error = it.message }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("NefuSoft Anime", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary) }
        error?.let { item { Text("Gagal memuat: $it", color = MaterialTheme.colorScheme.error) } }
        item { Text("Sedang Tayang", style = MaterialTheme.typography.titleMedium) }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(ongoing) { Poster(it, { open(it.id) }, Modifier.width(110.dp)) }
            }
        }
        item { Text("Populer", style = MaterialTheme.typography.titleMedium) }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(popular) { Poster(it, { open(it.id) }, Modifier.width(110.dp)) }
            }
        }
    }
}

@Composable
fun SearchScreen(open: (String) -> Unit) {
    var q by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Anime>>(emptyList()) }
    LaunchedEffect(q) {
        if (q.length < 2) { results = emptyList(); return@LaunchedEffect }
        kotlinx.coroutines.delay(400) // debounce, seperti versi web
        results = runCatching { Api.search(q) }.getOrDefault(emptyList())
    }
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = { Text("Cari anime…") }, singleLine = true)
        Spacer(Modifier.height(12.dp))
        LazyVerticalGrid(GridCells.Adaptive(105.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(results) { Poster(it, { open(it.id) }) }
        }
    }
}

@Composable
fun DetailScreen(id: String, watch: (String) -> Unit) {
    var d by remember { mutableStateOf<Detail?>(null) }
    LaunchedEffect(id) { d = runCatching { Api.detail(id) }.getOrNull() }
    val detail = d ?: run { Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }; return }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { AsyncImage(detail.anime.cover, null, Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop) }
        item { Text(detail.anime.title, style = MaterialTheme.typography.titleLarge) }
        item { Text("${detail.anime.type} • ${detail.anime.status} • slug: ${NativeBridge.slug(detail.anime.title)}", style = MaterialTheme.typography.labelSmall) }
        item { Text(detail.anime.synopsis, style = MaterialTheme.typography.bodySmall) }
        item { Text("Episode", style = MaterialTheme.typography.titleMedium) }
        items(detail.episodes.chunked(5)) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { ep -> FilledTonalButton({ watch(ep.id) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.weight(1f)) { Text(ep.index) } }
                repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun PlayerScreen(episodeId: String) {
    val ctx = LocalContext.current
    var servers by remember { mutableStateOf<List<Server>>(emptyList()) }
    var selected by remember { mutableStateOf<Server?>(null) }
    LaunchedEffect(episodeId) {
        servers = runCatching { Api.servers(episodeId) }.getOrDefault(emptyList())
        selected = servers.firstOrNull { it.quality == "720p" } ?: servers.firstOrNull()
    }
    val player = remember { ExoPlayer.Builder(ctx).build() }
    DisposableEffect(Unit) { onDispose { player.release() } }
    LaunchedEffect(selected) { selected?.let { player.setMediaItem(MediaItem.fromUri(it.link)); player.prepare(); player.playWhenReady = true } }
    Column(Modifier.fillMaxSize()) {
        AndroidView({ PlayerView(it).apply { this.player = player } }, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
        if (servers.isEmpty()) Text("Memuat server…", Modifier.padding(16.dp))
        LazyRow(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(servers) { s -> FilterChip(selected == s, { selected = s }, { Text(s.quality.ifEmpty { s.type }) }) }
        }
    }
}

@Composable
fun AccountScreen(activity: androidx.activity.ComponentActivity) {
    var session by remember { mutableStateOf(Auth.saved(activity)) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        val s = session
        if (s == null) {
            Text("Masuk untuk menyimpan favorit & riwayat", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(16.dp))
            Button({ scope.launch { runCatching { Auth.signInWithGoogle(activity) }.onSuccess { session = it; error = null }.onFailure { error = it.message } } }) {
                Text("Masuk dengan Google")
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 12.dp)) }
        } else {
            AsyncImage(s.avatar, null, Modifier.size(80.dp).clip(RoundedCornerShape(40.dp)))
            Text(s.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp))
            Text(s.email, style = MaterialTheme.typography.bodySmall)
            Text("Level ${NativeBridge.level(0)}", Modifier.padding(top = 4.dp))
            OutlinedButton({ Auth.signOut(activity); session = null }, Modifier.padding(top = 16.dp)) { Text("Keluar") }
        }
        NotificationSettings(activity)
    }
}

@Composable
fun NotificationSettings(ctx: android.content.Context) {
    Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
        Text("Notifikasi pembaruan", style = MaterialTheme.typography.titleMedium)
        listOf(NotifPrefs.ANIME to "Anime (episode baru)", NotifPrefs.MANGA to "Manga (chapter baru)", NotifPrefs.DONGHUA to "Donghua (episode baru)")
            .forEach { (cat, label) ->
                var on by remember { mutableStateOf(NotifPrefs.enabled(ctx, cat)) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label)
                    Switch(on, { on = it; NotifPrefs.setEnabled(ctx, cat, it) })
                }
            }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            OutlinedButton({ UpdateWorker.runNow(ctx) }) { Text("Cek sekarang") }
            OutlinedButton({ Notifier.show(ctx, listOf(Update(NotifPrefs.ANIME, "Tes notifikasi", "Notifikasi NefuSoft berfungsi"))) }) { Text("Tes notifikasi") }
        }
        Text("Dicek otomatis tiap ±15 menit di latar belakang.", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
    }
}
