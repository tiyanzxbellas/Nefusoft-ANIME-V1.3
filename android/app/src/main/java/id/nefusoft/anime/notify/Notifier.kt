package id.nefusoft.anime.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import id.nefusoft.anime.MainActivity

data class Update(val category: String, val title: String, val text: String, val animeId: String? = null, val route: String? = null)

object Notifier {
    private fun channel(cat: String) = "updates_$cat"
    private fun label(cat: String) = when (cat) {
        NotifPrefs.ANIME -> "Anime"; NotifPrefs.MANGA -> "Manga"; NotifPrefs.APP -> "Aplikasi"; else -> "Donghua"
    }

    fun createChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        (NotifPrefs.CATEGORIES + NotifPrefs.APP).forEach {
            nm.createNotificationChannel(NotificationChannel(channel(it), "Pembaruan ${label(it)}", NotificationManager.IMPORTANCE_DEFAULT))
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
                    .setSmallIcon(android.R.drawable.stat_notify_more)
                    .setContentTitle(u.title).setContentText(u.text)
                    .setGroup("group_$cat").setAutoCancel(true).setContentIntent(pi).build()
                nm.notify((cat + u.title + u.text).hashCode(), n)
            }
            val extra = list.size - 5
            val summary = NotificationCompat.Builder(ctx, channel(cat))
                .setSmallIcon(android.R.drawable.stat_notify_more)
                .setContentTitle("Pembaruan ${label(cat)}")
                .setContentText(if (extra > 0) "${list.size} pembaruan baru" else "${list.size} pembaruan baru")
                .setGroup("group_$cat").setGroupSummary(true).setAutoCancel(true).build()
            nm.notify(("summary_$cat").hashCode(), summary)
        }
    }
}
