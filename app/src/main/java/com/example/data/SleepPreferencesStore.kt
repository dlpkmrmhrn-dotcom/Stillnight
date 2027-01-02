package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.ChecklistItem
import com.example.domain.InterruptionRecord
import com.example.domain.InterruptionType
import com.example.domain.LiveSleepSnapshot
import com.example.domain.SleepAnalyticsEngine
import com.example.domain.SleepRules
import com.example.domain.SleepTrackingState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.stillnightDataStore: DataStore<Preferences> by preferencesDataStore(name = "stillnight_prefs")

class SleepPreferencesStore(private val context: Context) {

    private object Keys {
        val ONSET_DELAY_MIN = intPreferencesKey("onset_delay_min")
        val MAX_BRIEF_MIN = intPreferencesKey("max_brief_min")
        val SLEEP_GOAL_MIN = intPreferencesKey("sleep_goal_min")
        val BEDTIME_START_HOUR = intPreferencesKey("bedtime_start_hour")
        val BEDTIME_END_HOUR = intPreferencesKey("bedtime_end_hour")
        val ALARM_HOUR = intPreferencesKey("alarm_hour")
        val ALARM_MINUTE = intPreferencesKey("alarm_minute")
        val ALARM_ENABLED = booleanPreferencesKey("alarm_enabled")
        val ALARM_VIBRATE = booleanPreferencesKey("alarm_vibrate")
        val DEDUCT_BRIEF = booleanPreferencesKey("deduct_brief")
        val AUTO_DETECT = booleanPreferencesKey("auto_detect")
        val CALL_FILTERING = booleanPreferencesKey("call_filtering")
        val SNOOZE_MIN = intPreferencesKey("snooze_min")

        // v2 settings
        val OLED_BEDSIDE_MODE = booleanPreferencesKey("oled_bedside_mode")
        val TARGET_BEDTIME_HOUR = intPreferencesKey("target_bedtime_hour")
        val TARGET_BEDTIME_MINUTE = intPreferencesKey("target_bedtime_minute")
        val WIND_DOWN_ENABLED = booleanPreferencesKey("wind_down_enabled")
        val WIND_DOWN_MIN_BEFORE = intPreferencesKey("wind_down_min_before")
        val ALARM_FADE_IN_SEC = intPreferencesKey("alarm_fade_in_sec")
        val LAST_BACKUP_MS = longPreferencesKey("last_backup_ms")

        // Daily wind-down checklist
        val CHECKLIST_DAY_KEY = stringPreferencesKey("checklist_day_key")
        val CHECKLIST_DONE_IDS = stringPreferencesKey("checklist_done_ids")

        // Persisted live state machine snapshot
        val LIVE_STATE = stringPreferencesKey("live_state")
        val PENDING_LAST_USAGE_MS = longPreferencesKey("pending_last_usage_ms")
        val PENDING_CHECK_DUE_MS = longPreferencesKey("pending_check_due_ms")
        val CONFIRMED_SLEEP_START_MS = longPreferencesKey("confirmed_sleep_start_ms")
        val ACTIVE_INTER_START_MS = longPreferencesKey("active_inter_start_ms")
        val ACTIVE_INTER_TYPE = stringPreferencesKey("active_inter_type")
        val ACTIVE_CALL = booleanPreferencesKey("active_call")
        val INTERRUPTIONS_JSON = stringPreferencesKey("interruptions_json")
        val LAST_EVENT_MS = longPreferencesKey("last_event_ms")
        val LAST_EVENT_SUMMARY = stringPreferencesKey("last_event_summary")
    }

    private val defaultChecklist = listOf(
        "dim_lights" to "Dim lights & screen",
        "no_caffeine" to "Avoid late caffeine",
        "alarm_ready" to "Check morning alarm",
        "dnd_on" to "Silence distractions",
    )

    val rulesFlow: Flow<SleepRules> = context.stillnightDataStore.data.map { prefs ->
        readRules(prefs)
    }

    val checklistFlow: Flow<List<ChecklistItem>> = context.stillnightDataStore.data.map { prefs ->
        val todayKey = SleepAnalyticsEngine.dayKey(System.currentTimeMillis())
        val savedDay = prefs[Keys.CHECKLIST_DAY_KEY]
        val completedIds = if (savedDay == todayKey) {
            prefs[Keys.CHECKLIST_DONE_IDS].orEmpty().split(",").filter { it.isNotBlank() }.toSet()
        } else {
            emptySet()
        }
        defaultChecklist.map { (id, label) ->
            ChecklistItem(id = id, label = label, completed = completedIds.contains(id))
        }
    }

    val liveSnapshotFlow: Flow<LiveSleepSnapshot> = context.stillnightDataStore.data.map { prefs ->
        val stateName = prefs[Keys.LIVE_STATE]
        val state = stateName?.let {
            runCatching { SleepTrackingState.valueOf(it) }.getOrDefault(SleepTrackingState.AWAKE)
        } ?: SleepTrackingState.AWAKE

        val interType = prefs[Keys.ACTIVE_INTER_TYPE]?.let {
            runCatching { InterruptionType.valueOf(it) }.getOrNull()
        }

        LiveSleepSnapshot(
            state = state,
            pendingLastUsageMs = prefs[Keys.PENDING_LAST_USAGE_MS],
            pendingCheckDueMs = prefs[Keys.PENDING_CHECK_DUE_MS],
            confirmedSleepStartMs = prefs[Keys.CONFIRMED_SLEEP_START_MS],
            activeInterruptionStartMs = prefs[Keys.ACTIVE_INTER_START_MS],
            activeInterruptionType = interType,
            interruptions = decodeInterruptions(prefs[Keys.INTERRUPTIONS_JSON]),
            activeCallInProgress = prefs[Keys.ACTIVE_CALL] ?: false,
            lastDetectedEventMs = prefs[Keys.LAST_EVENT_MS],
            lastEventSummary = prefs[Keys.LAST_EVENT_SUMMARY] ?: "Waiting for bedtime inactivity",
        )
    }

    suspend fun getRules(): SleepRules = rulesFlow.first()

    suspend fun getLiveSnapshot(): LiveSleepSnapshot = liveSnapshotFlow.first()

    suspend fun toggleChecklistItem(itemId: String) {
        val todayKey = SleepAnalyticsEngine.dayKey(System.currentTimeMillis())
        context.stillnightDataStore.edit { prefs ->
            val savedDay = prefs[Keys.CHECKLIST_DAY_KEY]
            val current = if (savedDay == todayKey) {
                prefs[Keys.CHECKLIST_DONE_IDS].orEmpty().split(",").filter { it.isNotBlank() }.toMutableSet()
            } else {
                mutableSetOf()
            }
            if (!current.add(itemId)) {
                current.remove(itemId)
            }
            prefs[Keys.CHECKLIST_DAY_KEY] = todayKey
            prefs[Keys.CHECKLIST_DONE_IDS] = current.joinToString(",")
        }
    }

    suspend fun updateRules(transform: (SleepRules) -> SleepRules) {
        context.stillnightDataStore.edit { prefs ->
            val next = transform(readRules(prefs))
            prefs[Keys.ONSET_DELAY_MIN] = next.onsetCheckDelayMinutes.coerceIn(10, 90)
            prefs[Keys.MAX_BRIEF_MIN] = next.maxBriefInterruptionMinutes.coerceIn(1, 20)
            prefs[Keys.SLEEP_GOAL_MIN] = next.sleepGoalMinutes.coerceIn(240, 660)
            prefs[Keys.BEDTIME_START_HOUR] = next.bedtimeWindowStartHour.coerceIn(0, 23)
            prefs[Keys.BEDTIME_END_HOUR] = next.bedtimeWindowEndHour.coerceIn(0, 23)
            prefs[Keys.ALARM_HOUR] = next.alarmHour.coerceIn(0, 23)
            prefs[Keys.ALARM_MINUTE] = next.alarmMinute.coerceIn(0, 59)
            prefs[Keys.ALARM_ENABLED] = next.alarmEnabled
            prefs[Keys.ALARM_VIBRATE] = next.alarmVibrate
            prefs[Keys.DEDUCT_BRIEF] = next.deductBriefInterruptions
            prefs[Keys.AUTO_DETECT] = next.autoDetectEnabled
            prefs[Keys.CALL_FILTERING] = next.callFilteringEnabled
            prefs[Keys.SNOOZE_MIN] = next.snoozeMinutes.coerceIn(1, 20)
            prefs[Keys.OLED_BEDSIDE_MODE] = next.oledBedsideMode
            prefs[Keys.TARGET_BEDTIME_HOUR] = next.targetBedtimeHour.coerceIn(0, 23)
            prefs[Keys.TARGET_BEDTIME_MINUTE] = next.targetBedtimeMinute.coerceIn(0, 59)
            prefs[Keys.WIND_DOWN_ENABLED] = next.windDownEnabled
            prefs[Keys.WIND_DOWN_MIN_BEFORE] = next.windDownMinutesBefore.coerceIn(15, 120)
            prefs[Keys.ALARM_FADE_IN_SEC] = next.alarmFadeInSeconds.coerceIn(0, 120)
            if (next.lastBackupMs != null) {
                prefs[Keys.LAST_BACKUP_MS] = next.lastBackupMs
            } else {
                prefs.remove(Keys.LAST_BACKUP_MS)
            }
        }
    }

    private fun readRules(prefs: Preferences): SleepRules = SleepRules(
        onsetCheckDelayMinutes = prefs[Keys.ONSET_DELAY_MIN] ?: 30,
        maxBriefInterruptionMinutes = prefs[Keys.MAX_BRIEF_MIN] ?: 5,
        sleepGoalMinutes = prefs[Keys.SLEEP_GOAL_MIN] ?: 480,
        bedtimeWindowStartHour = prefs[Keys.BEDTIME_START_HOUR] ?: 21,
        bedtimeWindowEndHour = prefs[Keys.BEDTIME_END_HOUR] ?: 4,
        alarmHour = prefs[Keys.ALARM_HOUR] ?: 6,
        alarmMinute = prefs[Keys.ALARM_MINUTE] ?: 30,
        alarmEnabled = prefs[Keys.ALARM_ENABLED] ?: true,
        alarmVibrate = prefs[Keys.ALARM_VIBRATE] ?: true,
        deductBriefInterruptions = prefs[Keys.DEDUCT_BRIEF] ?: false,
        autoDetectEnabled = prefs[Keys.AUTO_DETECT] ?: true,
        callFilteringEnabled = prefs[Keys.CALL_FILTERING] ?: true,
        snoozeMinutes = prefs[Keys.SNOOZE_MIN] ?: 5,
        oledBedsideMode = prefs[Keys.OLED_BEDSIDE_MODE] ?: false,
        targetBedtimeHour = prefs[Keys.TARGET_BEDTIME_HOUR] ?: 22,
        targetBedtimeMinute = prefs[Keys.TARGET_BEDTIME_MINUTE] ?: 30,
        windDownEnabled = prefs[Keys.WIND_DOWN_ENABLED] ?: false,
        windDownMinutesBefore = prefs[Keys.WIND_DOWN_MIN_BEFORE] ?: 45,
        alarmFadeInSeconds = prefs[Keys.ALARM_FADE_IN_SEC] ?: 45,
        lastBackupMs = prefs[Keys.LAST_BACKUP_MS],
    )

    suspend fun saveLiveSnapshot(snapshot: LiveSleepSnapshot) {
        context.stillnightDataStore.edit { prefs ->
            prefs[Keys.LIVE_STATE] = snapshot.state.name
            if (snapshot.pendingLastUsageMs != null) {
                prefs[Keys.PENDING_LAST_USAGE_MS] = snapshot.pendingLastUsageMs
            } else {
                prefs.remove(Keys.PENDING_LAST_USAGE_MS)
            }
            if (snapshot.pendingCheckDueMs != null) {
                prefs[Keys.PENDING_CHECK_DUE_MS] = snapshot.pendingCheckDueMs
            } else {
                prefs.remove(Keys.PENDING_CHECK_DUE_MS)
            }
            if (snapshot.confirmedSleepStartMs != null) {
                prefs[Keys.CONFIRMED_SLEEP_START_MS] = snapshot.confirmedSleepStartMs
            } else {
                prefs.remove(Keys.CONFIRMED_SLEEP_START_MS)
            }
            if (snapshot.activeInterruptionStartMs != null) {
                prefs[Keys.ACTIVE_INTER_START_MS] = snapshot.activeInterruptionStartMs
            } else {
                prefs.remove(Keys.ACTIVE_INTER_START_MS)
            }
            if (snapshot.activeInterruptionType != null) {
                prefs[Keys.ACTIVE_INTER_TYPE] = snapshot.activeInterruptionType.name
            } else {
                prefs.remove(Keys.ACTIVE_INTER_TYPE)
            }
            prefs[Keys.ACTIVE_CALL] = snapshot.activeCallInProgress
            prefs[Keys.INTERRUPTIONS_JSON] = encodeInterruptions(snapshot.interruptions)
            if (snapshot.lastDetectedEventMs != null) {
                prefs[Keys.LAST_EVENT_MS] = snapshot.lastDetectedEventMs
            } else {
                prefs.remove(Keys.LAST_EVENT_MS)
            }
            prefs[Keys.LAST_EVENT_SUMMARY] = snapshot.lastEventSummary
        }
    }

    private fun encodeInterruptions(items: List<InterruptionRecord>): String {
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                JSONObject().apply {
                    put("startMs", item.startMs)
                    put("endMs", item.endMs)
                    put("type", item.type.name)
                    put("isBrief", item.isBrief)
                    put("label", item.label)
                },
            )
        }
        return arr.toString()
    }

    private fun decodeInterruptions(raw: String?): List<InterruptionRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        InterruptionRecord(
                            startMs = obj.getLong("startMs"),
                            endMs = obj.getLong("endMs"),
                            type = runCatching {
                                InterruptionType.valueOf(obj.getString("type"))
                            }.getOrDefault(InterruptionType.OTHER),
                            isBrief = obj.optBoolean("isBrief", true),
                            label = obj.optString("label", ""),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
