package id.nefusoft.anime.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import id.nefusoft.anime.RustBridge
import id.nefusoft.anime.update.AppUpdater
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

private enum class Phase { Ask, Downloading, Permission, Installing, Error }

/** Popup pembaruan: [Update] unduh + pasang di dalam aplikasi, [Tidak] menutup popup. */
@Composable
fun UpdateDialogHost() {
    val ctx = LocalContext.current
    val info = AppUpdater.available.value ?: return
    val scope = rememberCoroutineScope()
    var phase by remember(info.versionCode) { mutableStateOf(Phase.Ask) }
    var progress by remember(info.versionCode) { mutableFloatStateOf(0f) }
    var error by remember(info.versionCode) { mutableStateOf("") }
    var file by remember(info.versionCode) { mutableStateOf<File?>(null) }
    var job by remember(info.versionCode) { mutableStateOf<Job?>(null) }

    fun startInstall(f: File) {
        if (!AppUpdater.canInstall(ctx)) { phase = Phase.Permission; AppUpdater.openInstallPermission(ctx); return }
        runCatching { AppUpdater.install(ctx, f) }.onSuccess { phase = Phase.Installing }
            .onFailure { error = it.message ?: "Gagal membuka pemasang"; phase = Phase.Error }
    }
    fun begin() {
        phase = Phase.Downloading; progress = 0f; error = ""
        job = scope.launch {
            runCatching { AppUpdater.download(ctx, info) { progress = it } }
                .onSuccess { file = it; startInstall(it) }
                .onFailure { error = it.message ?: "Gagal"; phase = Phase.Error }
        }
    }
    fun close(remember: Boolean) { job?.cancel(); if (remember) AppUpdater.dismiss(ctx, info); AppUpdater.available.value = null }

    // kembali dari pengaturan izin -> lanjut memasang otomatis
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, phase, file) {
        val o = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME && phase == Phase.Permission && AppUpdater.canInstall(ctx)) file?.let { startInstall(it) }
        }
        lifecycle.addObserver(o); onDispose { lifecycle.removeObserver(o) }
    }

    val size = if (info.sizeBytes > 0) " (${RustBridge.humanSize(info.sizeBytes)})" else ""
    AlertDialog(
        onDismissRequest = { if (phase != Phase.Downloading) close(phase == Phase.Ask) },
        containerColor = Color(0xFF1B1B21),
        title = {
            Text(when (phase) {
                Phase.Ask -> "Update tersedia"
                Phase.Downloading -> "Mengunduh pembaruan…"
                Phase.Permission -> "Izin diperlukan"
                Phase.Installing -> "Menunggu konfirmasi"
                Phase.Error -> "Pembaruan gagal"
            }, fontWeight = FontWeight.Black)
        },
        text = {
            when (phase) {
                Phase.Ask -> Text("NefuSoft versi ${info.versionName}$size sudah tersedia. Update sekarang?", fontSize = 14.sp)
                Phase.Downloading -> Column {
                    LinearProgressIndicator({ progress }, Modifier.fillMaxWidth(), color = Gold)
                    Spacer(Modifier.height(8.dp))
                    Text("${(progress * 100).toInt()}%", fontSize = 12.sp, color = Gold, fontWeight = FontWeight.Bold)
                }
                Phase.Permission -> Text("Aktifkan \"Izinkan dari sumber ini\" untuk NefuSoft di pengaturan yang baru dibuka, lalu kembali ke aplikasi. Pembaruan dilanjutkan otomatis.", fontSize = 13.sp)
                Phase.Installing -> Text("Ketuk Perbarui/Install pada jendela pemasangan yang muncul. Aplikasi akan dimulai ulang setelah selesai.", fontSize = 13.sp)
                Phase.Error -> Text(error, fontSize = 13.sp)
            }
        },
        confirmButton = {
            when (phase) {
                Phase.Ask -> TextButton({ begin() }) { Text("Update", color = Gold, fontWeight = FontWeight.Black) }
                Phase.Permission -> TextButton({ AppUpdater.openInstallPermission(ctx) }) { Text("Buka Pengaturan", color = Gold, fontWeight = FontWeight.Black) }
                Phase.Installing -> TextButton({ file?.let { startInstall(it) } }) { Text("Pasang lagi", color = Gold, fontWeight = FontWeight.Black) }
                Phase.Error -> TextButton({ begin() }) { Text("Coba lagi", color = Gold, fontWeight = FontWeight.Black) }
                Phase.Downloading -> {}
            }
        },
        dismissButton = {
            TextButton({ close(phase == Phase.Ask) }) { Text(when (phase) { Phase.Ask -> "Tidak"; Phase.Downloading -> "Batal"; else -> "Tutup" }) }
        },
    )
}

/** Bagian "Versi aplikasi" di Setting: versi terpasang + tombol periksa pembaruan. */
@Composable
fun AppUpdateSection() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
        Text("Versi aplikasi", fontWeight = FontWeight.Black, fontSize = 16.sp, color = Gold)
        Text("Terpasang: ${id.nefusoft.anime.BuildConfig.VERSION_NAME}", fontSize = 12.sp, color = Color.White.copy(alpha = .6f), modifier = Modifier.padding(top = 4.dp))
        OutlinedButton({
            scope.launch {
                checking = true
                val r = AppUpdater.check(ctx, force = true)
                checking = false
                android.widget.Toast.makeText(ctx, when { !r.ok -> "Gagal memeriksa pembaruan"; r.info == null -> "Sudah versi terbaru ✓"; else -> "Versi ${r.info.versionName} tersedia" }, android.widget.Toast.LENGTH_LONG).show()
            }
        }, Modifier.padding(top = 8.dp), enabled = !checking) { Text(if (checking) "Memeriksa…" else "Periksa pembaruan") }
    }
}
