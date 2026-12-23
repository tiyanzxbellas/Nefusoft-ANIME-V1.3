package id.nefusoft.anime.ui

import android.content.Context
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import id.nefusoft.anime.BuildConfig
import id.nefusoft.anime.NativeBridge
import id.nefusoft.anime.data.Store
import id.nefusoft.anime.notify.NotifPrefs
import id.nefusoft.anime.notify.Notifier
import id.nefusoft.anime.notify.Update
import id.nefusoft.anime.update.AppUpdater
import kotlinx.coroutines.launch

private val Blue = Color(0xFF5B9DFF)
private val Purple = Color(0xFFA78BFA)
private val Green = Color(0xFF34D399)
private val Orange = Color(0xFFFB923C)
private val Pink = Color(0xFFF472B6)
private val Teal = Color(0xFF2DD4BF)
private val Red = Color(0xFFF87171)
private val Dim = Color.White.copy(alpha = .55f)

@Composable
fun SettingsScreen(activity: ComponentActivity) {
    val ctx: Context = activity
    val scope = rememberCoroutineScope()
    val prefs = remember { ctx.getSharedPreferences("nefusoft_app", Context.MODE_PRIVATE) }
    val pm = ctx.getSystemService(android.os.PowerManager::class.java)
    var tick by remember { mutableIntStateOf(0) }
    var autoNext by remember { mutableStateOf(prefs.getBoolean("autonext", false)) }
    var checking by remember { mutableStateOf(false) }
    var ignoring by remember { mutableStateOf(pm.isIgnoringBatteryOptimizations(ctx.packageName)) }
    var notifOn by remember { mutableStateOf(NotificationManagerCompat.from(ctx).areNotificationsEnabled()) }

    // segarkan status tiap kembali ke halaman ini (mis. dari pengaturan sistem)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val o = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) {
                ignoring = pm.isIgnoringBatteryOptimizations(ctx.packageName)
                notifOn = NotificationManagerCompat.from(ctx).areNotificationsEnabled()
                tick++
            }
        }
        lifecycle.addObserver(o); onDispose { lifecycle.removeObserver(o) }
    }
    fun toast(m: String) = Toast.makeText(ctx, m, Toast.LENGTH_LONG).show()
    fun go(i: android.content.Intent) = runCatching { ctx.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching {
            ctx.contentResolver.openOutputStream(uri)!!.use { it.write(Store.exportAll(ctx).toByteArray()) }
        }.onSuccess { toast("Backup tersimpan") }.onFailure { toast("Gagal ekspor: ${it.message}") }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            Store.importAll(ctx, ctx.contentResolver.openInputStream(uri)!!.use { String(it.readBytes()) })
        }.onSuccess { (f, h) -> toast("Impor selesai: $f favorit baru, $h riwayat diperbarui") }
            .onFailure { toast("Gagal impor: ${it.message}") }
    }

    val watched = Store.watchedEpisodeCount(ctx)
    val favs = Store.favorites(ctx).size
    val level = NativeBridge.level(watched).coerceAtLeast(1)
    val lower = level * (level - 1); val upper = (level + 1) * level
    val progress = ((watched - lower).toFloat() / (upper - lower).coerceAtLeast(1)).coerceIn(0f, 1f)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
        Text("Pengaturan", Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 14.dp), textAlign = TextAlign.Center, fontSize = 24.sp, fontWeight = FontWeight.Bold)

        // ===== Kartu level =====
        val cardShape = RoundedCornerShape(22.dp)
        Column(Modifier.fillMaxWidth().clip(cardShape).background(GlassFill).border(1.dp, Color.White.copy(alpha = .10f), cardShape).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Lvl. $level", Gold, Color.Black, Icons.Default.EmojiEvents)
                Pill("$watched episode", Color.White.copy(alpha = .10f), Color.White)
                Pill("$favs favorit", Color.White.copy(alpha = .10f), Color.White)
            }
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Sisa ${upper - watched} episode ke level berikutnya", fontSize = 13.sp, color = Dim)
                Text("${(progress * 100).toInt()}%", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Gold)
            }
            LinearProgressIndicator({ progress }, Modifier.fillMaxWidth().padding(top = 8.dp).height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = Gold, trackColor = Color.White.copy(alpha = .10f))
            Text("Riwayat dan favorit tersimpan di aplikasi ini (di perangkatmu).", fontSize = 11.sp, color = Color.White.copy(alpha = .35f), modifier = Modifier.padding(top = 10.dp))
        }

        // ===== Pemutaran =====
        SettingsGroup("Pemutaran") {
            SettingsRow(Icons.Default.PlayCircle, Green, "Auto play episode berikutnya", "Lanjut otomatis setelah episode selesai", divider = false,
                onClick = { autoNext = !autoNext; prefs.edit().putBoolean("autonext", autoNext).apply() }) {
                Switch(autoNext, { autoNext = it; prefs.edit().putBoolean("autonext", it).apply() })
            }
        }

        // ===== Backup =====
        SettingsGroup("Backup data") {
            SettingsRow(Icons.Default.Upload, Blue, "Ekspor data", "Simpan favorit & riwayat ke file", onClick = { export.launch("nefusoft-backup-${java.time.LocalDate.now()}.json") }) { Chevron() }
            SettingsRow(Icons.Default.Download, Purple, "Impor data", "Pulihkan dari file backup (digabung, tidak menimpa)", divider = false,
                onClick = { import.launch(arrayOf("application/json", "*/*")) }) { Chevron() }
        }

        // ===== Notifikasi =====
        SettingsGroup("Notifikasi") {
            if (!notifOn) SettingsRow(Icons.Default.Warning, Red, "Izin notifikasi mati", "Ketuk untuk mengaktifkan, kalau tidak notifikasi tidak muncul",
                onClick = { go(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)) }) { Chevron() }
            ToggleRow(NotifPrefs.ANIME, "Anime (episode & judul baru)", Icons.Default.Tv, Blue, tick)
            ToggleRow(NotifPrefs.MANGA, "Manga (chapter baru)", Icons.Default.MenuBook, Orange, tick)
            ToggleRow(NotifPrefs.DONGHUA, "Donghua (episode baru)", Icons.Default.SmartDisplay, Pink, tick)
            ToggleRow(NotifPrefs.APP, "Pembaruan aplikasi (versi baru)", Icons.Default.SystemUpdate, Teal, tick)
            val last = remember(tick) { NotifPrefs.lastCheck(ctx) }
            SettingsRow(Icons.Default.Schedule, Dim, "Terakhir dicek",
                if (last == 0L) "belum pernah" else java.text.SimpleDateFormat("dd MMM HH:mm:ss", java.util.Locale("id")).format(java.util.Date(last))) {}
            SettingsRow(Icons.Default.NotificationsActive, Gold, "Tes notifikasi", "Kirim satu notifikasi contoh sekarang", divider = !ignoring,
                onClick = { Notifier.show(ctx, listOf(Update(NotifPrefs.ANIME, "Tes notifikasi", "Notifikasi NefuSoft berfungsi"))) }) { Chevron() }
            // hanya tampil kalau izin latar belakang BELUM aktif
            if (!ignoring) SettingsRow(Icons.Default.BatteryChargingFull, Orange, "Izinkan jalan di latar belakang", "Agar notifikasi tidak tertunda", divider = false,
                onClick = { go(android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, android.net.Uri.parse("package:${ctx.packageName}"))) }) { Chevron() }
        }

        // ===== Tentang =====
        SettingsGroup("Tentang") {
            SettingsRow(Icons.Default.Info, Blue, "Versi aplikasi", "Terpasang: ${BuildConfig.VERSION_NAME}", divider = false,
                onClick = {
                    if (!checking) scope.launch {
                        checking = true
                        val r = AppUpdater.check(ctx, force = true)
                        checking = false; tick++
                        toast(when { !r.ok -> "Gagal memeriksa pembaruan"; r.info == null -> "Sudah versi terbaru ✓"; else -> "Versi ${r.info.versionName} tersedia" })
                    }
                }) { Text(if (checking) "Memeriksa…" else "Periksa", color = Gold, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
        }
    }
}

@Composable
private fun Pill(text: String, bg: Color, fg: Color, icon: ImageVector? = null) {
    Row(Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Icon(icon, null, tint = fg, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)) }
        Text(text, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Chevron() = Icon(Icons.Default.ChevronRight, null, tint = Dim)

/** Grup pengaturan: judul huruf kapital kecil + kartu membulat berisi baris-baris. */
@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(Modifier.fillMaxWidth().padding(top = 22.dp)) {
        Text(title.uppercase(), Modifier.padding(start = 6.dp, bottom = 8.dp), fontSize = 12.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Medium, color = Color.White.copy(alpha = .45f))
        Column(Modifier.fillMaxWidth().clip(shape).background(GlassFill).border(1.dp, Color.White.copy(alpha = .10f), shape), content = content)
    }
}

/** Satu baris: kotak ikon berwarna di kiri, judul + keterangan, aksi di kanan (saklar / panah / teks). */
@Composable
private fun SettingsRow(
    icon: ImageVector, tint: Color, title: String, subtitle: String? = null, divider: Boolean = true,
    onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {},
) {
    Column {
        Row(
            Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = .16f)), Alignment.Center) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                if (subtitle != null) Text(subtitle, fontSize = 12.5.sp, color = Dim, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp))
            }
            trailing()
        }
        if (divider) Box(Modifier.padding(start = 74.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .07f)))
    }
}

@Composable
private fun ToggleRow(cat: String, label: String, icon: ImageVector, tint: Color, tick: Int) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var on by remember(cat) { mutableStateOf(NotifPrefs.enabled(ctx, cat)) }
    val status = remember(tick, on) { NotifPrefs.status(ctx, cat) }
    SettingsRow(icon, tint, label, status, onClick = { on = !on; NotifPrefs.setEnabled(ctx, cat, on) }) {
        Switch(on, { on = it; NotifPrefs.setEnabled(ctx, cat, it) })
    }
}
