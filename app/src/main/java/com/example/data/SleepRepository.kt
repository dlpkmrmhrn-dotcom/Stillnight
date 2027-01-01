package com.example.data

import com.example.domain.AnalyzedSleepResult
import com.example.domain.LiveSleepSnapshot
import com.example.domain.SleepRules
import kotlinx.coroutines.flow.Flow

class SleepRepository(
    private val dao: SleepDao,
    private val preferencesStore: SleepPreferencesStore,
) {
    val sessionsFlow: Flow<List<SleepSessionWithInterruptions>> = dao.observeAllSessions()
    val rulesFlow: Flow<SleepRules> = preferencesStore.rulesFlow
    val liveSnapshotFlow: Flow<LiveSleepSnapshot> = preferencesStore.liveSnapshotFlow

    suspend fun getRules(): SleepRules = preferencesStore.getRules()
    suspend fun getLiveSnapshot(): LiveSleepSnapshot = preferencesStore.getLiveSnapshot()

    suspend fun updateRules(transform: (SleepRules) -> SleepRules) {
        preferencesStore.updateRules(transform)
    }

    suspend fun saveLiveSnapshot(snapshot: LiveSleepSnapshot) {
        preferencesStore.saveLiveSnapshot(snapshot)
    }

    suspend fun saveAnalyzedSession(result: AnalyzedSleepResult, deduplicateWindowMs: Long = 30 * 60_000L): Long {
        val existing = dao.findSessionNearStart(
            minMs = result.sleepStartMs - deduplicateWindowMs,
            maxMs = result.sleepStartMs + deduplicateWindowMs,
        )
        val entity = SleepSessionEntity(
            id = existing?.id ?: 0,
            sleepStartMs = result.sleepStartMs,
            wakeTimeMs = result.wakeTimeMs,
            onsetConfirmedAtMs = result.onsetConfirmedAtMs,
            totalSpanMinutes = result.totalSpanMinutes,
            netSleepMinutes = result.netSleepMinutes,
            briefInterruptionMinutes = result.briefInterruptionMinutes,
            efficiencyPercent = result.efficiencyPercent,
            wakeSource = result.wakeSource.name,
            sleepSource = result.sleepSource.name,
            explanation = result.explanation,
        )
        val interruptions = result.interruptions.map {
            InterruptionEntity(
                sessionId = 0,
                startMs = it.startMs,
                endMs = it.endMs,
                type = it.type.name,
                isBrief = it.isBrief,
                label = it.label,
            )
        }
        return dao.insertSessionWithInterruptions(entity, interruptions)
    }

    suspend fun deleteSession(id: Long) {
        dao.deleteSessionById(id)
    }

    suspend fun deleteSimulatedSessions() {
        dao.deleteSimulatedSessions()
    }
}
