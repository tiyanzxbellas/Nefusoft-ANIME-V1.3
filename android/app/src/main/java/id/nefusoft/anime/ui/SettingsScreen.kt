package id.nefusoft.anime.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import id.nefusoft.anime.NativeBridge
import id.nefusoft.anime.data.*
import id.nefusoft.anime.notify.*
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(activity: ComponentActivity) {
    var session by remember { mutableStateOf(Auth.saved(activity)) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val watched = Store.watchedEpisodeCount(activity)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        SectionTitle("Pengaturan")
        Spacer(Modifier.height(12.dp))
        val s = session
        if (s == null) {
            Text("Masuk untuk menyimpan favorit & riwayat", fontSize = 13.sp)
            Button({ scope.launch { runCatching { Auth.signInWithGoogle(activity) }.onSuccess { session = it; error = null }.onFailure { error = it.message } } },
                Modifier.padding(top = 8.dp), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = androidx.compose.ui.graphics.Color.Black)) {
                Text("Masuk dengan Google", fontWeight = FontWeight.Black)
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(s.avatar, null, Modifier.size(64.dp).clip(CircleShape))
                Column(Modifier.padding(start = 12.dp)) {
                    Text(s.name, fontWeight = FontWeight.Black, fontSize = 16.sp); Text(s.email, fontSize = 11.sp)
                }
            }
            OutlinedButton({ Auth.signOut(activity); session = null }, Modifier.padding(top = 8.dp)) { Text("Keluar") }
        }
        Text("Level ${NativeBridge.level(watched)} • $watched episode ditonton", color = Gold, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
        NotificationSettings(activity)
    }
}

@Composable
fun NotificationSettings(ctx: Context) {
    Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
        Text("Notifikasi pembaruan", fontWeight = FontWeight.Black, fontSize = 16.sp)
        listOf(NotifPrefs.ANIME to "Anime (episode baru)", NotifPrefs.MANGA to "Manga (chapter baru)", NotifPrefs.DONGHUA to "Donghua (episode baru)")
            .forEach { (cat, label) ->
                var on by remember { mutableStateOf(NotifPrefs.enabled(ctx, cat)) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, fontSize = 13.sp)
                    Switch(on, { on = it; NotifPrefs.setEnabled(ctx, cat, it) })
                }
            }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            OutlinedButton({ UpdateWorker.runNow(ctx) }) { Text("Cek sekarang") }
            OutlinedButton({ Notifier.show(ctx, listOf(Update(NotifPrefs.ANIME, "Tes notifikasi", "Notifikasi NefuSoft berfungsi"))) }) { Text("Tes notifikasi") }
        }
        Text("Dicek otomatis tiap ±15 menit di latar belakang.", fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun ComingSoon(name: String) = Empty("Halaman $name versi aplikasi segera hadir")
