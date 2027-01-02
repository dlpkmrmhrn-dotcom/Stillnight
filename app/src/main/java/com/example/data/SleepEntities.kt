package com.example.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.domain.HabitTag
import com.example.domain.InterruptionRecord
import com.example.domain.InterruptionType
import com.example.domain.SleepMood
import com.example.domain.SleepSource
import com.example.domain.WakeSource

@Entity(tableName = "sleep_sessions")
data class SleepSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sleepStartMs: Long,
    val wakeTimeMs: Long,
    val onsetConfirmedAtMs: Long,
    val totalSpanMinutes: Int,
    val netSleepMinutes: Int,
    val briefInterruptionMinutes: Int,
    val efficiencyPercent: Int,
    val wakeSource: String,
    val sleepSource: String,
    val explanation: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val sleepScore: Int? = null,
    val moodRating: String? = null,
    val tagsCsv: String = "",
    val noteText: String = "",
)

@Entity(
    tableName = "sleep_interruptions",
    foreignKeys = [
        ForeignKey(
            entity = SleepSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId")],
)
data class InterruptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val startMs: Long,
    val endMs: Long,
    val type: String,
    val isBrief: Boolean,
    val label: String,
)

data class SleepSessionWithInterruptions(
    @Embedded val session: SleepSessionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "sessionId",
    )
    val interruptions: List<InterruptionEntity>,
) {
    val wakeSourceEnum: WakeSource
        get() = runCatching { WakeSource.valueOf(session.wakeSource) }.getOrDefault(WakeSource.SUSTAINED_USAGE)

    val sleepSourceEnum: SleepSource
        get() = runCatching { SleepSource.valueOf(session.sleepSource) }.getOrDefault(SleepSource.AUTO_USAGE_STATS)

    val moodEnum: SleepMood?
        get() = session.moodRating?.let { runCatching { SleepMood.valueOf(it) }.getOrNull() }

    val habitTags: List<HabitTag>
        get() = session.tagsCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { id -> HabitTag.entries.firstOrNull { it.id == id } }

    fun toInterruptionRecords(): List<InterruptionRecord> =
        interruptions.sortedBy { it.startMs }.map {
            InterruptionRecord(
                startMs = it.startMs,
                endMs = it.endMs,
                type = runCatching { InterruptionType.valueOf(it.type) }.getOrDefault(InterruptionType.OTHER),
                isBrief = it.isBrief,
                label = it.label,
            )
        }
}
