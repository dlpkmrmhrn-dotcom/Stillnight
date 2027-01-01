package com.example.alarm

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.StillnightApp
import com.example.domain.SleepEvent
import com.example.domain.SleepEventType
import com.example.domain.SleepSource
import com.example.tracking.SleepEventCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class WakeAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? StillnightApp ?: return
        when (intent.action) {
            WakeAlarmScheduler.ACTION_WAKE_ALARM_RING -> {
                showRingingNotification(context)
                val fullScreenIntent = Intent(context, AlarmRingingActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                runCatching { context.startActivity(fullScreenIntent) }
            }

            WakeAlarmScheduler.ACTION_WAKE_ALARM_DISMISS -> {
                dismissAlarmNotification(context)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val now = System.currentTimeMillis()
                        app.container.coordinator.handleEvent(
                            event = SleepEvent(now, SleepEventType.ALARM_DISMISSED, "Morning wake alarm dismissed"),
                            source = SleepSource.LIVE_MONITOR,
                            ignoreBedtimeWindow = true,
                        )
                        val rules = app.container.repository.getRules()
                        if (rules.alarmEnabled) {
                            WakeAlarmScheduler.scheduleNextAlarm(app, rules.alarmHour, rules.alarmMinute)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            WakeAlarmScheduler.ACTION_WAKE_ALARM_SNOOZE -> {
                dismissAlarmNotification(context)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val rules = app.container.repository.getRules()
                        WakeAlarmScheduler.scheduleSnooze(app, rules.snoozeMinutes)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    private fun showRingingNotification(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val fullScreenPending = PendingIntent.getActivity(
            context,
            6101,
            Intent(context, AlarmRingingActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val dismissPending = PendingIntent.getBroadcast(
            context,
            6102,
            Intent(context, WakeAlarmReceiver::class.java).apply {
                action = WakeAlarmScheduler.ACTION_WAKE_ALARM_DISMISS
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val snoozePending = PendingIntent.getBroadcast(
            context,
            6103,
            Intent(context, WakeAlarmReceiver::class.java).apply {
                action = WakeAlarmScheduler.ACTION_WAKE_ALARM_SNOOZE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, SleepEventCoordinator.CHANNEL_ALARM_ID)
            .setSmallIcon(R.drawable.ic_notif_moon)
            .setContentTitle("Good morning")
            .setContentText("Dismiss to calculate last night's sleep duration.")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setFullScreenIntent(fullScreenPending, true)
            .addAction(0, context.getString(R.string.action_snooze_alarm), snoozePending)
            .addAction(0, context.getString(R.string.action_dismiss_alarm), dismissPending)
            .build()

        context.getSystemService(NotificationManager::class.java)
            ?.notify(SleepEventCoordinator.NOTIF_ID_ALARM_RINGING, notification)
    }

    companion object {
        fun dismissAlarmNotification(context: Context) {
            context.getSystemService(NotificationManager::class.java)
                ?.cancel(SleepEventCoordinator.NOTIF_ID_ALARM_RINGING)
        }
    }
}
