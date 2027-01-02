package com.example.domain

enum class SleepTrackingState {
    AWAKE,
    PENDING_ONSET,
    SLEEPING,
    IN_INTERRUPTION,
}

enum class SleepEventType {
    SCREEN_OFF,
    SCREEN_ON,
    USER_PRESENT,
    CALL_STARTED,
    CALL_ENDED,
    ALARM_DISMISSED,
    MANUAL_SLEEP_START,
    MANUAL_WAKE,
}

enum class InterruptionType {
    PHONE_CALL,
    SCREEN_CHECK,
    OTHER,
}

enum class WakeSource {
    ALARM_DISMISSAL,
    SUSTAINED_USAGE,
    MANUAL_STOP,
    ESTIMATED_ONGOING,
}

enum class SleepSource {
    AUTO_USAGE_STATS,
    LIVE_MONITOR,
    NIGHT_SIMULATOR,
    MANUAL,
}

data class SleepEvent(
    val timestampMs: Long,
    val type: SleepEventType,
    val label: String = "",
)

data class InterruptionRecord(
    val startMs: Long,
    val endMs: Long,
    val type: InterruptionType,
    val isBrief: Boolean,
    val label: String = "",
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
    val durationMinutes: Int get() = ((durationMs + 30_000L) / 60_000L).toInt().coerceAtLeast(if (durationMs > 0L) 1 else 0)
}

data class SleepRules(
    /** Minutes of inactivity after last phone usage before confirming sleep (default 30 min). */
    val onsetCheckDelayMinutes: Int = 30,
    /** Interruptions (calls or quick checks) at or under this length are NOT counted as wake time. */
    val maxBriefInterruptionMinutes: Int = 5,
    /** Nightly sleep goal in minutes (default 8h = 480 min). */
    val sleepGoalMinutes: Int = 480,
    /** Start hour (0..23) of the automatic bedtime detection window. */
    val bedtimeWindowStartHour: Int = 21,
    /** End hour (0..23) of the automatic bedtime detection window. */
    val bedtimeWindowEndHour: Int = 4,
    /** Morning alarm hour (0..23). */
    val alarmHour: Int = 6,
    /** Morning alarm minute (0..59). */
    val alarmMinute: Int = 30,
    /** Whether the built-in Stillnight morning alarm is active. */
    val alarmEnabled: Boolean = true,
    /** Whether to vibrate on the built-in alarm. */
    val alarmVibrate: Boolean = true,
    /** Whether to deduct brief interruptions from net sleep time (always logged regardless). */
    val deductBriefInterruptions: Boolean = false,
    /** Whether live background phone-off detection is enabled. */
    val autoDetectEnabled: Boolean = true,
    /** Whether call state interruption filtering is enabled. */
    val callFilteringEnabled: Boolean = true,
    /** User-selected snooze duration in minutes. */
    val snoozeMinutes: Int = 5,
    /** True-black #000000 theme toggle for ultra-dim bedside viewing. */
    val oledBedsideMode: Boolean = false,
    /** Target bedtime hour (0..23) used for consistency streaks and wind-down reminders. */
    val targetBedtimeHour: Int = 22,
    /** Target bedtime minute (0..59). */
    val targetBedtimeMinute: Int = 30,
    /** Whether daily bedtime wind-down reminder notification is enabled. */
    val windDownEnabled: Boolean = false,
    /** Minutes before target bedtime to fire the wind-down reminder. */
    val windDownMinutesBefore: Int = 45,
    /** Progressive volume fade-in duration for the morning alarm in seconds (0 = instant). */
    val alarmFadeInSeconds: Int = 45,
    /** Epoch ms of the last successful local JSON/CSV backup export. */
    val lastBackupMs: Long? = null,
)

data class LiveSleepSnapshot(
    val state: SleepTrackingState = SleepTrackingState.AWAKE,
    val pendingLastUsageMs: Long? = null,
    val pendingCheckDueMs: Long? = null,
    val confirmedSleepStartMs: Long? = null,
    val activeInterruptionStartMs: Long? = null,
    val activeInterruptionType: InterruptionType? = null,
    val interruptions: List<InterruptionRecord> = emptyList(),
    val activeCallInProgress: Boolean = false,
    val lastDetectedEventMs: Long? = null,
    val lastEventSummary: String = "Waiting for bedtime inactivity",
)

data class AnalyzedSleepResult(
    val sleepStartMs: Long,
    val wakeTimeMs: Long,
    val onsetConfirmedAtMs: Long,
    val totalSpanMinutes: Int,
    val netSleepMinutes: Int,
    val briefInterruptionMinutes: Int,
    val efficiencyPercent: Int,
    val wakeSource: WakeSource,
    val interruptions: List<InterruptionRecord>,
    val sleepSource: SleepSource,
    val explanation: String,
)
