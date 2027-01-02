package com.example.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.StillnightApp
import com.example.alarm.AlarmRingingActivity
import com.example.alarm.WakeAlarmScheduler
import com.example.alarm.WindDownScheduler
import com.example.data.SleepSessionWithInterruptions
import com.example.domain.AnalyzedSleepResult
import com.example.domain.CalendarDayCell
import com.example.domain.ChecklistItem
import com.example.domain.HabitTag
import com.example.domain.LiveSleepSnapshot
import com.example.domain.RegularityBarItem
import com.example.domain.SleepAnalyticsEngine
import com.example.domain.SleepBackupCodec
import com.example.domain.SleepDetectionEngine
import com.example.domain.SleepEvent
import com.example.domain.SleepEventType
import com.example.domain.SleepMood
import com.example.domain.SleepRules
import com.example.domain.SleepScoreBreakdown
import com.example.domain.SleepSource
import com.example.domain.TimeFormatters
import com.example.domain.WeeklyComparison
import com.example.tracking.PermissionHelper
import com.example.tracking.PermissionStatus
import com.example.tracking.UsageStatsAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

data class SimulatorConfig(
    val lastUsageHour: Int = 22,
    val lastUsageMinute: Int = 0,
    val hasCall: Boolean = true,
    val callHour: Int = 2,
    val callMinute: Int = 0,
    val callDurationMinutes: Int = 2,
    val wakeAlarmHour: Int = 6,
    val wakeAlarmMinute: Int = 30,
)

enum class HistoryChartMode(val label: String) {
    OVERVIEW("Overview"),
    REGULARITY("Regularity"),
    CALENDAR("Calendar"),
}

data class SleepUiState(
    val rules: SleepRules = SleepRules(),
    val liveSnapshot: LiveSleepSnapshot = LiveSleepSnapshot(),
    val sessions: List<SleepSessionWithInterruptions> = emptyList(),
    val checklist: List<ChecklistItem> = emptyList(),
    val permissions: PermissionStatus = PermissionStatus(),
    val statusMessage: String? = null,
    val isScanning: Boolean = false,
    val simulatorConfig: SimulatorConfig = SimulatorConfig(),
    val simulatorResult: AnalyzedSleepResult? = null,
    val selectedSession: SleepSessionWithInterruptions? = null,
    val showSimulatorSheet: Boolean = false,
    val showTimePickerDialog: Boolean = false,
    val showBedtimePickerDialog: Boolean = false,
    val showScoreBreakdownSheet: Boolean = false,
    val showBedsideClock: Boolean = false,
    val historyChartMode: HistoryChartMode = HistoryChartMode.OVERVIEW,
) {
    val latestSession: SleepSessionWithInterruptions? get() = sessions.firstOrNull()

    val latestScoreBreakdown: SleepScoreBreakdown?
        get() = latestSession?.let {
            SleepAnalyticsEngine.computeScore(
                sleepStartMs = it.session.sleepStartMs,
                netSleepMinutes = it.session.netSleepMinutes,
                efficiencyPercent = it.session.efficiencyPercent,
                rules = rules,
            )
        }

    val averageSleepMinutes: Int
        get() {
            val recent = sessions.take(7)
            return if (recent.isEmpty()) 0 else recent.map { it.session.netSleepMinutes }.average().toInt()
        }

    val weeklyDebtMinutes: Int
        get() = SleepAnalyticsEngine.computeWeeklyDebtMinutes(sessions, rules.sleepGoalMinutes)

    val consistencyStreak: Int
        get() = SleepAnalyticsEngine.computeConsistencyStreak(sessions, rules)

    val weeklyComparison: WeeklyComparison
        get() = SleepAnalyticsEngine.computeWeeklyComparison(sessions)

    val regularitySeries: List<RegularityBarItem>
        get() = SleepAnalyticsEngine.buildRegularitySeries(sessions, rules.sleepGoalMinutes)

    val monthlyHeatmap: List<CalendarDayCell>
        get() = SleepAnalyticsEngine.buildMonthlyHeatmap(sessions, rules.sleepGoalMinutes)

    val hasSimulatedSessions: Boolean
        get() = sessions.any { it.sleepSourceEnum == SleepSource.NIGHT_SIMULATOR }
}

private data class LocalTransientState(
    val permissions: PermissionStatus = PermissionStatus(),
    val statusMessage: String? = null,
    val isScanning: Boolean = false,
    val simulatorConfig: SimulatorConfig = SimulatorConfig(),
    val simulatorResult: AnalyzedSleepResult? = null,
    val selectedSessionId: Long? = null,
    val showSimulatorSheet: Boolean = false,
    val showTimePickerDialog: Boolean = false,
    val showBedtimePickerDialog: Boolean = false,
    val showScoreBreakdownSheet: Boolean = false,
    val showBedsideClock: Boolean = false,
    val historyChartMode: HistoryChartMode = HistoryChartMode.OVERVIEW,
)

class SleepViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as StillnightApp
    private val repository = app.container.repository
    private val coordinator = app.container.coordinator

    private val localState = MutableStateFlow(
        LocalTransientState(permissions = PermissionHelper.checkAll(application)),
    )

    val uiState: StateFlow<SleepUiState> = combine(
        repository.rulesFlow,
        repository.liveSnapshotFlow,
        repository.sessionsFlow,
        repository.checklistFlow,
        localState,
    ) { rules, liveSnapshot, sessions, checklist, local ->
        val selected = local.selectedSessionId?.let { id -> sessions.firstOrNull { it.session.id == id } }
        SleepUiState(
            rules = rules,
            liveSnapshot = liveSnapshot,
            sessions = sessions,
            checklist = checklist,
            permissions = local.permissions,
            statusMessage = local.statusMessage,
            isScanning = local.isScanning,
            simulatorConfig = local.simulatorConfig,
            simulatorResult = local.simulatorResult,
            selectedSession = selected,
            showSimulatorSheet = local.showSimulatorSheet,
            showTimePickerDialog = local.showTimePickerDialog,
            showBedtimePickerDialog = local.showBedtimePickerDialog,
            showScoreBreakdownSheet = local.showScoreBreakdownSheet,
            showBedsideClock = local.showBedsideClock,
            historyChartMode = local.historyChartMode,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SleepUiState(permissions = PermissionHelper.checkAll(application)),
    )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            coordinator.runDelayedOnsetCheck(System.currentTimeMillis())
            val rules = repository.getRules()
            if (rules.alarmEnabled) {
                WakeAlarmScheduler.scheduleNextAlarm(app, rules.alarmHour, rules.alarmMinute)
            }
            if (rules.windDownEnabled) {
                WindDownScheduler.schedule(
                    app,
                    rules.targetBedtimeHour,
                    rules.targetBedtimeMinute,
                    rules.windDownMinutesBefore,
                )
            }
        }
    }

    fun refreshPermissions() {
        localState.update { it.copy(permissions = PermissionHelper.checkAll(app)) }
    }

    fun clearStatusMessage() {
        localState.update { it.copy(statusMessage = null) }
    }

    fun setHistoryChartMode(mode: HistoryChartMode) {
        localState.update { it.copy(historyChartMode = mode) }
    }

    fun setShowScoreBreakdown(show: Boolean) {
        localState.update { it.copy(showScoreBreakdownSheet = show) }
    }

    fun setShowBedsideClock(show: Boolean) {
        localState.update { it.copy(showBedsideClock = show) }
    }

    fun toggleChecklistItem(itemId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.toggleChecklistItem(itemId)
        }
    }

    fun startManualSleepCheck() {
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            coordinator.handleEvent(
                event = SleepEvent(now, SleepEventType.MANUAL_SLEEP_START, "Manual bedtime check"),
                source = SleepSource.LIVE_MONITOR,
                ignoreBedtimeWindow = true,
            )
            val delay = repository.getRules().onsetCheckDelayMinutes
            localState.update {
                it.copy(statusMessage = "Checking inactivity for $delay min from ${TimeFormatters.formatTime(now)}")
            }
        }
    }

    fun evaluateCheckNow() {
        viewModelScope.launch(Dispatchers.IO) {
            coordinator.runDelayedOnsetCheck(System.currentTimeMillis())
        }
    }

    fun logManualWake() {
        viewModelScope.launch(Dispatchers.IO) {
            coordinator.handleEvent(
                event = SleepEvent(System.currentTimeMillis(), SleepEventType.MANUAL_WAKE, "Manual wake"),
                source = SleepSource.LIVE_MONITOR,
                ignoreBedtimeWindow = true,
            )
            localState.update { it.copy(statusMessage = "Wake time logged — tap your latest night to add mood & notes") }
        }
    }

    fun cancelSleepCheck() {
        viewModelScope.launch(Dispatchers.IO) {
            coordinator.cancelActiveCheck()
            localState.update { it.copy(statusMessage = "Active check cleared") }
        }
    }

    fun scanLastNightFromUsageStats() {
        if (!PermissionHelper.hasUsageAccess(app)) {
            localState.update { it.copy(statusMessage = "Enable Usage Access to scan last night's phone activity") }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            localState.update { it.copy(isScanning = true) }
            try {
                val rules = repository.getRules()
                val result = UsageStatsAnalyzer.scanLastNight(app, rules)
                if (result != null) {
                    repository.saveAnalyzedSession(result)
                    localState.update {
                        it.copy(
                            isScanning = false,
                            statusMessage = "Detected ${TimeFormatters.formatDuration(result.netSleepMinutes)} sleep from usage history",
                        )
                    }
                } else {
                    localState.update {
                        it.copy(
                            isScanning = false,
                            statusMessage = "No ${rules.onsetCheckDelayMinutes}+ min sleep gap found in the last 18 hours",
                        )
                    }
                }
            } catch (_: Exception) {
                localState.update {
                    it.copy(
                        isScanning = false,
                        statusMessage = "Unable to read usage events right now",
                    )
                }
            }
        }
    }

    fun updateRules(transform: (SleepRules) -> SleepRules) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateRules(transform)
            val updated = repository.getRules()
            if (updated.alarmEnabled) {
                WakeAlarmScheduler.scheduleNextAlarm(app, updated.alarmHour, updated.alarmMinute)
            } else {
                WakeAlarmScheduler.cancelAlarm(app)
            }
            if (updated.windDownEnabled) {
                WindDownScheduler.schedule(
                    app,
                    updated.targetBedtimeHour,
                    updated.targetBedtimeMinute,
                    updated.windDownMinutesBefore,
                )
            } else {
                WindDownScheduler.cancel(app)
            }
            if (localState.value.showSimulatorSheet) {
                runSimulatorInternal(localState.value.simulatorConfig, updated)
            }
        }
    }

    fun setAlarmTime(hour: Int, minute: Int) {
        updateRules { it.copy(alarmHour = hour, alarmMinute = minute, alarmEnabled = true) }
        localState.update {
            it.copy(
                showTimePickerDialog = false,
                statusMessage = "Wake alarm set for ${TimeFormatters.formatHourMinute(hour, minute)}",
            )
        }
    }

    fun setTargetBedtime(hour: Int, minute: Int) {
        updateRules { it.copy(targetBedtimeHour = hour, targetBedtimeMinute = minute) }
        localState.update {
            it.copy(
                showBedtimePickerDialog = false,
                statusMessage = "Target bedtime set to ${TimeFormatters.formatHourMinute(hour, minute)}",
            )
        }
    }

    fun setShowTimePicker(show: Boolean) {
        localState.update { it.copy(showTimePickerDialog = show) }
    }

    fun setShowBedtimePicker(show: Boolean) {
        localState.update { it.copy(showBedtimePickerDialog = show) }
    }

    fun previewAlarmScreen() {
        val intent = Intent(app, AlarmRingingActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { app.startActivity(intent) }
    }

    fun selectSession(session: SleepSessionWithInterruptions?) {
        localState.update { it.copy(selectedSessionId = session?.session?.id) }
    }

    fun selectSessionById(id: Long) {
        localState.update { it.copy(selectedSessionId = id) }
    }

    fun saveSessionReflection(
        sessionId: Long,
        mood: SleepMood?,
        tags: Set<HabitTag>,
        noteText: String,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateSessionReflection(sessionId, mood, tags, noteText)
            localState.update { it.copy(statusMessage = "Saved morning check-in") }
        }
    }

    fun deleteSession(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteSession(id)
            localState.update {
                it.copy(
                    selectedSessionId = if (it.selectedSessionId == id) null else it.selectedSessionId,
                    statusMessage = "Session removed",
                )
            }
        }
    }

    fun clearSimulatedSessions() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteSimulatedSessions()
            localState.update { it.copy(statusMessage = "Cleared simulated nights") }
        }
    }

    fun buildJsonBackup(): String = SleepBackupCodec.exportJson(uiState.value.sessions)

    fun buildCsvBackup(): String = SleepBackupCodec.exportCsv(uiState.value.sessions)

    fun markBackupExported(formatLabel: String) {
        updateRules { it.copy(lastBackupMs = System.currentTimeMillis()) }
        localState.update { it.copy(statusMessage = "$formatLabel backup saved") }
    }

    fun importJsonBackup(raw: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val parsed = SleepBackupCodec.importJson(raw)
            parsed.onSuccess { bundles ->
                val count = repository.importBackupBundles(bundles)
                localState.update {
                    it.copy(
                        statusMessage = if (count > 0) {
                            "Imported $count sleep ${if (count == 1) "night" else "nights"}"
                        } else {
                            "No new nights to import"
                        },
                    )
                }
            }.onFailure {
                localState.update { it.copy(statusMessage = "Could not read backup file") }
            }
        }
    }

    fun showMessage(message: String) {
        localState.update { it.copy(statusMessage = message) }
    }

    fun openSimulator() {
        viewModelScope.launch(Dispatchers.IO) {
            val rules = repository.getRules()
            val config = localState.value.simulatorConfig
            val result = computeSimulation(config, rules)
            localState.update {
                it.copy(
                    showSimulatorSheet = true,
                    simulatorResult = result,
                )
            }
        }
    }

    fun closeSimulator() {
        localState.update { it.copy(showSimulatorSheet = false) }
    }

    fun updateSimulatorConfig(transform: (SimulatorConfig) -> SimulatorConfig) {
        viewModelScope.launch(Dispatchers.IO) {
            val rules = repository.getRules()
            val next = transform(localState.value.simulatorConfig)
            runSimulatorInternal(next, rules)
        }
    }

    private fun runSimulatorInternal(config: SimulatorConfig, rules: SleepRules) {
        val result = computeSimulation(config, rules)
        localState.update { it.copy(simulatorConfig = config, simulatorResult = result) }
    }

    fun saveSimulatedSession() {
        val result = localState.value.simulatorResult ?: return
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveAnalyzedSession(result, deduplicateWindowMs = 60_000L)
            localState.update {
                it.copy(
                    showSimulatorSheet = false,
                    statusMessage = "Saved simulated night (${TimeFormatters.formatDuration(result.netSleepMinutes)})",
                )
            }
        }
    }

    private fun computeSimulation(config: SimulatorConfig, rules: SleepRules): AnalyzedSleepResult? {
        val baseCal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -1)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val lastUsageMs = (baseCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, config.lastUsageHour)
            set(Calendar.MINUTE, config.lastUsageMinute)
        }.timeInMillis

        val wakeCal = (baseCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, config.wakeAlarmHour)
            set(Calendar.MINUTE, config.wakeAlarmMinute)
            if (timeInMillis <= lastUsageMs) add(Calendar.DAY_OF_YEAR, 1)
        }
        val wakeMs = wakeCal.timeInMillis

        val events = mutableListOf(
            SleepEvent(lastUsageMs, SleepEventType.SCREEN_OFF, "Last phone usage"),
        )

        if (config.hasCall) {
            val callStartCal = (baseCal.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, config.callHour)
                set(Calendar.MINUTE, config.callMinute)
                if (timeInMillis <= lastUsageMs) add(Calendar.DAY_OF_YEAR, 1)
            }
            val callStartMs = callStartCal.timeInMillis
            val callEndMs = callStartMs + config.callDurationMinutes * 60_000L
            if (callStartMs in (lastUsageMs + 60_000L) until wakeMs) {
                events.add(SleepEvent(callStartMs, SleepEventType.CALL_STARTED, "Incoming call"))
                events.add(SleepEvent(callEndMs.coerceAtMost(wakeMs - 1000L), SleepEventType.CALL_ENDED, "Incoming call"))
            }
        }

        events.add(SleepEvent(wakeMs, SleepEventType.ALARM_DISMISSED, "Morning alarm dismissed"))

        return SleepDetectionEngine.analyzeTimeline(
            events = events,
            rules = rules,
            analysisNowMs = wakeMs,
            source = SleepSource.NIGHT_SIMULATOR,
        )
    }
}
