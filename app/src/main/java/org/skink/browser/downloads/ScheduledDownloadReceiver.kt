package org.skink.browser.downloads

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.Worker
import androidx.work.WorkerParameters

/**
 * Receives exact-time [android.app.AlarmManager] wakeups to dispatch scheduled downloads.
 */
class ScheduledDownloadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        activeScheduler?.dispatchDue()
    }

    companion object {
        @Volatile
        var activeScheduler: DownloadScheduler? = null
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
        ScheduledDownloadReceiver.activeScheduler?.dispatchDue()
        return Result.success()
    }
}
