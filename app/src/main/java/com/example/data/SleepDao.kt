package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface SleepDao {

    @Transaction
    @Query("SELECT * FROM sleep_sessions ORDER BY sleepStartMs DESC")
    fun observeAllSessions(): Flow<List<SleepSessionWithInterruptions>>

    @Transaction
    @Query("SELECT * FROM sleep_sessions WHERE id = :id LIMIT 1")
    fun observeSessionById(id: Long): Flow<SleepSessionWithInterruptions?>

    @Query("SELECT * FROM sleep_sessions WHERE sleepStartMs BETWEEN :minMs AND :maxMs LIMIT 1")
    suspend fun findSessionNearStart(minMs: Long, maxMs: Long): SleepSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: SleepSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInterruptions(interruptions: List<InterruptionEntity>)

    @Transaction
    suspend fun insertSessionWithInterruptions(
        session: SleepSessionEntity,
        interruptions: List<InterruptionEntity>,
    ): Long {
        val sessionId = insertSession(session)
        if (interruptions.isNotEmpty()) {
            insertInterruptions(interruptions.map { it.copy(sessionId = sessionId) })
        }
        return sessionId
    }

    @Query(
        "UPDATE sleep_sessions SET moodRating = :moodRating, tagsCsv = :tagsCsv, noteText = :noteText WHERE id = :id",
    )
    suspend fun updateSessionReflection(
        id: Long,
        moodRating: String?,
        tagsCsv: String,
        noteText: String,
    )

    @Query("DELETE FROM sleep_sessions WHERE id = :id")
    suspend fun deleteSessionById(id: Long)

    @Query("DELETE FROM sleep_sessions WHERE sleepSource = 'NIGHT_SIMULATOR'")
    suspend fun deleteSimulatedSessions()
}
