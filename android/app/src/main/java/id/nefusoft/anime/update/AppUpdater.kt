package id.nefusoft.anime.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.FileProvider
import id.nefusoft.anime.BuildConfig
import id.nefusoft.anime.data.Api
import id.nefusoft.anime.notify.NotifPrefs
import id.nefusoft.anime.notify.Update
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

data class UpdateInfo(val versionName: String, val versionCode: Int, val sizeBytes: Long)

/** ok=false: gagal memeriksa (jaringan). info!=null: ada versi yang lebih baru dari yang terpasang. */
class CheckResult(val ok: Boolean, val info: UpdateInfo?)

/**
 * Pembaruan dari dalam aplikasi (tanpa Play Store).
 * Versi terbaru dibaca dari version.txt di rilis GitHub (nomor build = versionCode), APK diunduh dari rilis yang sama,
 * lalu dipasang lewat pemasang sistem Android. APK baru ditandatangani dengan kunci yang sama, jadi menimpa versi lama.
 */
object AppUpdater {
    private const val GH = "https://github.com/tiyanzxbellas/Nefusoft-ANIME-V1.3/releases/download/android-latest"
    private const val SITE = "https://nefusoft-downloader.vercel.app" // cadangan: web download (api/release + /download)

    /** Diisi saat ada pembaruan yang perlu ditawarkan -> memunculkan popup. */
    val available = mutableStateOf<UpdateInfo?>(null)

    private fun sp(c: Context) = c.getSharedPreferences("nefusoft_update", Context.MODE_PRIVATE)

    fun shouldCheckOnLaunch(c: Context) = System.currentTimeMillis() - sp(c).getLong("last_check", 0L) > 30 * 60 * 1000
    fun dismiss(c: Context, info: UpdateInfo) = sp(c).edit().putInt("dismissed", info.versionCode).apply()

    private fun text(url: String): String =
        Api.http.newCall(Request.Builder().url(url).build()).execute().use { if (!it.isSuccessful) throw IOException("HTTP ${it.code}"); it.body?.string() ?: "" }

    private fun headLength(url: String): Long = runCatching {
        Api.http.newCall(Request.Builder().url(url).head().build()).execute().use { it.header("Content-Length")?.toLongOrNull() ?: -1L }
    }.getOrDefault(-1L)

    private suspend fun fetchLatest(): UpdateInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val name = text("$GH/version.txt").trim()
            val code = name.substringAfterLast('.').toIntOrNull() ?: error("versi tidak valid")
            return@withContext UpdateInfo(name, code, headLength("$GH/NefusoftAnime.apk"))
        }
        runCatching {
            val j = JSONObject(text("$SITE/api/release"))
            if (j.optBoolean("ok")) {
                val name = j.optString("version")
                val code = name.substringAfterLast('.').toIntOrNull() ?: error("versi tidak valid")
                return@withContext UpdateInfo(name, code, j.optLong("size", -1L))
            }
        }
        null
    }

    suspend fun check(ctx: Context, force: Boolean): CheckResult {
        val info = fetchLatest() ?: return CheckResult(false, null)
        sp(ctx).edit().putLong("last_check", System.currentTimeMillis()).apply()
        NotifPrefs.setStatus(ctx, NotifPrefs.APP, "Terpasang ${BuildConfig.VERSION_NAME} • terbaru ${info.versionName}")
        if (info.versionCode <= BuildConfig.VERSION_CODE) return CheckResult(true, null)
        if (force || sp(ctx).getInt("dismissed", 0) < info.versionCode) available.value = info
        return CheckResult(true, info)
    }

    /** Dipanggil worker latar belakang: kembalikan notifikasi kalau ada versi baru yang belum pernah diberitahukan. */
    suspend fun updateForNotification(ctx: Context): Update? {
        if (!NotifPrefs.enabled(ctx, NotifPrefs.APP)) return null
        val info = check(ctx, force = false).info ?: return null
        if (sp(ctx).getInt("notified", 0) >= info.versionCode) return null
        sp(ctx).edit().putInt("notified", info.versionCode).apply()
        return Update(NotifPrefs.APP, "Update NefuSoft tersedia", "Versi ${info.versionName} siap dipasang. Ketuk untuk memperbarui.", null, "update")
    }

    @Suppress("DEPRECATION")
    private fun verify(ctx: Context, f: File) {
        val pi = ctx.packageManager.getPackageArchiveInfo(f.path, 0) ?: throw IOException("File bukan APK yang valid")
        if (pi.packageName != ctx.packageName) throw IOException("Paket tidak cocok")
        val code = if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode.toInt() else pi.versionCode
        if (code <= BuildConfig.VERSION_CODE) throw IOException("Bukan versi yang lebih baru")
    }

    suspend fun download(ctx: Context, info: UpdateInfo, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val out = File(dir, "NefusoftAnime-${info.versionName}.apk")
        val client = Api.http.newBuilder().readTimeout(40, TimeUnit.SECONDS).build()
        var last: Throwable? = null
        for (url in listOf("$GH/NefusoftAnime.apk", "$SITE/download")) {
            try {
                client.newCall(Request.Builder().url(url).build()).execute().use { r ->
                    if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
                    val body = r.body ?: throw IOException("Respons kosong")
                    val total = body.contentLength().takeIf { it > 0 } ?: info.sizeBytes
                    var done = 0L
                    out.outputStream().use { o ->
                        body.byteStream().use { i ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val n = i.read(buf); if (n < 0) break
                                o.write(buf, 0, n); done += n
                                if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                            }
                        }
                    }
                    if (total > 0 && done < total) throw IOException("Unduhan tidak lengkap")
                }
                verify(ctx, out)
                return@withContext out
            } catch (e: Throwable) { last = e; out.delete() }
        }
        throw IOException("Gagal mengunduh pembaruan (${last?.message})")
    }

    fun canInstall(ctx: Context) = Build.VERSION.SDK_INT < 26 || ctx.packageManager.canRequestPackageInstalls()

    /** Buka pengaturan "Izinkan dari sumber ini" untuk NefuSoft (izin sekali saja). */
    fun openInstallPermission(ctx: Context) {
        runCatching {
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun install(ctx: Context, file: File) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
