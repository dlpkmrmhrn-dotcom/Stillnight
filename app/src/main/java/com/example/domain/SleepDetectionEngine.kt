package com.example.domain

import java.util.Calendar

/**
 * Pure, deterministic sleep detection engine implementing:
 * 1. Last phone usage tracking (e.g., screen turns off at 10:00 PM).
 * 2. Delayed onset confirmation (checks after [SleepRules.onsetCheckDelayMinutes], default 30 min).
 *    If no sustained activity occurred during that check window, sleep start is anchored
 *    retroactively to the exact last-usage timestamp (10:00 PM, NOT 10:30 PM).
 * 3. Brief interruption filtering (e.g., a 2-minute phone call at 2:00 AM or a quick screen glance).
 *    If the interruption ends within [SleepRules.maxBriefInterruptionMinutes], it is logged as
 *    a brief interruption and NEVER ends the sleep session or counts as wake time.
 * 4. Accurate wake logging on morning alarm dismissal or sustained wakeful phone activity.
 */
object SleepDetectionEngine {

    private const val MINUTE_MS = 60_000L

    /**
     * Checks whether [timestampMs] falls inside the configured overnight bedtime window
     * (handles windows wrapping past midnight, e.g., 21:00 -> 04:00).
     */
    fun isInBedtimeWindow(timestampMs: Long, rules: SleepRules): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val start = rules.bedtimeWindowStartHour
        val end = rules.bedtimeWindowEndHour
        return if (start <= end) {
            hour in start until end
        } else {
            hour >= start || hour < end
        }
    }

    /**
     * Evaluates a live [LiveSleepSnapshot] at [nowMs].
     * If the 30-minute (configurable) inactivity check has elapsed without disqualifying usage,
     * transitions from [SleepTrackingState.PENDING_ONSET] -> [SleepTrackingState.SLEEPING]
     * while anchoring [LiveSleepSnapshot.confirmedSleepStartMs] back to [LiveSleepSnapshot.pendingLastUsageMs].
     */
    fun evaluatePendingCheck(
        snapshot: LiveSleepSnapshot,
        nowMs: Long,
        rules: SleepRules,
    ): LiveSleepSnapshot {
        val lastUsage = snapshot.pendingLastUsageMs ?: return snapshot
        if (snapshot.state != SleepTrackingState.PENDING_ONSET) return snapshot

        val requiredDelayMs = rules.onsetCheckDelayMinutes.coerceAtLeast(1) * MINUTE_MS
        return if (nowMs - lastUsage >= requiredDelayMs) {
            snapshot.copy(
                state = SleepTrackingState.SLEEPING,
                confirmedSleepStartMs = lastUsage,
                pendingCheckDueMs = lastUsage + requiredDelayMs,
                lastDetectedEventMs = nowMs,
                lastEventSummary = "30-min check passed — sleep anchored to ${TimeFormatters.formatTime(lastUsage)}",
            )
        } else {
            snapshot
        }
    }

    /**
     * Processes a single live event into an updated [LiveSleepSnapshot] and, when a sleep
     * session finishes, returns the completed [AnalyzedSleepResult].
     */
    fun reduceLiveEvent(
        current: LiveSleepSnapshot,
        event: SleepEvent,
        rules: SleepRules,
        source: SleepSource = SleepSource.LIVE_MONITOR,
    ): Pair<LiveSleepSnapshot, AnalyzedSleepResult?> {
        // First check if a pending 30-min window already matured before this event arrived.
        val evaluated = evaluatePendingCheck(current, event.timestampMs, rules)
        val onsetDelayMs = rules.onsetCheckDelayMinutes.coerceAtLeast(1) * MINUTE_MS
        val maxBriefMs = rules.maxBriefInterruptionMinutes.coerceAtLeast(1) * MINUTE_MS

        return when (event.type) {
            SleepEventType.MANUAL_SLEEP_START -> {
                val snap = LiveSleepSnapshot(
                    state = SleepTrackingState.PENDING_ONSET,
                    pendingLastUsageMs = event.timestampMs,
                    pendingCheckDueMs = event.timestampMs + onsetDelayMs,
                    lastDetectedEventMs = event.timestampMs,
                    lastEventSummary = "Checking inactivity for ${rules.onsetCheckDelayMinutes} min from ${TimeFormatters.formatTime(event.timestampMs)}",
                )
                snap to null
            }

            SleepEventType.SCREEN_OFF -> {
                when (evaluated.state) {
                    SleepTrackingState.AWAKE -> {
                        val snap = evaluated.copy(
                            state = SleepTrackingState.PENDING_ONSET,
                            pendingLastUsageMs = event.timestampMs,
                            pendingCheckDueMs = event.timestampMs + onsetDelayMs,
                            lastDetectedEventMs = event.timestampMs,
                            lastEventSummary = "Last usage at ${TimeFormatters.formatTime(event.timestampMs)} — check due ${TimeFormatters.formatTime(event.timestampMs + onsetDelayMs)}",
                        )
                        snap to null
                    }

                    SleepTrackingState.PENDING_ONSET -> {
                        // Phone used again before 30 minutes passed -> restart countdown from new last usage.
                        val snap = evaluated.copy(
                            pendingLastUsageMs = event.timestampMs,
                            pendingCheckDueMs = event.timestampMs + onsetDelayMs,
                            lastDetectedEventMs = event.timestampMs,
                            lastEventSummary = "Phone activity reset check — new last usage ${TimeFormatters.formatTime(event.timestampMs)}",
                        )
                        snap to null
                    }

                    SleepTrackingState.SLEEPING -> {
                        evaluated.copy(
                            lastDetectedEventMs = event.timestampMs,
                            lastEventSummary = "Still asleep at ${TimeFormatters.formatTime(event.timestampMs)}",
                        ) to null
                    }

                    SleepTrackingState.IN_INTERRUPTION -> {
                        // User finished glancing at the screen -> decide if brief or real wake.
                        val interStart = evaluated.activeInterruptionStartMs ?: event.timestampMs
                        val durationMs = (event.timestampMs - interStart).coerceAtLeast(0L)
                        val type = evaluated.activeInterruptionType ?: InterruptionType.SCREEN_CHECK
                        // If a call is still active, wait for CALL_ENDED instead of closing on screen-off.
                        if (evaluated.activeCallInProgress && type == InterruptionType.PHONE_CALL) {
                            evaluated to null
                        } else if (durationMs <= maxBriefMs) {
                            val record = InterruptionRecord(
                                startMs = interStart,
                                endMs = event.timestampMs,
                                type = type,
                                isBrief = true,
                                label = if (type == InterruptionType.PHONE_CALL) "Brief call" else "Quick check",
                            )
                            evaluated.copy(
                                state = SleepTrackingState.SLEEPING,
                                activeInterruptionStartMs = null,
                                activeInterruptionType = null,
                                activeCallInProgress = false,
                                interruptions = evaluated.interruptions + record,
                                lastDetectedEventMs = event.timestampMs,
                                lastEventSummary = "Ignored brief ${record.durationMinutes}-min ${if (type == InterruptionType.PHONE_CALL) "call" else "check"} at ${TimeFormatters.formatTime(interStart)}",
                            ) to null
                        } else {
                            // Sustained interruption exceeded brief threshold -> count as wake time.
                            val result = finalizeSession(
                                sleepStartMs = evaluated.confirmedSleepStartMs ?: interStart,
                                wakeTimeMs = interStart,
                                onsetConfirmedAtMs = evaluated.pendingCheckDueMs ?: (evaluated.confirmedSleepStartMs ?: interStart),
                                interruptions = evaluated.interruptions,
                                wakeSource = WakeSource.SUSTAINED_USAGE,
                                rules = rules,
                                source = source,
                            )
                            LiveSleepSnapshot(
                                state = SleepTrackingState.AWAKE,
                                lastDetectedEventMs = event.timestampMs,
                                lastEventSummary = "Wake logged at ${TimeFormatters.formatTime(interStart)} after sustained usage",
                            ) to result
                        }
                    }
                }
            }

            SleepEventType.SCREEN_ON, SleepEventType.USER_PRESENT -> {
                when (evaluated.state) {
                    SleepTrackingState.PENDING_ONSET -> {
                        // User picked up the phone before 30 min completed -> keep monitoring from latest activity.
                        evaluated.copy(
                            pendingLastUsageMs = event.timestampMs,
                            pendingCheckDueMs = event.timestampMs + onsetDelayMs,
                            lastDetectedEventMs = event.timestampMs,
                            lastEventSummary = "Activity during check window — timer reset",
                        ) to null
                    }

                    SleepTrackingState.SLEEPING -> {
                        // Enter potential brief interruption; do NOT count as wake yet.
                        evaluated.copy(
                            state = SleepTrackingState.IN_INTERRUPTION,
                            activeInterruptionStartMs = event.timestampMs,
                            activeInterruptionType = if (evaluated.activeCallInProgress) {
                                InterruptionType.PHONE_CALL
                            } else {
                                InterruptionType.SCREEN_CHECK
                            },
                            lastDetectedEventMs = event.timestampMs,
                            lastEventSummary = "Screen woke at ${TimeFormatters.formatTime(event.timestampMs)} — checking if brief",
                        ) to null
                    }

                    SleepTrackingState.IN_INTERRUPTION -> {
                        val interStart = evaluated.activeInterruptionStartMs ?: event.timestampMs
                        val elapsedMs = event.timestampMs - interStart
                        if (elapsedMs > maxBriefMs && !evaluated.activeCallInProgress) {
                            val result = finalizeSession(
                                sleepStartMs = evaluated.confirmedSleepStartMs ?: interStart,
                                wakeTimeMs = interStart,
                                onsetConfirmedAtMs = evaluated.pendingCheckDueMs ?: (evaluated.confirmedSleepStartMs ?: interStart),
                                interruptions = evaluated.interruptions,
                                wakeSource = WakeSource.SUSTAINED_USAGE,
                                rules = rules,
                                source = source,
                            )
                            LiveSleepSnapshot(
                                state = SleepTrackingState.AWAKE,
                                lastDetectedEventMs = event.timestampMs,
                                lastEventSummary = "Wake confirmed at ${TimeFormatters.formatTime(interStart)}",
                            ) to result
                        } else {
                            evaluated to null
                        }
                    }

                    SleepTrackingState.AWAKE -> evaluated to null
                }
            }

            SleepEventType.CALL_STARTED -> {
                when (evaluated.state) {
                    SleepTrackingState.SLEEPING -> {
                        evaluated.copy(
                            state = SleepTrackingState.IN_INTERRUPTION,
                            activeInterruptionStartMs = event.timestampMs,
                            activeInterruptionType = InterruptionType.PHONE_CALL,
                            activeCallInProgress = true,
                            lastDetectedEventMs = event.timestampMs,
                            lastEventSummary = "Phone call started at ${TimeFormatters.formatTime(event.timestampMs)} — monitoring duration",
                        ) to null
                    }

                    SleepTrackingState.IN_INTERRUPTION -> {
                        // Upgrade screen-on interruption to phone call.
                        evaluated.copy(
                            activeInterruptionType = InterruptionType.PHONE_CALL,
                            activeCallInProgress = true,
                            lastDetectedEventMs = event.timestampMs,
                            lastEventSummary = "Call detected at ${TimeFormatters.formatTime(event.timestampMs)}",
                        ) to null
                    }

                    SleepTrackingState.PENDING_ONSET -> {
                        evaluated.copy(
                            activeCallInProgress = true,
                            pendingLastUsageMs = event.timestampMs,
                            pendingCheckDueMs = event.timestampMs + onsetDelayMs,
                            lastDetectedEventMs = event.timestampMs,
                            lastEventSummary = "Call during onset window — check reset",
                        ) to null
                    }

                    SleepTrackingState.AWAKE -> evaluated.copy(activeCallInProgress = true) to null
                }
            }

            SleepEventType.CALL_ENDED -> {
                when (evaluated.state) {
                    SleepTrackingState.IN_INTERRUPTION -> {
                        val interStart = evaluated.activeInterruptionStartMs ?: event.timestampMs
                        val durationMs = (event.timestampMs - interStart).coerceAtLeast(0L)
                        if (durationMs <= maxBriefMs) {
                            val record = InterruptionRecord(
                                startMs = interStart,
                                endMs = event.timestampMs,
                                type = InterruptionType.PHONE_CALL,
                                isBrief = true,
                                label = event.label.ifBlank { "Brief phone call" },
                            )
                            evaluated.copy(
                                state = SleepTrackingState.SLEEPING,
                                activeInterruptionStartMs = null,
                                activeInterruptionType = null,
                                activeCallInProgress = false,
                                interruptions = evaluated.interruptions + record,
                                lastDetectedEventMs = event.timestampMs,
                                lastEventSummary = "Call lasted ${record.durationMinutes} min — treated as brief interruption, sleep continued",
                            ) to null
                        } else {
                            // Long call exceeds brief threshold -> treated as wake time.
                            val record = InterruptionRecord(
                                startMs = interStart,
                                endMs = event.timestampMs,
                                type = InterruptionType.PHONE_CALL,
                                isBrief = false,
                                label = event.label.ifBlank { "Extended phone call" },
                            )
                            val result = finalizeSession(
                                sleepStartMs = evaluated.confirmedSleepStartMs ?: interStart,
                                wakeTimeMs = interStart,
                                onsetConfirmedAtMs = evaluated.pendingCheckDueMs ?: (evaluated.confirmedSleepStartMs ?: interStart),
                                interruptions = evaluated.interruptions + record,
                                wakeSource = WakeSource.SUSTAINED_USAGE,
                                rules = rules,
                                source = source,
                            )
                            LiveSleepSnapshot(
                                state = SleepTrackingState.AWAKE,
                                lastDetectedEventMs = event.timestampMs,
                                lastEventSummary = "Call exceeded ${rules.maxBriefInterruptionMinutes} min — wake logged at ${TimeFormatters.formatTime(interStart)}",
                            ) to result
                        }
                    }

                    SleepTrackingState.PENDING_ONSET -> {
                        evaluated.copy(
                            activeCallInProgress = false,
                            pendingLastUsageMs = event.timestampMs,
                            pendingCheckDueMs = event.timestampMs + onsetDelayMs,
                            lastDetectedEventMs = event.timestampMs,
                            lastEventSummary = "Call ended at ${TimeFormatters.formatTime(event.timestampMs)} — 30-min check restarted",
                        ) to null
                    }

                    else -> evaluated.copy(activeCallInProgress = false) to null
                }
            }

            SleepEventType.ALARM_DISMISSED, SleepEventType.MANUAL_WAKE -> {
                val wakeSource = if (event.type == SleepEventType.ALARM_DISMISSED) {
                    WakeSource.ALARM_DISMISSAL
                } else {
                    WakeSource.MANUAL_STOP
                }
                val startMs = evaluated.confirmedSleepStartMs ?: evaluated.pendingLastUsageMs
                if (startMs != null && event.timestampMs > startMs) {
                    val result = finalizeSession(
                        sleepStartMs = startMs,
                        wakeTimeMs = event.timestampMs,
                        onsetConfirmedAtMs = evaluated.pendingCheckDueMs ?: startMs,
                        interruptions = evaluated.interruptions,
                        wakeSource = wakeSource,
                        rules = rules,
                        source = source,
                    )
                    LiveSleepSnapshot(
                        state = SleepTrackingState.AWAKE,
                        lastDetectedEventMs = event.timestampMs,
                        lastEventSummary = if (wakeSource == WakeSource.ALARM_DISMISSAL) {
                            "Morning alarm dismissed at ${TimeFormatters.formatTime(event.timestampMs)} — slept ${TimeFormatters.formatDuration(result.netSleepMinutes)}"
                        } else {
                            "Wake logged at ${TimeFormatters.formatTime(event.timestampMs)}"
                        },
                    ) to result
                } else {
                    LiveSleepSnapshot(
                        state = SleepTrackingState.AWAKE,
                        lastDetectedEventMs = event.timestampMs,
                        lastEventSummary = "Alarm dismissed — no active sleep session to close",
                    ) to null
                }
            }
        }
    }

    /**
     * Retroactively analyzes a chronological stream of events (e.g., from Android [android.app.usage.UsageStatsManager]
     * or the built-in Night Simulator) and returns the best detected sleep session.
     */
    fun analyzeTimeline(
        events: List<SleepEvent>,
        rules: SleepRules,
        analysisNowMs: Long,
        source: SleepSource = SleepSource.AUTO_USAGE_STATS,
    ): AnalyzedSleepResult? {
        if (events.isEmpty()) return null
        val sorted = events.sortedBy { it.timestampMs }

        var snapshot = LiveSleepSnapshot()
        val completedSessions = mutableListOf<AnalyzedSleepResult>()

        for (event in sorted) {
            val (next, completed) = reduceLiveEvent(snapshot, event, rules, source)
            snapshot = next
            if (completed != null && completed.totalSpanMinutes >= rules.onsetCheckDelayMinutes) {
                completedSessions.add(completed)
            }
        }

        // After the last recorded event, check if the 30-min inactivity threshold elapsed before analysisNowMs.
        val afterCheck = evaluatePendingCheck(snapshot, analysisNowMs, rules)
        if (afterCheck.confirmedSleepStartMs != null && afterCheck.state != SleepTrackingState.AWAKE) {
            val ongoing = finalizeSession(
                sleepStartMs = afterCheck.confirmedSleepStartMs,
                wakeTimeMs = analysisNowMs,
                onsetConfirmedAtMs = afterCheck.pendingCheckDueMs ?: afterCheck.confirmedSleepStartMs,
                interruptions = afterCheck.interruptions,
                wakeSource = WakeSource.ESTIMATED_ONGOING,
                rules = rules,
                source = source,
            )
            if (ongoing.totalSpanMinutes >= rules.onsetCheckDelayMinutes) {
                completedSessions.add(ongoing)
            }
        }

        // Prefer the longest valid sleep session in the analyzed window (ignores tiny daytime idle gaps).
        return completedSessions.maxByOrNull { it.totalSpanMinutes }
    }

    fun finalizeSession(
        sleepStartMs: Long,
        wakeTimeMs: Long,
        onsetConfirmedAtMs: Long,
        interruptions: List<InterruptionRecord>,
        wakeSource: WakeSource,
        rules: SleepRules,
        source: SleepSource,
    ): AnalyzedSleepResult {
        val totalMs = (wakeTimeMs - sleepStartMs).coerceAtLeast(0L)
        val totalMinutes = ((totalMs + 30_000L) / MINUTE_MS).toInt()
        val briefInterruptions = interruptions.filter { it.isBrief }
        val briefMs = briefInterruptions.sumOf { it.durationMs }
        val briefMinutes = ((briefMs + 30_000L) / MINUTE_MS).toInt()
        val netMinutes = if (rules.deductBriefInterruptions) {
            (totalMinutes - briefMinutes).coerceAtLeast(0)
        } else {
            totalMinutes
        }
        val efficiency = if (totalMinutes > 0) {
            (((totalMinutes - briefMinutes).coerceAtLeast(0) * 100f) / totalMinutes).toInt().coerceIn(0, 100)
        } else {
            100
        }

        val wakeLabel = when (wakeSource) {
            WakeSource.ALARM_DISMISSAL -> "morning alarm dismissal"
            WakeSource.SUSTAINED_USAGE -> "sustained morning phone use"
            WakeSource.MANUAL_STOP -> "manual wake confirmation"
            WakeSource.ESTIMATED_ONGOING -> "current check time"
        }

        val interruptionSummary = if (briefInterruptions.isEmpty()) {
            "no interruptions"
        } else {
            val plural = if (briefInterruptions.size == 1) "interruption" else "interruptions"
            "${briefInterruptions.size} brief $plural (${briefMinutes}m) ignored as wake time"
        }

        val explanation = "Last usage at ${TimeFormatters.formatTime(sleepStartMs)} passed the " +
            "${rules.onsetCheckDelayMinutes}-min check at ${TimeFormatters.formatTime(onsetConfirmedAtMs)}. " +
            "Ended via $wakeLabel at ${TimeFormatters.formatTime(wakeTimeMs)} ($interruptionSummary)."

        return AnalyzedSleepResult(
            sleepStartMs = sleepStartMs,
            wakeTimeMs = wakeTimeMs,
            onsetConfirmedAtMs = onsetConfirmedAtMs,
            totalSpanMinutes = totalMinutes,
            netSleepMinutes = netMinutes,
            briefInterruptionMinutes = briefMinutes,
            efficiencyPercent = efficiency,
            wakeSource = wakeSource,
            interruptions = interruptions,
            sleepSource = source,
            explanation = explanation,
        )
    }
}
