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
import com.example.MainActivity
import com.example.R
import com.example.StillnightApp
import com.example.domain.TimeFormatters
import com.example.tracking.SleepEventCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class WindDownReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != WindDownScheduler.ACTION_WIND_DOWN_REMINDER) return
        val app = context.applicationContext as? StillnightApp ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val rules = app.container.repository.getRules()
                if (rules.windDownEnabled) {
                    showReminder(
                        context = app,
                        bedtimeLabel = TimeFormatters.formatHourMinute(rules.targetBedtimeHour, rules.targetBedtimeMinute),
                    )
                    WindDownScheduler.schedule(
                        context = app,
                        targetBedtimeHour = rules.targetBedtimeHour,
                        targetBedtimeMinute = rules.targetBedtimeMinute,
                        minutesBefore = rules.windDownMinutesBefore,
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showReminder(context: Context, bedtimeLabel: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val openApp = PendingIntent.getActivity(
            context,
            6201,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(context, SleepEventCoordinator.CHANNEL_SLEEP_ID)
            .setSmallIcon(R.drawable.ic_notif_moon)
            .setContentTitle("Time to wind down")
            .setContentText("Target bedtime is $bedtimeLabel. Put your phone down to start your sleep check.")
            .setContentIntent(openApp)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        context.getSystemService(NotificationManager::class.java)?.notify(1003, notif)
    }
}
