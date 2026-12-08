package id.nefusoft.anime.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import id.nefusoft.anime.data.Api
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

class DownloadWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    private val client = Api.http.newBuilder().readTimeout(40, TimeUnit.SECONDS).build()

    private fun info(item: DownloadItem, percent: Int): ForegroundInfo {
        val nm = applicationContext.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("downloads", "Unduhan", NotificationManager.IMPORTANCE_LOW))
        val n = NotificationCompat.Builder(applicationContext, "downloads")
            .setSmallIcon(android.R.drawable.stat_sys_download).setOngoing(true).setOnlyAlertOnce(true)
            .setContentTitle("${item.title} - Ep ${item.ep} (${item.quality})")
            .setContentText(if (percent >= 0) "$percent%" else "Mengunduh…")
            .setProgress(100, maxOf(percent, 0), percent < 0).build()
        val nid = item.id.hashCode()
        return if (Build.VERSION.SDK_INT >= 29) ForegroundInfo(nid, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) else ForegroundInfo(nid, n)
    }

    override suspend fun doWork(): Result {
        val id = inputData.getString("id") ?: return Result.failure()
        val item = Downloads.get(applicationContext, id) ?: return Result.failure()
        runCatching { setForeground(info(item, 0)) }
        val file = File(item.file)
        return try {
            withContext(Dispatchers.IO) {
                val existing = if (file.exists()) file.length() else 0L
                val rb = Request.Builder().url(item.url)
                if (existing > 0) rb.header("Range", "bytes=$existing-") // lanjutkan unduhan yang terputus
                client.newCall(rb.build()).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                    val body = resp.body ?: throw IOException("Kosong")
                    val append = resp.code == 206
                    val len = body.contentLength()
                    val base = if (append) existing else 0L
                    val total = if (len > 0) len + base else -1L
                    var written = base
                    var last = 0L
                    FileOutputStream(file, append).use { out ->
                        body.byteStream().use { input ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                if (isStopped) return@withContext
                                val n = input.read(buf); if (n < 0) break
                                out.write(buf, 0, n); written += n
                                val now = System.currentTimeMillis()
                                if (now - last > 800) {
                                    last = now
                                    Downloads.update(applicationContext, id) { it.copy(bytes = written, total = total) }
                                    runCatching { setForeground(info(item, if (total > 0) (written * 100 / total).toInt() else -1)) }
                                }
                            }
                        }
                    }
                    val durMs = Downloads.readDuration(file.absolutePath)
                    Downloads.update(applicationContext, id) { it.copy(status = Downloads.DONE, bytes = written, total = written, duration = durMs) }
                }
            }
            Result.success()
        } catch (e: Throwable) {
            if (!isStopped) Downloads.update(applicationContext, id) { it.copy(status = Downloads.FAILED) }
            Result.failure()
        }
    }
}
