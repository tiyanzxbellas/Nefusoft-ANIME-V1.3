package id.nefusoft.anime.notify

import android.content.Context
import androidx.work.*
import id.nefusoft.anime.update.AppUpdater
import java.util.concurrent.TimeUnit

class UpdateWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ups = UpdateChecker.check(applicationContext)
        val app = runCatching { AppUpdater.updateForNotification(applicationContext) }.getOrNull()
        Notifier.show(applicationContext, if (app != null) ups + app else ups)
        return Result.success()
    }

    companion object {
        private const val NAME = "nefusoft_update_check"
        private val net = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        /** Interval minimum Android untuk tugas berkala = 15 menit. Tetap jalan walau aplikasi ditutup / HP restart. */
        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<UpdateWorker>(15, TimeUnit.MINUTES).setConstraints(net).build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, req)
        }
        fun runNow(ctx: Context) = WorkManager.getInstance(ctx)
            .enqueue(OneTimeWorkRequestBuilder<UpdateWorker>().setConstraints(net).build())
    }
}
