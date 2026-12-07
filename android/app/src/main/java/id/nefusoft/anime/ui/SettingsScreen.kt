package id.nefusoft.anime.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.nefusoft.anime.NativeBridge
import id.nefusoft.anime.data.*
import id.nefusoft.anime.notify.*

@Composable
fun SettingsScreen(activity: ComponentActivity) {
    val watched = Store.watchedEpisodeCount(activity)
    val favs = Store.favorites(activity).size
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        SectionTitle("Pengaturan")
        Spacer(Modifier.height(12.dp))
        Text("Level ${NativeBridge.level(watched)}", color = Gold, fontWeight = FontWeight.Black, fontSize = 22.sp)
        Text("$watched episode ditonton • $favs favorit", fontSize = 12.sp, color = androidx.compose.ui.graphics.Color.White.copy(alpha = .6f))
        Text("Riwayat dan favorit tersimpan di aplikasi ini (di perangkatmu).", fontSize = 11.sp,
            color = androidx.compose.ui.graphics.Color.White.copy(alpha = .4f), modifier = Modifier.padding(top = 4.dp))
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
