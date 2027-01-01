package com.example.tracking

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import com.example.domain.AnalyzedSleepResult
import com.example.domain.SleepDetectionEngine
import com.example.domain.SleepEvent
import com.example.domain.SleepEventType
import com.example.domain.SleepRules
import com.example.domain.SleepSource

/**
 * Queries real device [UsageStatsManager] events over the past overnight window
 * and passes them through [SleepDetectionEngine] to estimate last phone usage,
 * confirm the 30-minute sleep onset window, filter brief calls/glances, and detect waking.
 */
object UsageStatsAnalyzer {

    private const val SCREEN_INTERACTIVE = 15       // UsageEvents.Event.SCREEN_INTERACTIVE
    private const val SCREEN_NON_INTERACTIVE = 16   // UsageEvents.Event.SCREEN_NON_INTERACTIVE
    private const val KEYGUARD_HIDDEN = 18          // UsageEvents.Event.KEYGUARD_HIDDEN

    private val dialerPackageHints = listOf("dialer", "incallui", "telecom", "phone")

    fun scanLastNight(
        context: Context,
        rules: SleepRules,
        nowMs: Long = System.currentTimeMillis(),
        lookbackHours: Int = 18,
    ): AnalyzedSleepResult? {
        if (!PermissionHelper.hasUsageAccess(context)) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val startMs = nowMs - lookbackHours * 3_600_000L

        val events = mutableListOf<SleepEvent>()
        var lastCallActive = false

        val usageEvents = usm.queryEvents(startMs, nowMs) ?: return null
        val event = UsageEvents.Event()

        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event)
            val pkg = event.packageName.orEmpty().lowercase()
            val isDialer = dialerPackageHints.any { pkg.contains(it) }

            when (event.eventType) {
                SCREEN_NON_INTERACTIVE -> {
                    if (lastCallActive) {
                        events.add(SleepEvent(event.timeStamp, SleepEventType.CALL_ENDED, "Call screen off"))
                        lastCallActive = false
                    }
                    events.add(SleepEvent(event.timeStamp, SleepEventType.SCREEN_OFF))
                }

                SCREEN_INTERACTIVE -> {
                    events.add(SleepEvent(event.timeStamp, SleepEventType.SCREEN_ON))
                }

                KEYGUARD_HIDDEN -> {
                    events.add(SleepEvent(event.timeStamp, SleepEventType.USER_PRESENT))
                }

                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    if (isDialer) {
                        events.add(SleepEvent(event.timeStamp, SleepEventType.CALL_STARTED, pkg))
                        lastCallActive = true
                    }
                }

                UsageEvents.Event.ACTIVITY_PAUSED -> {
                    if (isDialer && lastCallActive) {
                        events.add(SleepEvent(event.timeStamp, SleepEventType.CALL_ENDED, pkg))
                        lastCallActive = false
                    }
                }
            }
        }

        if (events.isEmpty()) return null
        return SleepDetectionEngine.analyzeTimeline(
            events = events,
            rules = rules,
            analysisNowMs = nowMs,
            source = SleepSource.AUTO_USAGE_STATS,
        )
    }

    /**
     * Finds the most recent screen-off / last-interaction timestamp in the past [lookbackHours].
     */
    fun getLastInteractionTimestamp(
        context: Context,
        nowMs: Long = System.currentTimeMillis(),
        lookbackHours: Int = 12,
    ): Long? {
        if (!PermissionHelper.hasUsageAccess(context)) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val startMs = nowMs - lookbackHours * 3_600_000L
        val usageEvents = usm.queryEvents(startMs, nowMs) ?: return null
        val event = UsageEvents.Event()
        var lastTimestamp: Long? = null
        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event)
            if (event.eventType == SCREEN_NON_INTERACTIVE || event.eventType == KEYGUARD_HIDDEN || event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                lastTimestamp = event.timeStamp
            }
        }
        return lastTimestamp
    }
}
