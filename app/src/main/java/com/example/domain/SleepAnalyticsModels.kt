package com.example.domain

enum class SleepMood(val label: String, val scoreHint: String) {
    GREAT("Refreshed", "Energized"),
    GOOD("Rested", "Steady"),
    OKAY("Fair", "Mild fatigue"),
    TIRED("Groggy", "Low energy"),
}

enum class HabitTag(val id: String, val label: String) {
    CAFFEINE("caffeine", "Late caffeine"),
    LATE_SCREEN("late_screen", "Late screen"),
    EXERCISE("exercise", "Workout"),
    STRESS("stress", "Stress"),
    READING("reading", "Reading"),
    NAP("nap", "Daytime nap"),
    ALCOHOL("alcohol", "Alcohol"),
    COOL_ROOM("cool_room", "Cool room"),
}

data class SleepScoreBreakdown(
    val totalScore: Int,
    val durationScore: Int,      // 0..50
    val efficiencyScore: Int,    // 0..25
    val consistencyScore: Int,   // 0..25
    val gradeLabel: String,
    val bedtimeDeltaMinutes: Int, // signed delta from target bedtime
)

data class RegularityBarItem(
    val sessionId: Long,
    val dateLabel: String,
    val dayShort: String,
    /** Normalized start offset within [0f, 1f] of the 20:00 -> 11:00 clock window. */
    val startFraction: Float,
    /** Normalized end offset within [0f, 1f] of the 20:00 -> 11:00 clock window. */
    val endFraction: Float,
    val sleepStartMs: Long,
    val wakeTimeMs: Long,
    val netSleepMinutes: Int,
    val meetsGoal: Boolean,
)

data class CalendarDayCell(
    val epochDayKey: String,
    val dayNumber: Int,
    val isCurrentMonth: Boolean,
    val isToday: Boolean,
    val sessionId: Long?,
    val netSleepMinutes: Int,
    val sleepScore: Int?,
    val goalRatio: Float, // 0f..1f+
)

data class WeeklyComparison(
    val thisWeekAverageMinutes: Int,
    val previousWeekAverageMinutes: Int,
    val deltaMinutes: Int, // positive = slept more this week
    val thisWeekCount: Int,
    val previousWeekCount: Int,
)

data class ChecklistItem(
    val id: String,
    val label: String,
    val completed: Boolean,
)
