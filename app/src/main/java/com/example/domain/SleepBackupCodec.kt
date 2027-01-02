package com.example.domain

import com.example.data.InterruptionEntity
import com.example.data.SleepSessionEntity
import com.example.data.SleepSessionWithInterruptions
import org.json.JSONArray
import org.json.JSONObject

data class BackupSessionBundle(
    val session: SleepSessionEntity,
    val interruptions: List<InterruptionEntity>,
)

/**
 * Versioned JSON & CSV codec for zero-permission local backups via Storage Access Framework.
 */
object SleepBackupCodec {

    private const val BACKUP_VERSION = 2

    fun exportJson(sessions: List<SleepSessionWithInterruptions>): String {
        val root = JSONObject().apply {
            put("app", "Stillnight")
            put("version", BACKUP_VERSION)
            put("exportedAtMs", System.currentTimeMillis())
        }
        val array = JSONArray()
        for (item in sessions) {
            val s = item.session
            val obj = JSONObject().apply {
                put("sleepStartMs", s.sleepStartMs)
                put("wakeTimeMs", s.wakeTimeMs)
                put("onsetConfirmedAtMs", s.onsetConfirmedAtMs)
                put("totalSpanMinutes", s.totalSpanMinutes)
                put("netSleepMinutes", s.netSleepMinutes)
                put("briefInterruptionMinutes", s.briefInterruptionMinutes)
                put("efficiencyPercent", s.efficiencyPercent)
                put("wakeSource", s.wakeSource)
                put("sleepSource", s.sleepSource)
                put("explanation", s.explanation)
                put("createdAtMs", s.createdAtMs)
                if (s.sleepScore != null) put("sleepScore", s.sleepScore)
                if (s.moodRating != null) put("moodRating", s.moodRating)
                put("tagsCsv", s.tagsCsv)
                put("noteText", s.noteText)
            }
            val interArray = JSONArray()
            for (inter in item.interruptions) {
                interArray.put(
                    JSONObject().apply {
                        put("startMs", inter.startMs)
                        put("endMs", inter.endMs)
                        put("type", inter.type)
                        put("isBrief", inter.isBrief)
                        put("label", inter.label)
                    },
                )
            }
            obj.put("interruptions", interArray)
            array.put(obj)
        }
        root.put("sessions", array)
        return root.toString(2)
    }

    fun importJson(raw: String): Result<List<BackupSessionBundle>> = runCatching {
        val root = JSONObject(raw)
        val array = root.getJSONArray("sessions")
        buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val sleepStartMs = obj.getLong("sleepStartMs")
                val wakeTimeMs = obj.getLong("wakeTimeMs")
                val session = SleepSessionEntity(
                    id = 0,
                    sleepStartMs = sleepStartMs,
                    wakeTimeMs = wakeTimeMs,
                    onsetConfirmedAtMs = obj.optLong("onsetConfirmedAtMs", sleepStartMs),
                    totalSpanMinutes = obj.getInt("totalSpanMinutes"),
                    netSleepMinutes = obj.getInt("netSleepMinutes"),
                    briefInterruptionMinutes = obj.optInt("briefInterruptionMinutes", 0),
                    efficiencyPercent = obj.optInt("efficiencyPercent", 100),
                    wakeSource = obj.optString("wakeSource", WakeSource.MANUAL_STOP.name),
                    sleepSource = obj.optString("sleepSource", SleepSource.MANUAL.name),
                    explanation = obj.optString("explanation", ""),
                    createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis()),
                    sleepScore = if (obj.has("sleepScore") && !obj.isNull("sleepScore")) obj.getInt("sleepScore") else null,
                    moodRating = if (obj.has("moodRating") && !obj.isNull("moodRating")) obj.getString("moodRating") else null,
                    tagsCsv = obj.optString("tagsCsv", ""),
                    noteText = obj.optString("noteText", ""),
                )
                val interArray = obj.optJSONArray("interruptions") ?: JSONArray()
                val interruptions = buildList {
                    for (j in 0 until interArray.length()) {
                        val io = interArray.getJSONObject(j)
                        add(
                            InterruptionEntity(
                                sessionId = 0,
                                startMs = io.getLong("startMs"),
                                endMs = io.getLong("endMs"),
                                type = io.optString("type", InterruptionType.OTHER.name),
                                isBrief = io.optBoolean("isBrief", true),
                                label = io.optString("label", ""),
                            ),
                        )
                    }
                }
                add(BackupSessionBundle(session, interruptions))
            }
        }
    }

    fun exportCsv(sessions: List<SleepSessionWithInterruptions>): String {
        val sb = StringBuilder()
        sb.appendLine("Date,Bedtime,WakeTime,NetSleepMinutes,TotalSpanMinutes,BriefInterruptionsMin,EfficiencyPercent,SleepScore,Mood,Tags,WakeSource,SleepSource,Note")
        for (item in sessions.sortedByDescending { it.session.wakeTimeMs }) {
            val s = item.session
            sb.append(csvCell(TimeFormatters.formatDate(s.wakeTimeMs))).append(',')
            sb.append(csvCell(TimeFormatters.formatTime(s.sleepStartMs))).append(',')
            sb.append(csvCell(TimeFormatters.formatTime(s.wakeTimeMs))).append(',')
            sb.append(s.netSleepMinutes).append(',')
            sb.append(s.totalSpanMinutes).append(',')
            sb.append(s.briefInterruptionMinutes).append(',')
            sb.append(s.efficiencyPercent).append(',')
            sb.append(s.sleepScore ?: "").append(',')
            sb.append(csvCell(s.moodRating.orEmpty())).append(',')
            sb.append(csvCell(s.tagsCsv)).append(',')
            sb.append(csvCell(s.wakeSource)).append(',')
            sb.append(csvCell(s.sleepSource)).append(',')
            sb.append(csvCell(s.noteText))
            sb.appendLine()
        }
        return sb.toString()
    }

    private fun csvCell(value: String): String {
        val escaped = value.replace("\"", "\"\"").replace("\n", " ")
        return "\"$escaped\""
    }
}
