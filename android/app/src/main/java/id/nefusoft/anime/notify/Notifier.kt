package id.nefusoft.anime.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import id.nefusoft.anime.MainActivity
import id.nefusoft.anime.R

data class Update(val category: String, val title: String, val text: String, val animeId: String? = null, val route: String? = null)

object Notifier {
    private var logoCache: android.graphics.Bitmap? = null
    private fun logo(ctx: Context): android.graphics.Bitmap? = logoCache ?: runCatching {
        BitmapFactory.decodeResource(ctx.resources, R.drawable.nefusoft, BitmapFactory.Options().apply { inSampleSize = 4 })
    }.getOrNull().also { logoCache = it }

    // ID baru (alerts_*) dengan tingkat TINGGI supaya muncul sebagai banner di atas layar; kanal lama (updates_*) dihapus
    private fun channel(cat: String) = "alerts_$cat"
    private fun label(cat: String) = when (cat) {
        NotifPrefs.ANIME -> "Anime"; NotifPrefs.MANGA -> "Manga"; NotifPrefs.APP -> "Aplikasi"; else -> "Donghua"
    }

    fun createChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        (NotifPrefs.CATEGORIES + NotifPrefs.APP).forEach {
            nm.deleteNotificationChannel("updates_$it")
            nm.createNotificationChannel(NotificationChannel(channel(it), "Pembaruan ${label(it)}", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Pemberitahuan ${label(it).lowercase()} baru"
                enableVibration(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            })
        }
    }

    private fun allowed(ctx: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun show(ctx: Context, updates: List<Update>) {
        if (updates.isEmpty() || !allowed(ctx)) return
        createChannels(ctx)
        val nm = NotificationManagerCompat.from(ctx)
        updates.groupBy { it.category }.forEach { (cat, list) ->
            list.take(5).forEach { u ->
                val intent = Intent(ctx, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    (u.route ?: u.animeId?.let { "anime/$it?ep=latest" })?.let { putExtra("route", it) } // langsung buka episode/chapter terbaru
                }
                val pi = PendingIntent.getActivity(ctx, (cat + u.title + u.text + u.route).hashCode(), intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                val n = NotificationCompat.Builder(ctx, channel(cat))
                    .setSmallIcon(R.drawable.ic_stat_nefusoft).setColor(0xFFF6CF80.toInt()).setLargeIcon(logo(ctx))
                    .setContentTitle(u.title).setContentText(u.text)
                    .setPriority(NotificationCompat.PRIORITY_HIGH).setDefaults(NotificationCompat.DEFAULT_ALL)
                    .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION).setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setGroup("group_$cat").setAutoCancel(true).setContentIntent(pi).build()
                nm.notify((cat + u.title + u.text).hashCode(), n)
            }
            val extra = list.size - 5
            val summary = NotificationCompat.Builder(ctx, channel(cat))
                .setSmallIcon(R.drawable.ic_stat_nefusoft).setColor(0xFFF6CF80.toInt())
                .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN) // ringkasan tidak bunyi ganda; yang berbunyi/banner = notifikasi per judul
                .setContentTitle("Pembaruan ${label(cat)}")
                .setContentText(if (extra > 0) "${list.size} pembaruan baru" else "${list.size} pembaruan baru")
                .setGroup("group_$cat").setGroupSummary(true).setAutoCancel(true).build()
            nm.notify(("summary_$cat").hashCode(), summary)
        }
    }
}
