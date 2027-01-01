package com.example.tracking

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * Schedules the delayed inactivity verification check (default: 30 minutes after last phone usage).
 * When it fires, [SleepCheckReceiver] evaluates whether the user stayed off their phone for the full
 * 30 minutes and, if so, anchors the sleep start time retroactively to the last-usage timestamp.
 */
object SleepCheckScheduler {

    const val ACTION_CHECK_SLEEP_ONSET = "com.example.stillnight.ACTION_CHECK_SLEEP_ONSET"
    private const val REQUEST_CODE = 4201

    fun scheduleCheck(context: Context, triggerAtMs: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = buildPendingIntent(context)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
        }
    }

    fun cancelCheck(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(buildPendingIntent(context))
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, SleepCheckReceiver::class.java).apply {
            action = ACTION_CHECK_SLEEP_ONSET
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
