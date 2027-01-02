package com.example.data

import com.example.domain.AnalyzedSleepResult
import com.example.domain.BackupSessionBundle
import com.example.domain.ChecklistItem
import com.example.domain.HabitTag
import com.example.domain.LiveSleepSnapshot
import com.example.domain.SleepAnalyticsEngine
import com.example.domain.SleepMood
import com.example.domain.SleepRules
import kotlinx.coroutines.flow.Flow

class SleepRepository(
    private val dao: SleepDao,
    private val preferencesStore: SleepPreferencesStore,
) {
    val sessionsFlow: Flow<List<SleepSessionWithInterruptions>> = dao.observeAllSessions()
    val rulesFlow: Flow<SleepRules> = preferencesStore.rulesFlow
    val liveSnapshotFlow: Flow<LiveSleepSnapshot> = preferencesStore.liveSnapshotFlow
    val checklistFlow: Flow<List<ChecklistItem>> = preferencesStore.checklistFlow

    suspend fun getRules(): SleepRules = preferencesStore.getRules()
    suspend fun getLiveSnapshot(): LiveSleepSnapshot = preferencesStore.getLiveSnapshot()

    suspend fun updateRules(transform: (SleepRules) -> SleepRules) {
        preferencesStore.updateRules(transform)
    }

    suspend fun saveLiveSnapshot(snapshot: LiveSleepSnapshot) {
        preferencesStore.saveLiveSnapshot(snapshot)
    }

    suspend fun toggleChecklistItem(itemId: String) {
        preferencesStore.toggleChecklistItem(itemId)
    }

    suspend fun saveAnalyzedSession(result: AnalyzedSleepResult, deduplicateWindowMs: Long = 30 * 60_000L): Long {
        val rules = getRules()
        val score = SleepAnalyticsEngine.computeScore(
            sleepStartMs = result.sleepStartMs,
            netSleepMinutes = result.netSleepMinutes,
            efficiencyPercent = result.efficiencyPercent,
            rules = rules,
        ).totalScore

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
            sleepScore = score,
            moodRating = existing?.moodRating,
            tagsCsv = existing?.tagsCsv.orEmpty(),
            noteText = existing?.noteText.orEmpty(),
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

    suspend fun updateSessionReflection(
        sessionId: Long,
        mood: SleepMood?,
        tags: Set<HabitTag>,
        noteText: String,
    ) {
        dao.updateSessionReflection(
            id = sessionId,
            moodRating = mood?.name,
            tagsCsv = tags.joinToString(",") { it.id },
            noteText = noteText.trim(),
        )
    }

    suspend fun importBackupBundles(bundles: List<BackupSessionBundle>): Int {
        var imported = 0
        for (bundle in bundles) {
            val existing = dao.findSessionNearStart(
                minMs = bundle.session.sleepStartMs - 10 * 60_000L,
                maxMs = bundle.session.sleepStartMs + 10 * 60_000L,
            )
            if (existing == null) {
                dao.insertSessionWithInterruptions(bundle.session.copy(id = 0), bundle.interruptions)
                imported++
            }
        }
        return imported
    }

    suspend fun deleteSession(id: Long) {
        dao.deleteSessionById(id)
    }

    suspend fun deleteSimulatedSessions() {
        dao.deleteSimulatedSessions()
    }
}
