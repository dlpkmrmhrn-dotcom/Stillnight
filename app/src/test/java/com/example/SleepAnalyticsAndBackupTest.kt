package com.example

import com.example.data.InterruptionEntity
import com.example.data.SleepSessionEntity
import com.example.data.SleepSessionWithInterruptions
import com.example.domain.SleepAnalyticsEngine
import com.example.domain.SleepBackupCodec
import com.example.domain.SleepRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SleepAnalyticsAndBackupTest {

    private fun epochAt(dayOffset: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            set(2027, Calendar.JANUARY, 10, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, dayOffset)
        }.timeInMillis

    private fun fakeSession(
        id: Long,
        dayOffset: Int,
        bedHour: Int,
        bedMin: Int,
        wakeHour: Int,
        wakeMin: Int,
        netMin: Int,
        efficiency: Int = 98,
    ): SleepSessionWithInterruptions {
        val start = epochAt(dayOffset, bedHour, bedMin)
        val end = epochAt(dayOffset + if (wakeHour < bedHour) 1 else 0, wakeHour, wakeMin)
        return SleepSessionWithInterruptions(
            session = SleepSessionEntity(
                id = id,
                sleepStartMs = start,
                wakeTimeMs = end,
                onsetConfirmedAtMs = start + 30 * 60_000L,
                totalSpanMinutes = netMin,
                netSleepMinutes = netMin,
                briefInterruptionMinutes = 2,
                efficiencyPercent = efficiency,
                wakeSource = "ALARM_DISMISSAL",
                sleepSource = "AUTO_USAGE_STATS",
                explanation = "Test session",
                sleepScore = 92,
                moodRating = "GOOD",
                tagsCsv = "reading,cool_room",
                noteText = "Slept soundly",
            ),
            interruptions = listOf(
                InterruptionEntity(
                    id = 1,
                    sessionId = id,
                    startMs = epochAt(dayOffset + 1, 2, 0),
                    endMs = epochAt(dayOffset + 1, 2, 2),
                    type = "PHONE_CALL",
                    isBrief = true,
                    label = "Brief call",
                ),
            ),
        )
    }

    @Test
    fun `optimal night scores high across duration efficiency and consistency`() {
        val rules = SleepRules(sleepGoalMinutes = 480, targetBedtimeHour = 22, targetBedtimeMinute = 30)
        val score = SleepAnalyticsEngine.computeScore(
            sleepStartMs = epochAt(0, 22, 25),
            netSleepMinutes = 485,
            efficiencyPercent = 99,
            rules = rules,
        )
        assertTrue("Expected score >= 95 but got ${score.totalScore}", score.totalScore >= 95)
        assertEquals("Optimal", score.gradeLabel)
    }

    @Test
    fun `sleep debt accumulates deficit across trailing seven nights`() {
        val s1 = fakeSession(1, 0, 22, 30, 6, 0, netMin = 450) // -30m
        val s2 = fakeSession(2, -1, 22, 30, 6, 0, netMin = 420) // -60m
        val debt = SleepAnalyticsEngine.computeWeeklyDebtMinutes(listOf(s1, s2), goalMinutes = 480)
        assertEquals(90, debt)
    }

    @Test
    fun `consistency streak counts consecutive nights within 45 min of target`() {
        val rules = SleepRules(targetBedtimeHour = 22, targetBedtimeMinute = 30)
        val sessions = listOf(
            fakeSession(1, 0, 22, 45, 6, 45, netMin = 480),   // +15m -> ok
            fakeSession(2, -1, 22, 0, 6, 0, netMin = 480),    // -30m -> ok
            fakeSession(3, -2, 0, 30, 8, 0, netMin = 450),    // +120m -> breaks streak
        )
        assertEquals(2, SleepAnalyticsEngine.computeConsistencyStreak(sessions, rules))
    }

    @Test
    fun `regularity series normalizes overnight window cleanly`() {
        val s1 = fakeSession(1, 0, 22, 0, 6, 30, netMin = 510)
        val series = SleepAnalyticsEngine.buildRegularitySeries(listOf(s1), goalMinutes = 480)
        assertEquals(1, series.size)
        assertTrue(series.first().startFraction in 0.1f..0.2f)
        assertTrue(series.first().endFraction in 0.65f..0.75f)
    }

    @Test
    fun `json and csv backup round trip preserves sessions interruptions and reflections`() {
        val session = fakeSession(1, 0, 22, 0, 6, 30, netMin = 510)
        val json = SleepBackupCodec.exportJson(listOf(session))
        val parsed = SleepBackupCodec.importJson(json)
        assertTrue(parsed.isSuccess)
        val bundles = parsed.getOrThrow()
        assertEquals(1, bundles.size)
        assertEquals(510, bundles.first().session.netSleepMinutes)
        assertEquals("GOOD", bundles.first().session.moodRating)
        assertEquals("reading,cool_room", bundles.first().session.tagsCsv)
        assertEquals(1, bundles.first().interruptions.size)

        val csv = SleepBackupCodec.exportCsv(listOf(session))
        assertTrue(csv.contains("NetSleepMinutes"))
        assertTrue(csv.contains("510"))
    }
}
