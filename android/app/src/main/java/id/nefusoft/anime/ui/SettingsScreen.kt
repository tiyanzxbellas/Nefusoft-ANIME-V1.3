package id.nefusoft.anime.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.background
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
        AppUpdateSection()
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
        Text("Backup data", fontWeight = FontWeight.Black, fontSize = 16.sp, color = Gold)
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
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    val dim = androidx.compose.ui.graphics.Color.White.copy(alpha = .5f)
    val notifOn = androidx.core.app.NotificationManagerCompat.from(ctx).areNotificationsEnabled()
    fun go(i: android.content.Intent) = runCatching { ctx.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
    Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
        Text("Notifikasi pembaruan", fontWeight = FontWeight.Black, fontSize = 16.sp, color = Gold)
        Text("Dapat notifikasi saat ada episode/chapter baru dari jadwal & API anime, manga, dan donghua.", fontSize = 11.sp, color = dim)
        if (!notifOn) {
            Text("⚠ Izin notifikasi MATI — notifikasi tidak akan muncul.", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
            Button({ go(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)) },
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = androidx.compose.ui.graphics.Color.Black)) { Text("Aktifkan notifikasi", fontWeight = FontWeight.Black) }
        }
        listOf(NotifPrefs.ANIME to "Anime (episode & judul baru)", NotifPrefs.MANGA to "Manga (chapter baru)", NotifPrefs.DONGHUA to "Donghua (episode baru)", NotifPrefs.APP to "Pembaruan aplikasi (versi baru)")
            .forEach { (cat, label) ->
                var on by remember { mutableStateOf(NotifPrefs.enabled(ctx, cat)) }
                Column(Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(GlassFill)
                    .border(1.dp, Color.White.copy(alpha = .14f), RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Switch(on, { on = it; NotifPrefs.setEnabled(ctx, cat, it) })
                    }
                    key(tick) { Text(NotifPrefs.status(ctx, cat), fontSize = 10.sp, color = dim) }
                }
            }
        val last = NotifPrefs.lastCheck(ctx)
        key(tick) { Text("Terakhir dicek: " + if (last == 0L) "belum pernah" else java.text.SimpleDateFormat("dd MMM HH:mm:ss", java.util.Locale("id")).format(java.util.Date(last)),
            fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Gold, modifier = Modifier.padding(top = 10.dp)) }
        // Tombol "Izinkan jalan di latar belakang" hanya tampil kalau izinnya BELUM aktif (dicek ulang tiap kembali ke aplikasi)
        val pm = ctx.getSystemService(android.os.PowerManager::class.java)
        var ignoring by remember { mutableStateOf(pm.isIgnoringBatteryOptimizations(ctx.packageName)) }
        val lifecycle = androidx.compose.ui.platform.LocalLifecycleOwner.current.lifecycle
        DisposableEffect(lifecycle) {
            val o = androidx.lifecycle.LifecycleEventObserver { _, e ->
                if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) ignoring = pm.isIgnoringBatteryOptimizations(ctx.packageName)
            }
            lifecycle.addObserver(o); onDispose { lifecycle.removeObserver(o) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton({ Notifier.show(ctx, listOf(Update(NotifPrefs.ANIME, "Tes notifikasi", "Notifikasi NefuSoft berfungsi"))) },
                if (ignoring) Modifier else Modifier.weight(1f)) {
                Text("Tes notifikasi", fontSize = 12.sp, textAlign = TextAlign.Center)
            }
            if (!ignoring) OutlinedButton({
                go(android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, android.net.Uri.parse("package:${ctx.packageName}")))
            }, Modifier.weight(1f)) { Text("Izinkan jalan di latar belakang", fontSize = 12.sp, textAlign = TextAlign.Center, lineHeight = 15.sp) }
        }
    }
}
