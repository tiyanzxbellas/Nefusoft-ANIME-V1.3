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
import id.nefusoft.anime.data.Auth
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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notifier.createChannels(this)
        UpdateWorker.schedule(this)
        if (Build.VERSION.SDK_INT >= 33) {
            registerForActivityResult(ActivityResultContracts.RequestPermission()) { }.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent { NefuTheme { App(this) } }
    }
}

@Composable
fun App(activity: ComponentActivity) {
    val nav = rememberNavController()
    LaunchedEffect(Unit) { activity.intent.getStringExtra("anime_id")?.let { nav.navigate("anime/$it") } }
    val route = nav.currentBackStackEntryAsState().value?.destination?.route ?: "home"
    val watching = route.startsWith("anime/")
    val open: (String) -> Unit = { nav.navigate("anime/$it") }
    fun go(r: String) = nav.navigate(r) { popUpTo("home"); launchSingleTop = true }

    Scaffold(containerColor = Bg,
        topBar = { if (!watching) TopBar({ go("explore") }, { go("settings") }, Auth.saved(activity)?.avatar) },
        bottomBar = { if (!watching) BottomNav(route.substringBefore("?")) { go(it) } }) { pad ->
        NavHost(nav, "home", Modifier.padding(pad)) {
            composable("home") { HomeScreen(open) }
            composable("explore?q={q}", listOf(navArgument("q") { type = NavType.StringType; defaultValue = "" })) {
                ExploreScreen(it.arguments?.getString("q") ?: "", open)
            }
            composable("ongoing") { OngoingScreen(open) }
            composable("schedule") { ScheduleScreen(open) }
            composable("favorites") { FavoritesScreen(activity, open) }
            composable("history") { HistoryScreen(activity) { id, ep -> nav.navigate("anime/$id?ep=${Uri.encode(ep)}") } }
            composable("settings") { SettingsScreen(activity) }
            composable("donghua") { ComingSoon("Donghua") }
            composable("manga") { ComingSoon("Manga") }
            composable("anime/{id}?ep={ep}", listOf(navArgument("id") { type = NavType.StringType },
                navArgument("ep") { type = NavType.StringType; nullable = true; defaultValue = null })) {
                WatchScreen(it.arguments!!.getString("id")!!, it.arguments?.getString("ep"), activity, open)
            }
        }
    }
}

@Composable
private fun TopBar(search: () -> Unit, profile: () -> Unit, avatar: String?) {
    Row(Modifier.fillMaxWidth().background(Bg).statusBarsPadding().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.nefusoft), "NefuSoft", Modifier.size(40.dp))
        Text("NefuSoft", fontWeight = FontWeight.Black, fontSize = 18.sp, modifier = Modifier.padding(start = 8.dp))
        Spacer(Modifier.weight(1f))
        IconButton(search) { Icon(Icons.Default.Search, "Cari", tint = Gold) }
        IconButton(profile) { Icon(Icons.Default.Person, "Profil", tint = Gold) }
    }
}

@Composable
private fun BottomNav(route: String, go: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().background(CardBg).navigationBarsPadding().padding(vertical = 8.dp)) {
        DESTS.forEach { d ->
            val on = route == d.route
            Column(Modifier.weight(1f).clickable { go(d.route) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(d.icon, d.label, tint = if (on) Gold else androidx.compose.ui.graphics.Color.White.copy(alpha = .45f), modifier = Modifier.size(22.dp))
                if (on) Text(d.label, fontSize = 8.sp, color = Gold, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
        }
    }
}
