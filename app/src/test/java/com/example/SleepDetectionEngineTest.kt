package com.example

import com.example.domain.LiveSleepSnapshot
import com.example.domain.SleepDetectionEngine
import com.example.domain.SleepEvent
import com.example.domain.SleepEventType
import com.example.domain.SleepRules
import com.example.domain.SleepTrackingState
import com.example.domain.WakeSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class SleepDetectionEngineTest {

    private fun epochAt(dayOffset: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance().apply {
            set(2027, Calendar.JANUARY, 1, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, dayOffset)
        }.timeInMillis
    }

    @Test
    fun `30 minute check confirms sleep retroactively from 10 pm last usage`() {
        val rules = SleepRules(onsetCheckDelayMinutes = 30, maxBriefInterruptionMinutes = 5)
        val tenPm = epochAt(0, 22, 0)
        val tenTwentyNine = epochAt(0, 22, 29)
        val tenThirty = epochAt(0, 22, 30)

        val (pending, completed) = SleepDetectionEngine.reduceLiveEvent(
            LiveSleepSnapshot(),
            SleepEvent(tenPm, SleepEventType.SCREEN_OFF),
            rules,
        )
        assertNull(completed)
        assertEquals(SleepTrackingState.PENDING_ONSET, pending.state)
        assertEquals(tenPm, pending.pendingLastUsageMs)

        // At 10:29 PM, still verifying — not confirmed yet
        val tooEarly = SleepDetectionEngine.evaluatePendingCheck(pending, tenTwentyNine, rules)
        assertEquals(SleepTrackingState.PENDING_ONSET, tooEarly.state)
        assertNull(tooEarly.confirmedSleepStartMs)

        // At 10:30 PM, sleep confirmed AND anchored back to 10:00 PM
        val confirmed = SleepDetectionEngine.evaluatePendingCheck(pending, tenThirty, rules)
        assertEquals(SleepTrackingState.SLEEPING, confirmed.state)
        assertEquals(tenPm, confirmed.confirmedSleepStartMs)
    }

    @Test
    fun `phone usage before 30 minutes resets the onset check window`() {
        val rules = SleepRules(onsetCheckDelayMinutes = 30)
        val tenPm = epochAt(0, 22, 0)
        val tenEighteen = epochAt(0, 22, 18)

        val (pending, _) = SleepDetectionEngine.reduceLiveEvent(
            LiveSleepSnapshot(),
            SleepEvent(tenPm, SleepEventType.SCREEN_OFF),
            rules,
        )
        val (reset, _) = SleepDetectionEngine.reduceLiveEvent(
            pending,
            SleepEvent(tenEighteen, SleepEventType.SCREEN_OFF),
            rules,
        )
        assertEquals(SleepTrackingState.PENDING_ONSET, reset.state)
        assertEquals(tenEighteen, reset.pendingLastUsageMs)
    }

    @Test
    fun `two minute call during sleep is ignored as wake time and alarm closes session`() {
        val rules = SleepRules(
            onsetCheckDelayMinutes = 30,
            maxBriefInterruptionMinutes = 5,
            deductBriefInterruptions = false,
        )
        val tenPm = epochAt(0, 22, 0)
        val twoAm = epochAt(1, 2, 0)
        val twoOhTwoAm = epochAt(1, 2, 2)
        val sixThirtyAm = epochAt(1, 6, 30)

        val events = listOf(
            SleepEvent(tenPm, SleepEventType.SCREEN_OFF),
            SleepEvent(twoAm, SleepEventType.CALL_STARTED, "Incoming call"),
            SleepEvent(twoOhTwoAm, SleepEventType.CALL_ENDED, "Incoming call"),
            SleepEvent(sixThirtyAm, SleepEventType.ALARM_DISMISSED, "Morning alarm"),
        )

        val result = SleepDetectionEngine.analyzeTimeline(events, rules, sixThirtyAm)
        assertNotNull(result)
        result!!
        assertEquals(tenPm, result.sleepStartMs)
        assertEquals(sixThirtyAm, result.wakeTimeMs)
        assertEquals(WakeSource.ALARM_DISMISSAL, result.wakeSource)
        assertEquals(510, result.totalSpanMinutes) // 8h 30m
        assertEquals(510, result.netSleepMinutes)
        assertEquals(2, result.briefInterruptionMinutes)
        assertEquals(1, result.interruptions.size)
        assertTrue(result.interruptions.first().isBrief)
    }

    @Test
    fun `extended call exceeding brief limit ends sleep session at call start`() {
        val rules = SleepRules(onsetCheckDelayMinutes = 30, maxBriefInterruptionMinutes = 5)
        val tenPm = epochAt(0, 22, 0)
        val twoAm = epochAt(1, 2, 0)
        val twoTwelveAm = epochAt(1, 2, 12)
        val sixThirtyAm = epochAt(1, 6, 30)

        val events = listOf(
            SleepEvent(tenPm, SleepEventType.SCREEN_OFF),
            SleepEvent(twoAm, SleepEventType.CALL_STARTED),
            SleepEvent(twoTwelveAm, SleepEventType.CALL_ENDED),
            SleepEvent(sixThirtyAm, SleepEventType.ALARM_DISMISSED),
        )

        val result = SleepDetectionEngine.analyzeTimeline(events, rules, sixThirtyAm)
        assertNotNull(result)
        result!!
        assertEquals(tenPm, result.sleepStartMs)
        assertEquals(twoAm, result.wakeTimeMs)
        assertEquals(WakeSource.SUSTAINED_USAGE, result.wakeSource)
        assertEquals(240, result.totalSpanMinutes)
    }
}
