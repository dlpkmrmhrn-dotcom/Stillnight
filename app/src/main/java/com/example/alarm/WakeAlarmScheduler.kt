package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.MainActivity
import java.util.Calendar

object WakeAlarmScheduler {

    const val ACTION_WAKE_ALARM_RING = "com.example.stillnight.ACTION_WAKE_ALARM_RING"
    const val ACTION_WAKE_ALARM_DISMISS = "com.example.stillnight.ACTION_WAKE_ALARM_DISMISS"
    const val ACTION_WAKE_ALARM_SNOOZE = "com.example.stillnight.ACTION_WAKE_ALARM_SNOOZE"

    private const val REQUEST_RING = 5101
    private const val REQUEST_SHOW = 5102

    fun computeNextTriggerMs(hour: Int, minute: Int, nowMs: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMs + 1000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis
    }

    fun scheduleNextAlarm(context: Context, hour: Int, minute: Int): Long {
        val triggerAtMs = computeNextTriggerMs(hour, minute)
        scheduleAt(context, triggerAtMs)
        return triggerAtMs
    }

    fun scheduleSnooze(context: Context, snoozeMinutes: Int): Long {
        val triggerAtMs = System.currentTimeMillis() + snoozeMinutes.coerceAtLeast(1) * 60_000L
        scheduleAt(context, triggerAtMs)
        return triggerAtMs
    }

    private fun scheduleAt(context: Context, triggerAtMs: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val operation = buildRingPendingIntent(context)
        val showIntent = PendingIntent.getActivity(
            context,
            REQUEST_SHOW,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            val info = AlarmManager.AlarmClockInfo(triggerAtMs, showIntent)
            alarmManager.setAlarmClock(info, operation)
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, operation)
        }
    }

    fun cancelAlarm(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(buildRingPendingIntent(context))
    }

    private fun buildRingPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, WakeAlarmReceiver::class.java).apply {
            action = ACTION_WAKE_ALARM_RING
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_RING,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
