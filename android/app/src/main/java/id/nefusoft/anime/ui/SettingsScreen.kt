package id.nefusoft.anime.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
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
        BackupSection(activity)
        NotificationSettings(activity)
    }
}

@Composable
fun BackupSection(activity: ComponentActivity) {
    fun toast(m: String) = Toast.makeText(activity, m, Toast.LENGTH_LONG).show()
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching {
            activity.contentResolver.openOutputStream(uri)!!.use { it.write(Store.exportAll(activity).toByteArray()) }
        }.onSuccess { toast("Backup tersimpan") }.onFailure { toast("Gagal ekspor: ${it.message}") }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            Store.importAll(activity, activity.contentResolver.openInputStream(uri)!!.use { String(it.readBytes()) })
        }.onSuccess { (f, h) -> toast("Impor selesai: $f favorit baru, $h riwayat diperbarui") }
            .onFailure { toast("Gagal impor: ${it.message}") }
    }
    Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
        Text("Backup data", fontWeight = FontWeight.Black, fontSize = 16.sp)
        Text("Simpan favorit & riwayat ke file, lalu pulihkan setelah install ulang atau pindah HP.", fontSize = 11.sp,
            color = androidx.compose.ui.graphics.Color.White.copy(alpha = .5f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            Button({ export.launch("nefusoft-backup-${java.time.LocalDate.now()}.json") },
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = androidx.compose.ui.graphics.Color.Black)) { Text("Ekspor Data", fontWeight = FontWeight.Black) }
            OutlinedButton({ import.launch(arrayOf("application/json", "*/*")) }) { Text("Impor Data") }
        }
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
