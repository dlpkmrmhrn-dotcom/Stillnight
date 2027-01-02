package com.example.domain

import com.example.data.SleepSessionWithInterruptions
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure on-device sleep intelligence engine powering:
 * - Transparent 0–100 Sleep Score (Duration 50%, Restfulness 25%, Consistency 25%)
 * - Trailing 7-night sleep debt / surplus
 * - Bedtime consistency streak
 * - Horizontal regularity drift series (shared 20:00 -> 11:00 clock axis)
 * - Monthly sleep calendar heatmap grid
 * - Week-over-week average comparison
 */
object SleepAnalyticsEngine {

    const val WINDOW_START_MINUTE_OF_DAY = 20 * 60 // 8:00 PM
    const val WINDOW_END_MINUTE_OF_DAY = 35 * 60   // 11:00 AM next day (24 + 11)
    private const val WINDOW_SPAN = (WINDOW_END_MINUTE_OF_DAY - WINDOW_START_MINUTE_OF_DAY).toFloat()

    /**
     * Maps an epoch timestamp into continuous bedtime-centered minutes
     * (e.g., 10:00 PM -> 1320, 1:00 AM -> 1500, 6:30 AM -> 1830).
     */
    fun toBedtimeCycleMinutes(epochMs: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
        val mins = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return if (mins < 15 * 60) mins + 24 * 60 else mins
    }

    fun targetBedtimeCycleMinutes(rules: SleepRules): Int {
        val mins = rules.targetBedtimeHour * 60 + rules.targetBedtimeMinute
        return if (mins < 15 * 60) mins + 24 * 60 else mins
    }

    fun computeScore(
        sleepStartMs: Long,
        netSleepMinutes: Int,
        efficiencyPercent: Int,
        rules: SleepRules,
    ): SleepScoreBreakdown {
        val goal = rules.sleepGoalMinutes.coerceAtLeast(240)

        // Duration (0..50): full points at 95%–110% of goal; gentle drop for short/oversleep.
        val ratio = netSleepMinutes.toFloat() / goal.toFloat()
        val durationPoints = when {
            ratio >= 0.95f && ratio <= 1.12f -> 50
            ratio < 0.95f -> ((ratio / 0.95f) * 50f).roundToInt().coerceIn(0, 50)
            else -> ((1f - (ratio - 1.12f) * 0.6f) * 50f).roundToInt().coerceIn(30, 50)
        }

        // Restfulness / Efficiency (0..25): directly scaled from percentage without brief interruptions.
        val efficiencyPoints = ((efficiencyPercent.coerceIn(0, 100) / 100f) * 25f).roundToInt()

        // Consistency (0..25): distance between actual bedtime anchor and target bedtime.
        val actualBed = toBedtimeCycleMinutes(sleepStartMs)
        val targetBed = targetBedtimeCycleMinutes(rules)
        val delta = actualBed - targetBed
        val absDelta = abs(delta)
        val consistencyPoints = when {
            absDelta <= 15 -> 25
            absDelta <= 45 -> (25 - ((absDelta - 15) * 0.25f)).roundToInt()
            absDelta <= 120 -> (17 - ((absDelta - 45) * 0.16f)).roundToInt()
            else -> 4
        }.coerceIn(0, 25)

        val total = (durationPoints + efficiencyPoints + consistencyPoints).coerceIn(0, 100)
        val grade = when {
            total >= 90 -> "Optimal"
            total >= 78 -> "Restful"
            total >= 62 -> "Moderate"
            else -> "Low"
        }

        return SleepScoreBreakdown(
            totalScore = total,
            durationScore = durationPoints,
            efficiencyScore = efficiencyPoints,
            consistencyScore = consistencyPoints,
            gradeLabel = grade,
            bedtimeDeltaMinutes = delta,
        )
    }

    /**
     * Positive value means sleep debt (hours/minutes owed below goal).
     * Negative value means sleep surplus (slept above goal).
     */
    fun computeWeeklyDebtMinutes(
        sessions: List<SleepSessionWithInterruptions>,
        goalMinutes: Int,
    ): Int {
        val recent = sessions.take(7)
        if (recent.isEmpty()) return 0
        return recent.sumOf { goalMinutes - it.session.netSleepMinutes }
    }

    /**
     * Counts consecutive recent nights (starting from the latest) where bedtime stayed within
     * ±[toleranceMinutes] of the user's target bedtime.
     */
    fun computeConsistencyStreak(
        sessions: List<SleepSessionWithInterruptions>,
        rules: SleepRules,
        toleranceMinutes: Int = 45,
    ): Int {
        val target = targetBedtimeCycleMinutes(rules)
        var streak = 0
        for (item in sessions.sortedByDescending { it.session.sleepStartMs }) {
            val actual = toBedtimeCycleMinutes(item.session.sleepStartMs)
            if (abs(actual - target) <= toleranceMinutes) {
                streak++
            } else {
                break
            }
        }
        return streak
    }

    fun computeWeeklyComparison(sessions: List<SleepSessionWithInterruptions>): WeeklyComparison {
        val sorted = sessions.sortedByDescending { it.session.wakeTimeMs }
        val thisWeek = sorted.take(7)
        val prevWeek = sorted.drop(7).take(7)
        val thisAvg = if (thisWeek.isEmpty()) 0 else thisWeek.map { it.session.netSleepMinutes }.average().roundToInt()
        val prevAvg = if (prevWeek.isEmpty()) 0 else prevWeek.map { it.session.netSleepMinutes }.average().roundToInt()
        val delta = if (thisWeek.isNotEmpty() && prevWeek.isNotEmpty()) thisAvg - prevAvg else 0
        return WeeklyComparison(
            thisWeekAverageMinutes = thisAvg,
            previousWeekAverageMinutes = prevAvg,
            deltaMinutes = delta,
            thisWeekCount = thisWeek.size,
            previousWeekCount = prevWeek.size,
        )
    }

    fun buildRegularitySeries(
        sessions: List<SleepSessionWithInterruptions>,
        goalMinutes: Int,
        limit: Int = 10,
    ): List<RegularityBarItem> {
        return sessions
            .sortedByDescending { it.session.wakeTimeMs }
            .take(limit)
            .reversed()
            .map { item ->
                val startCycle = toBedtimeCycleMinutes(item.session.sleepStartMs)
                var endCycle = toBedtimeCycleMinutes(item.session.wakeTimeMs)
                if (endCycle <= startCycle) endCycle += 24 * 60
                val startFrac = ((startCycle - WINDOW_START_MINUTE_OF_DAY) / WINDOW_SPAN).coerceIn(0f, 1f)
                val endFrac = ((endCycle - WINDOW_START_MINUTE_OF_DAY) / WINDOW_SPAN).coerceIn(startFrac + 0.04f, 1f)
                RegularityBarItem(
                    sessionId = item.session.id,
                    dateLabel = TimeFormatters.formatDate(item.session.wakeTimeMs),
                    dayShort = TimeFormatters.formatDayShort(item.session.wakeTimeMs),
                    startFraction = startFrac,
                    endFraction = endFrac,
                    sleepStartMs = item.session.sleepStartMs,
                    wakeTimeMs = item.session.wakeTimeMs,
                    netSleepMinutes = item.session.netSleepMinutes,
                    meetsGoal = item.session.netSleepMinutes >= goalMinutes,
                )
            }
    }

    fun buildMonthlyHeatmap(
        sessions: List<SleepSessionWithInterruptions>,
        goalMinutes: Int,
        nowMs: Long = System.currentTimeMillis(),
    ): List<CalendarDayCell> {
        val sessionByDayKey = mutableMapOf<String, SleepSessionWithInterruptions>()
        for (item in sessions.sortedByDescending { it.session.netSleepMinutes }) {
            val key = dayKey(item.session.wakeTimeMs)
            sessionByDayKey.putIfAbsent(key, item)
        }

        val todayCal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val currentMonth = todayCal.get(Calendar.MONTH)
        val todayKey = dayKey(nowMs)

        // Start from the Sunday 4 weeks ago (total 35 days = 5 clean rows of 7)
        val startCal = (todayCal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            val offsetToSunday = get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
            add(Calendar.DAY_OF_YEAR, -offsetToSunday)
        }

        val cells = mutableListOf<CalendarDayCell>()
        val goal = goalMinutes.coerceAtLeast(240).toFloat()
        for (i in 0 until 42) {
            val cellMs = startCal.timeInMillis
            val key = dayKey(cellMs)
            val session = sessionByDayKey[key]
            cells.add(
                CalendarDayCell(
                    epochDayKey = key,
                    dayNumber = startCal.get(Calendar.DAY_OF_MONTH),
                    isCurrentMonth = startCal.get(Calendar.MONTH) == currentMonth,
                    isToday = key == todayKey,
                    sessionId = session?.session?.id,
                    netSleepMinutes = session?.session?.netSleepMinutes ?: 0,
                    sleepScore = session?.session?.sleepScore,
                    goalRatio = if (session != null) (session.session.netSleepMinutes / goal).coerceIn(0f, 1.4f) else 0f,
                ),
            )
            startCal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cells
    }

    fun dayKey(epochMs: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
        return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.MONTH) + 1}-${cal.get(Calendar.DAY_OF_MONTH)}"
    }

    fun formatSignedMinutes(minutes: Int): String {
        if (minutes == 0) return "On target"
        val sign = if (minutes > 0) "+" else "−"
        return "$sign${TimeFormatters.formatDuration(abs(minutes))}"
    }
}
