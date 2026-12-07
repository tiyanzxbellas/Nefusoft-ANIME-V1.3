package id.nefusoft.anime

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import id.nefusoft.anime.notify.Notifier
import id.nefusoft.anime.notify.UpdateWorker
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import id.nefusoft.anime.ui.*

private val Gold = Color(0xFFF6CF80)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notifier.createChannels(this)
        UpdateWorker.schedule(this)
        if (Build.VERSION.SDK_INT >= 33) {
            registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
                .launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Gold, background = Color(0xFF0A0A0C), surface = Color(0xFF16161A))) {
                App(this)
            }
        }
    }
}

@Composable
fun App(activity: ComponentActivity) {
    val nav = rememberNavController()
    LaunchedEffect(Unit) { activity.intent.getStringExtra("anime_id")?.let { nav.navigate("detail/$it") } }
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    Scaffold(bottomBar = {
        if (route in listOf("home", "search", "account")) NavigationBar {
            listOf("home" to Icons.Default.Home, "search" to Icons.Default.Search, "account" to Icons.Default.Person).forEach { (r, icon) ->
                NavigationBarItem(selected = route == r, onClick = {
                    nav.navigate(r) { popUpTo("home"); launchSingleTop = true }
                }, icon = { Icon(icon, r) }, label = { Text(r.replaceFirstChar { it.uppercase() }) })
            }
        }
    }) { pad ->
        NavHost(nav, "home", Modifier.padding(pad)) {
            composable("home") { HomeScreen { nav.navigate("detail/$it") } }
            composable("search") { SearchScreen { nav.navigate("detail/$it") } }
            composable("account") { AccountScreen(activity) }
            composable("detail/{id}", listOf(navArgument("id") { type = NavType.StringType })) {
                DetailScreen(it.arguments!!.getString("id")!!) { ep -> nav.navigate("watch/$ep") }
            }
            composable("watch/{ep}") { PlayerScreen(it.arguments!!.getString("ep")!!) }
        }
    }
}
