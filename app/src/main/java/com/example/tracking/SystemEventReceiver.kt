package com.example.tracking

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import com.example.StillnightApp
import com.example.alarm.WakeAlarmScheduler
import com.example.domain.SleepEvent
import com.example.domain.SleepEventType
import com.example.domain.SleepSource
import com.example.domain.SleepTrackingState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles:
 * - Screen off / on / unlock broadcasts (when registered dynamically in [StillnightApp])
 * - Incoming/outgoing phone call state transitions (for brief-call interruption filtering)
 * - Stock Android / Google / Samsung Clock alarm dismissal broadcasts
 * - Device reboot (reschedules active alarm & pending 30-minute onset check)
 */
class SystemEventReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val app = context.applicationContext as? StillnightApp ?: return
        val now = System.currentTimeMillis()
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val coordinator = app.container.coordinator
                when (action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        coordinator.handleEvent(SleepEvent(now, SleepEventType.SCREEN_OFF))
                    }

                    Intent.ACTION_SCREEN_ON -> {
                        coordinator.handleEvent(SleepEvent(now, SleepEventType.SCREEN_ON))
                    }

                    Intent.ACTION_USER_PRESENT -> {
                        coordinator.handleEvent(SleepEvent(now, SleepEventType.USER_PRESENT))
                    }

                    TelephonyManager.ACTION_PHONE_STATE_CHANGED -> {
                        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
                        when (state) {
                            TelephonyManager.EXTRA_STATE_OFFHOOK,
                            TelephonyManager.EXTRA_STATE_RINGING,
                            -> coordinator.handleEvent(
                                SleepEvent(now, SleepEventType.CALL_STARTED, "Phone call"),
                            )

                            TelephonyManager.EXTRA_STATE_IDLE -> coordinator.handleEvent(
                                SleepEvent(now, SleepEventType.CALL_ENDED, "Phone call"),
                            )
                        }
                    }

                    "com.android.deskclock.ALARM_DISMISS",
                    "com.android.deskclock.ALARM_DONE",
                    "com.google.android.deskclock.ALARM_DISMISS",
                    "com.google.android.deskclock.ALARM_DONE",
                    "com.samsung.sec.android.clockpackage.alarm.ALARM_STOPPED_IN_ALERT",
                    -> {
                        coordinator.handleEvent(
                            event = SleepEvent(now, SleepEventType.ALARM_DISMISSED, "System alarm dismissed"),
                            source = SleepSource.LIVE_MONITOR,
                            ignoreBedtimeWindow = true,
                        )
                    }

                    Intent.ACTION_BOOT_COMPLETED -> {
                        val rules = app.container.repository.getRules()
                        if (rules.alarmEnabled) {
                            WakeAlarmScheduler.scheduleNextAlarm(app, rules.alarmHour, rules.alarmMinute)
                        }
                        if (rules.windDownEnabled) {
                            com.example.alarm.WindDownScheduler.schedule(
                                app,
                                rules.targetBedtimeHour,
                                rules.targetBedtimeMinute,
                                rules.windDownMinutesBefore,
                            )
                        }
                        val snap = app.container.repository.getLiveSnapshot()
                        if (snap.state == SleepTrackingState.PENDING_ONSET) {
                            val due = snap.pendingCheckDueMs
                            if (due != null) {
                                if (due <= now) {
                                    coordinator.runDelayedOnsetCheck(now)
                                } else {
                                    SleepCheckScheduler.scheduleCheck(app, due)
                                }
                            }
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
