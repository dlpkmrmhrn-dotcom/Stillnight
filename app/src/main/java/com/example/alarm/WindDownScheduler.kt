package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

object WindDownScheduler {

    const val ACTION_WIND_DOWN_REMINDER = "com.example.stillnight.ACTION_WIND_DOWN_REMINDER"
    private const val REQUEST_CODE = 5201

    fun computeNextTriggerMs(
        targetBedtimeHour: Int,
        targetBedtimeMinute: Int,
        minutesBefore: Int,
        nowMs: Long = System.currentTimeMillis(),
    ): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, targetBedtimeHour)
            set(Calendar.MINUTE, targetBedtimeMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MINUTE, -minutesBefore.coerceIn(5, 180))
            if (timeInMillis <= nowMs + 1000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis
    }

    fun schedule(
        context: Context,
        targetBedtimeHour: Int,
        targetBedtimeMinute: Int,
        minutesBefore: Int,
    ): Long {
        val triggerMs = computeNextTriggerMs(targetBedtimeHour, targetBedtimeMinute, minutesBefore)
        val am = context.getSystemService(AlarmManager::class.java) ?: return triggerMs
        val pi = buildPendingIntent(context)
        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
        } catch (_: SecurityException) {
            am.set(AlarmManager.RTC_WAKEUP, triggerMs, pi)
        }
        return triggerMs
    }

    fun cancel(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        am.cancel(buildPendingIntent(context))
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, WindDownReceiver::class.java).apply {
            action = ACTION_WIND_DOWN_REMINDER
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
