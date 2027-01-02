package org.skink.browser.downloads

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.skink.browser.SkinkApplication

/**
 * Receives exact-time [android.app.AlarmManager] wakeups to dispatch scheduled downloads.
 */
class ScheduledDownloadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        schedulerFor(context)?.dispatchDue()
    }

    companion object {
        @Volatile
        var activeScheduler: DownloadScheduler? = null

        /**
         * Prefers the running scheduler. After process death the application's lazy
         * singleton is created, which loads pending schedules from the store.
         */
        fun schedulerFor(context: Context): DownloadScheduler? {
            activeScheduler?.let { return it }
            val app = context.applicationContext as? SkinkApplication ?: return null
            return app.downloadScheduler.also { activeScheduler = it }
        }
    }
}

/**
 * [androidx.work.WorkManager] fallback worker when exact-alarm permission is unavailable.
 */
class ScheduledDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : Worker(appContext, params) {
    override fun doWork(): Result {
        ScheduledDownloadReceiver.schedulerFor(applicationContext)?.dispatchDue()
        return Result.success()
    }
}
