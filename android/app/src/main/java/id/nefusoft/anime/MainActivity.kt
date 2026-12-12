package id.nefusoft.anime

import android.Manifest
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import id.nefusoft.anime.notify.Notifier
import id.nefusoft.anime.notify.UpdateWorker
import id.nefusoft.anime.ui.*

private data class Dest(val route: String, val label: String, val icon: ImageVector)
private val DESTS = listOf(
    Dest("home", "Home", Icons.Default.Home), Dest("donghua", "Donghua", Icons.Default.SmartDisplay),
    Dest("manga", "Manga", Icons.Default.MenuBook), Dest("settings", "Setting", Icons.Default.Settings),
    Dest("favorites", "Favorit", Icons.Default.Favorite), Dest("explore", "Explore", Icons.Default.Search),
    Dest("history", "History", Icons.Default.History), Dest("ongoing", "Ongoing", Icons.Default.PlayCircle),
    Dest("schedule", "Schedule", Icons.Default.CalendarMonth),
)

class MainActivity : ComponentActivity() {
    private val pendingRoute = androidx.compose.runtime.mutableStateOf<String?>(null)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent); setIntent(intent)
        pendingRoute.value = intent.getStringExtra("route") // notifikasi diketuk saat aplikasi sudah terbuka
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notifier.createChannels(this)
        UpdateWorker.schedule(this)
        if (System.currentTimeMillis() - id.nefusoft.anime.notify.NotifPrefs.lastCheck(this) > 10 * 60 * 1000) UpdateWorker.runNow(this)
        if (Build.VERSION.SDK_INT >= 33) {
            registerForActivityResult(ActivityResultContracts.RequestPermission()) { }.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        pendingRoute.value = intent.getStringExtra("route")
        setContent { NefuTheme { App(this, pendingRoute) } }
    }
}

@Composable
fun App(activity: ComponentActivity, pendingRoute: androidx.compose.runtime.MutableState<String?>) {
    val nav = rememberNavController()
    LaunchedEffect(pendingRoute.value) {
        pendingRoute.value?.let { r ->
            pendingRoute.value = null
            if (r == "update") id.nefusoft.anime.update.AppUpdater.check(activity, force = true) // dari notifikasi: tampilkan popup update
            else runCatching { nav.navigate(r) }
        }
    }
    LaunchedEffect(Unit) { if (id.nefusoft.anime.update.AppUpdater.shouldCheckOnLaunch(activity)) id.nefusoft.anime.update.AppUpdater.check(activity, force = false) }
    UpdateDialogHost()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route ?: "home"
    val watching = route.startsWith("anime/") || route.startsWith("manga/read") || route.startsWith("offline/")
    val open: (String) -> Unit = { nav.navigate("anime/$it") }
    fun go(r: String) = nav.navigate(r) { popUpTo("home"); launchSingleTop = true }

    val navItems = remember { DESTS.map { GlassItem(it.label, it.icon) } }
    val selectedIdx = DESTS.indexOfFirst { route.startsWith(it.route) }
    val navReserve = 86.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(Modifier.fillMaxSize().background(Bg).ambientGlow()) {
      Column(Modifier.fillMaxSize()) {
        if (!watching) TopBar({ go("explore") }, { nav.navigate("downloads") { launchSingleTop = true } }, { go("settings") })
        Box(Modifier.weight(1f).fillMaxWidth()) {
        NavHost(nav, "home", Modifier.fillMaxSize().padding(bottom = if (watching) 0.dp else navReserve)) {
            composable("home") { HomeScreen(open) { r -> go(r) } }
            composable("explore?q={q}", listOf(navArgument("q") { type = NavType.StringType; defaultValue = "" })) {
                ExploreScreen(it.arguments?.getString("q") ?: "", open)
            }
            composable("ongoing") { OngoingScreen(open) }
            composable("schedule") { ScheduleScreen(open) }
            composable("favorites") { FavoritesScreen(activity, open) }
            composable("history") { HistoryScreen(activity) { id, ep -> nav.navigate("anime/$id?ep=${Uri.encode(ep)}") } }
            composable("settings") { SettingsScreen(activity) }
            composable("downloads") { DownloadsScreen { id -> nav.navigate("offline/${Uri.encode(id)}") } }
            composable("offline/{id}") { OfflinePlayerScreen(activity, it.arguments!!.getString("id")!!) }
            composable("manga") { MangaHomeScreen { nav.navigate("manga/detail/${Uri.encode(it)}") } }
            composable("manga/detail/{slug}") {
                val slug = it.arguments!!.getString("slug")!!
                MangaDetailScreen(slug) { ch -> nav.navigate("manga/read/${Uri.encode(slug)}/${Uri.encode(ch)}") }
            }
            composable("manga/read/{slug}/{ch}") {
                val slug = it.arguments!!.getString("slug")!!
                MangaReaderScreen(slug, it.arguments!!.getString("ch")!!) { ch ->
                    nav.navigate("manga/read/${Uri.encode(slug)}/${Uri.encode(ch)}") { popUpTo("manga/detail/{slug}") }
                }
            }
            composable("donghua/latest?url={url}", listOf(navArgument("url") { type = NavType.StringType })) {
                DonghuaLatestScreen(it.arguments!!.getString("url")!!) { ep, series ->
                    nav.navigate("donghua/watch?url=${Uri.encode(ep)}&series=${Uri.encode(series)}") { popUpTo("donghua/latest?url={url}") { inclusive = true } }
                }
            }
            composable("donghua") { DonghuaHomeScreen { nav.navigate("donghua/detail?url=${Uri.encode(it)}") } }
            composable("donghua/detail?url={url}", listOf(navArgument("url") { type = NavType.StringType })) {
                val url = it.arguments!!.getString("url")!!
                DonghuaDetailScreen(url) { ep, series -> nav.navigate("donghua/watch?url=${Uri.encode(ep)}&series=${Uri.encode(series)}") }
            }
            composable("donghua/watch?url={url}&series={series}", listOf(navArgument("url") { type = NavType.StringType },
                navArgument("series") { type = NavType.StringType; defaultValue = "" })) {
                val url = it.arguments!!.getString("url")!!; val series = it.arguments?.getString("series") ?: ""
                DonghuaWatchScreen(url, series) { ep -> nav.navigate("donghua/watch?url=${Uri.encode(ep)}&series=${Uri.encode(series)}") { popUpTo("donghua/detail?url={url}") } }
            }
            composable("anime/{id}?ep={ep}", listOf(navArgument("id") { type = NavType.StringType },
                navArgument("ep") { type = NavType.StringType; nullable = true; defaultValue = null })) {
                WatchScreen(it.arguments!!.getString("id")!!, it.arguments?.getString("ep"), activity, open) { nav.navigate("downloads") { launchSingleTop = true } }
            }
        }
        }
      }
      if (!watching) GlassNavBar(navItems, selectedIdx, { go(DESTS[it].route) },
          Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 10.dp))
    }
}

@Composable
private fun TopBar(search: () -> Unit, downloads: () -> Unit, profile: () -> Unit) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.nefusoft), "NefuSoft", Modifier.size(40.dp))
        Text("NefuSoft", fontWeight = FontWeight.Black, fontSize = 18.sp, modifier = Modifier.padding(start = 8.dp))
        Spacer(Modifier.weight(1f))
        GlassIconButton(Icons.Default.Search, "Cari", search)
        Spacer(Modifier.width(8.dp))
        GlassIconButton(Icons.Default.Download, "Unduhan", downloads)
        Spacer(Modifier.width(8.dp))
        GlassIconButton(Icons.Default.Settings, "Pengaturan", profile)
    }
}
