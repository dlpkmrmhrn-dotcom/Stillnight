package com.example.tracking

import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.SleepRepository
import com.example.domain.SleepDetectionEngine
import com.example.domain.SleepEvent
import com.example.domain.SleepEventType
import com.example.domain.SleepSource
import com.example.domain.SleepTrackingState
import com.example.domain.TimeFormatters
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SleepEventCoordinator(
    private val appContext: Context,
    private val repository: SleepRepository,
) {
    private val mutex = Mutex()

    suspend fun handleEvent(
        event: SleepEvent,
        source: SleepSource = SleepSource.LIVE_MONITOR,
        ignoreBedtimeWindow: Boolean = false,
    ) = mutex.withLock {
        val rules = repository.getRules()
        if (!rules.autoDetectEnabled && source == SleepSource.LIVE_MONITOR && !ignoreBedtimeWindow &&
            event.type != SleepEventType.ALARM_DISMISSED && event.type != SleepEventType.MANUAL_WAKE
        ) {
            return@withLock
        }

        val current = repository.getLiveSnapshot()

        // Only start a new pending sleep onset check from SCREEN_OFF if within the bedtime window
        // (unless explicitly started by the user).
        if (current.state == SleepTrackingState.AWAKE &&
            event.type == SleepEventType.SCREEN_OFF &&
            !ignoreBedtimeWindow &&
            !SleepDetectionEngine.isInBedtimeWindow(event.timestampMs, rules)
        ) {
            return@withLock
        }

        // Ignore call events if user disabled call filtering
        if (!rules.callFilteringEnabled &&
            (event.type == SleepEventType.CALL_STARTED || event.type == SleepEventType.CALL_ENDED)
        ) {
            return@withLock
        }

        val (updated, completed) = SleepDetectionEngine.reduceLiveEvent(
            current = current,
            event = event,
            rules = rules,
            source = source,
        )

        repository.saveLiveSnapshot(updated)

        // Manage the 30-minute delayed inactivity check alarm.
        when (updated.state) {
            SleepTrackingState.PENDING_ONSET -> {
                val dueMs = updated.pendingCheckDueMs
                if (dueMs != null && dueMs > System.currentTimeMillis()) {
                    SleepCheckScheduler.scheduleCheck(appContext, dueMs)
                }
            }

            SleepTrackingState.SLEEPING,
            SleepTrackingState.IN_INTERRUPTION,
            SleepTrackingState.AWAKE,
            -> {
                SleepCheckScheduler.cancelCheck(appContext)
            }
        }

        if (completed != null) {
            repository.saveAnalyzedSession(completed)
            postStatusNotification(
                title = "Sleep logged: ${TimeFormatters.formatDuration(completed.netSleepMinutes)}",
                body = "From ${TimeFormatters.formatTime(completed.sleepStartMs)} to ${TimeFormatters.formatTime(completed.wakeTimeMs)}",
                notificationId = NOTIF_ID_SESSION_SAVED,
            )
        }
    }

    suspend fun runDelayedOnsetCheck(nowMs: Long = System.currentTimeMillis()) = mutex.withLock {
        val rules = repository.getRules()
        val current = repository.getLiveSnapshot()
        if (current.state != SleepTrackingState.PENDING_ONSET) return@withLock

        val updated = SleepDetectionEngine.evaluatePendingCheck(current, nowMs, rules)
        if (updated != current) {
            repository.saveLiveSnapshot(updated)
            if (updated.state == SleepTrackingState.SLEEPING && updated.confirmedSleepStartMs != null) {
                postStatusNotification(
                    title = "Sleep confirmed",
                    body = "30 min inactive — counting sleep from ${TimeFormatters.formatTime(updated.confirmedSleepStartMs)}.",
                    notificationId = NOTIF_ID_SLEEP_STATUS,
                )
            }
        } else {
            val dueMs = current.pendingCheckDueMs
            if (dueMs != null && dueMs > nowMs) {
                SleepCheckScheduler.scheduleCheck(appContext, dueMs)
            }
        }
    }

    suspend fun cancelActiveCheck() = mutex.withLock {
        SleepCheckScheduler.cancelCheck(appContext)
        repository.saveLiveSnapshot(
            com.example.domain.LiveSleepSnapshot(
                lastEventSummary = "Sleep check paused by user",
                lastDetectedEventMs = System.currentTimeMillis(),
            ),
        )
    }

    private fun postStatusNotification(title: String, body: String, notificationId: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val nm = appContext.getSystemService(NotificationManager::class.java) ?: return
        val notification = NotificationCompat.Builder(appContext, CHANNEL_SLEEP_ID)
            .setSmallIcon(R.drawable.ic_notif_moon)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .build()
        nm.notify(notificationId, notification)
    }

    companion object {
        const val CHANNEL_ALARM_ID = "stillnight_alarm_channel"
        const val CHANNEL_SLEEP_ID = "stillnight_sleep_channel"
        const val NOTIF_ID_SLEEP_STATUS = 1001
        const val NOTIF_ID_SESSION_SAVED = 1002
        const val NOTIF_ID_ALARM_RINGING = 2001
    }
}
