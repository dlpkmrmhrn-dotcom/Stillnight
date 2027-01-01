package com.example.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.StillnightApp
import com.example.alarm.AlarmRingingActivity
import com.example.alarm.WakeAlarmScheduler
import com.example.data.SleepSessionWithInterruptions
import com.example.domain.AnalyzedSleepResult
import com.example.domain.LiveSleepSnapshot
import com.example.domain.SleepDetectionEngine
import com.example.domain.SleepEvent
import com.example.domain.SleepEventType
import com.example.domain.SleepRules
import com.example.domain.SleepSource
import com.example.domain.TimeFormatters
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

data class SleepUiState(
    val rules: SleepRules = SleepRules(),
    val liveSnapshot: LiveSleepSnapshot = LiveSleepSnapshot(),
    val sessions: List<SleepSessionWithInterruptions> = emptyList(),
    val permissions: PermissionStatus = PermissionStatus(),
    val statusMessage: String? = null,
    val isScanning: Boolean = false,
    val simulatorConfig: SimulatorConfig = SimulatorConfig(),
    val simulatorResult: AnalyzedSleepResult? = null,
    val selectedSession: SleepSessionWithInterruptions? = null,
    val showSimulatorSheet: Boolean = false,
    val showTimePickerDialog: Boolean = false,
) {
    val latestSession: SleepSessionWithInterruptions? get() = sessions.firstOrNull()
    val averageSleepMinutes: Int
        get() {
            val recent = sessions.take(7)
            return if (recent.isEmpty()) 0 else recent.map { it.session.netSleepMinutes }.average().toInt()
        }
    val hasSimulatedSessions: Boolean
        get() = sessions.any { it.sleepSourceEnum == SleepSource.NIGHT_SIMULATOR }
}

private data class LocalTransientState(
    val permissions: PermissionStatus = PermissionStatus(),
    val statusMessage: String? = null,
    val isScanning: Boolean = false,
    val simulatorConfig: SimulatorConfig = SimulatorConfig(),
    val simulatorResult: AnalyzedSleepResult? = null,
    val selectedSession: SleepSessionWithInterruptions? = null,
    val showSimulatorSheet: Boolean = false,
    val showTimePickerDialog: Boolean = false,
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
        localState,
    ) { rules, liveSnapshot, sessions, local ->
        SleepUiState(
            rules = rules,
            liveSnapshot = liveSnapshot,
            sessions = sessions,
            permissions = local.permissions,
            statusMessage = local.statusMessage,
            isScanning = local.isScanning,
            simulatorConfig = local.simulatorConfig,
            simulatorResult = local.simulatorResult,
            selectedSession = local.selectedSession,
            showSimulatorSheet = local.showSimulatorSheet,
            showTimePickerDialog = local.showTimePickerDialog,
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
        }
    }

    fun refreshPermissions() {
        localState.update { it.copy(permissions = PermissionHelper.checkAll(app)) }
    }

    fun clearStatusMessage() {
        localState.update { it.copy(statusMessage = null) }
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
            localState.update { it.copy(statusMessage = "Inactivity check updated") }
        }
    }

    fun logManualWake() {
        viewModelScope.launch(Dispatchers.IO) {
            coordinator.handleEvent(
                event = SleepEvent(System.currentTimeMillis(), SleepEventType.MANUAL_WAKE, "Manual wake"),
                source = SleepSource.LIVE_MONITOR,
                ignoreBedtimeWindow = true,
            )
            localState.update { it.copy(statusMessage = "Wake time logged") }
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

    fun setShowTimePicker(show: Boolean) {
        localState.update { it.copy(showTimePickerDialog = show) }
    }

    fun previewAlarmScreen() {
        val intent = Intent(app, AlarmRingingActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { app.startActivity(intent) }
    }

    fun selectSession(session: SleepSessionWithInterruptions?) {
        localState.update { it.copy(selectedSession = session) }
    }

    fun deleteSession(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteSession(id)
            localState.update {
                it.copy(
                    selectedSession = if (it.selectedSession?.session?.id == id) null else it.selectedSession,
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
