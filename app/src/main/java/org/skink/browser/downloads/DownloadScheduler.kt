package org.skink.browser.downloads

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Named-queue scheduler with Main queue always present, priority ordering,
 * time/weekday execution windows, per-queue concurrency, and metered-network policy.
 */
class DownloadScheduler(
    private val engine: DownloadEngine,
    private val store: DownloadStore? = null,
    private val appContext: Context? = null
) {

    private val queueConcurrency = ConcurrentHashMap<String, Int>().apply {
        put("Main", 0) // 0 = unlimited (range 0..64)
    }
    private val queueEnabled = ConcurrentHashMap<String, Boolean>().apply {
        put("Main", true)
    }
    private val pending = mutableListOf<DownloadRequest>()
    @Volatile private var meteredPolicyState: MeteredNetworkPolicy = MeteredNetworkPolicy.ALLOW
    val meteredPolicy: MeteredNetworkPolicy get() = meteredPolicyState
    @Volatile var isNetworkMetered: Boolean = false

    init {
        if (appContext != null) {
            ScheduledDownloadReceiver.activeScheduler = this
        }
        store?.loadSchedulerState()?.let { state ->
            state.queues.forEach { q ->
                queueConcurrency[q.name] = q.concurrency.coerceIn(0, 64)
                queueEnabled[q.name] = q.enabled
            }
            MeteredNetworkPolicy.entries.firstOrNull { it.name == state.meteredPolicy }?.let { meteredPolicyState = it }
            pending.addAll(state.pending.filterNot { it.isPrivateTab })
            pending.sortByDescending { it.priority }
            dispatchDue()
        }
    }

    private fun persist() {
        val s = store ?: return
        runCatching {
            s.saveSchedulerState(
                SavedSchedulerState(
                    pending = pending.filterNot { it.isPrivateTab }.toList(),
                    queues = queueConcurrency.map { (name, conc) -> SavedQueueState(name, conc, queueEnabled[name] ?: true) },
                    meteredPolicy = meteredPolicy.name
                )
            )
        }
    }

    fun queueNames(): List<String> = (queueConcurrency.keys + "Main").distinct().sorted()

    fun setQueueConcurrency(queueName: String, max: Int) {
        queueConcurrency[queueName] = max.coerceIn(0, 64)
        persist()
    }

    fun getQueueConcurrency(queueName: String): Int = queueConcurrency[queueName] ?: 0

    fun setQueueEnabled(queueName: String, enabled: Boolean) {
        queueEnabled[queueName] = enabled
        persist()
        if (enabled) dispatchDue()
    }

    fun isQueueEnabled(queueName: String): Boolean = queueEnabled[queueName] ?: true

    @Synchronized
    fun updateNetworkMetered(metered: Boolean) {
        isNetworkMetered = metered
        if (metered && meteredPolicy == MeteredNetworkPolicy.PAUSE_ACTIVE) {
            pauseActiveForMetered()
        } else if (!metered) {
            resumePausedByMetered()
            dispatchDue()
        }
        persist()
    }

    @Synchronized
    fun setMeteredPolicy(policy: MeteredNetworkPolicy) {
        meteredPolicyState = policy
        if (policy == MeteredNetworkPolicy.PAUSE_ACTIVE && isNetworkMetered) {
            pauseActiveForMetered()
        } else if (policy != MeteredNetworkPolicy.PAUSE_ACTIVE) {
            resumePausedByMetered()
        }
        if (!isNetworkMetered || policy == MeteredNetworkPolicy.ALLOW) {
            dispatchDue()
        }
        persist()
    }

    private fun pauseActiveForMetered() {
        engine.records.value.filter { it.status.isActive }.forEach { record ->
            engine.pause(record.id, byPolicy = true)
        }
    }

    private fun resumePausedByMetered() {
        val ids = engine.records.value
            .filter { it.status == DownloadStatus.PAUSED && it.pausedByMetered }
            .map { it.id }
        ids.forEach { engine.resumeIfPausedByMetered(it) }
    }

    internal fun meteredPausedDownloadIds(): Set<String> =
        engine.records.value
            .filter { it.status == DownloadStatus.PAUSED && it.pausedByMetered }
            .map { it.id }
            .toSet()

    fun pendingCount(): Int = synchronized(this) { pending.size }

    @Synchronized
    fun schedule(request: DownloadRequest) {
        val q = request.queueName.ifBlank { "Main" }
        queueConcurrency.putIfAbsent(q, 0)
        queueEnabled.putIfAbsent(q, true)
        pending.add(request)
        pending.sortByDescending { it.priority }
        persist()
        dispatchDue()
    }

    @Synchronized
    fun dispatchDue(nowMs: Long = System.currentTimeMillis()) {
        if (isNetworkMetered && meteredPolicy != MeteredNetworkPolicy.ALLOW) return
        val it = pending.iterator()
        while (it.hasNext()) {
            val req = it.next()
            val q = req.queueName.ifBlank { "Main" }
            if (!isQueueEnabled(q)) continue
            if (req.scheduledAtMs > nowMs) continue
            if (!isAllowedAt(req, nowMs)) continue
            val limit = getQueueConcurrency(q)
            val activeInQueue = engine.allRecords().count {
                it.status.isActive && it.request.queueName.equals(q, ignoreCase = true)
            }
            if (limit > 0 && activeInQueue >= limit) continue
            it.remove()
            persist()
            engine.enqueue(req)
        }
        scheduleNextWakeup(nowMs)
    }

    private fun scheduleNextWakeup(nowMs: Long) {
        val ctx = appContext ?: return
        val nextMs = pending.mapNotNull { nextWakeupMs(it, nowMs) }.minOrNull() ?: return
        val alarmMgr = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = PendingIntent.getBroadcast(
            ctx,
            WAKEUP_REQUEST_CODE,
            Intent(ctx, ScheduledDownloadReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmMgr.canScheduleExactAlarms()
        if (canExact) {
            alarmMgr.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMs, pi)
        } else {
            alarmMgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMs, pi)
            val delayMs = (nextMs - nowMs).coerceAtLeast(0L)
            val work = OneTimeWorkRequestBuilder<ScheduledDownloadWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(ctx).enqueueUniqueWork(
                WAKEUP_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                work
            )
        }
    }

    companion object {
        private const val WAKEUP_REQUEST_CODE = 4401
        private const val WAKEUP_WORK_NAME = "skink_scheduled_download_wakeup"

        fun nextWakeupMs(request: DownloadRequest, nowMs: Long): Long? {
            if (request.allowedWeekdays == 0 || request.windowStartSec > request.windowEndSec) return null
            val earliest = maxOf(nowMs, request.scheduledAtMs)
            if (isAllowedAt(request, earliest)) return earliest

            val cal = Calendar.getInstance().apply { timeInMillis = earliest }
            for (dayOffset in 0..7) {
                val dayCal = (cal.clone() as Calendar).apply {
                    if (dayOffset > 0) add(Calendar.DAY_OF_YEAR, dayOffset)
                    set(Calendar.HOUR_OF_DAY, request.windowStartSec / 3600)
                    set(Calendar.MINUTE, (request.windowStartSec % 3600) / 60)
                    set(Calendar.SECOND, request.windowStartSec % 60)
                    set(Calendar.MILLISECOND, 0)
                }
                val candidate = dayCal.timeInMillis
                if (candidate >= earliest && isAllowedAt(request, candidate)) {
                    return candidate
                }
            }
            return null
        }

        fun isAllowedAt(request: DownloadRequest, epochMs: Long): Boolean {
            val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
            val dayBit = when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> 1 shl 0
                Calendar.TUESDAY -> 1 shl 1
                Calendar.WEDNESDAY -> 1 shl 2
                Calendar.THURSDAY -> 1 shl 3
                Calendar.FRIDAY -> 1 shl 4
                Calendar.SATURDAY -> 1 shl 5
                Calendar.SUNDAY -> 1 shl 6
                else -> 0
            }
            if ((request.allowedWeekdays and dayBit) == 0) return false
            val secOfDay = cal.get(Calendar.HOUR_OF_DAY) * 3600 +
                cal.get(Calendar.MINUTE) * 60 +
                cal.get(Calendar.SECOND)
            return secOfDay in request.windowStartSec..request.windowEndSec
        }
    }
}
