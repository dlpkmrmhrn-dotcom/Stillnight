package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.SleepSessionWithInterruptions
import com.example.domain.HabitTag
import com.example.domain.InterruptionRecord
import com.example.domain.InterruptionType
import com.example.domain.SleepAnalyticsEngine
import com.example.domain.SleepMood
import com.example.domain.SleepSource
import com.example.domain.TimeFormatters
import com.example.domain.WakeSource
import com.example.ui.HistoryChartMode
import com.example.ui.SleepUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.MonthlySleepHeatmap
import com.example.ui.components.SleepClockDial24H
import com.example.ui.components.SleepRegularityDriftChart
import com.example.ui.components.SleepTimelineBar
import com.example.ui.components.StatusPill
import com.example.ui.components.WeeklySleepChart
import com.example.ui.theme.MonoTimestampStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    uiState: SleepUiState,
    onSelectChartMode: (HistoryChartMode) -> Unit,
    onSelectSession: (SleepSessionWithInterruptions?) -> Unit,
    onSelectSessionById: (Long) -> Unit,
    onSaveReflection: (Long, SleepMood?, Set<HabitTag>, String) -> Unit,
    onDeleteSession: (Long) -> Unit,
    onClearSimulated: () -> Unit,
    onOpenSimulator: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Sleep Insights",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (uiState.hasSimulatedSessions) {
                        TextButton(
                            onClick = onClearSimulated,
                            modifier = Modifier.testTag("clear_simulated_button"),
                        ) {
                            Text("Clear simulated")
                        }
                    }
                }
                Text(
                    text = "Track trends, bedtime drift, and monthly goal consistency.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Segmented view mode switcher
        item {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
            ) {
                HistoryChartMode.entries.forEachIndexed { idx, mode ->
                    SegmentedButton(
                        selected = uiState.historyChartMode == mode,
                        onClick = { onSelectChartMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = idx,
                            count = HistoryChartMode.entries.size,
                        ),
                        modifier = Modifier.testTag("history_mode_${mode.name.lowercase()}"),
                    ) {
                        Text(mode.label)
                    }
                }
            }
        }

        // Primary Visualization Card
        item {
            GlassCard(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    AnimatedContent(targetState = uiState.historyChartMode, label = "historyChartMode") { mode ->
                        when (mode) {
                            HistoryChartMode.OVERVIEW -> {
                                val comp = uiState.weeklyComparison
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Bottom,
                                    ) {
                                        Column {
                                            Text(
                                                text = "7-night average",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = if (uiState.averageSleepMinutes > 0) {
                                                    TimeFormatters.formatDuration(uiState.averageSleepMinutes)
                                                } else {
                                                    "—"
                                                },
                                                style = MaterialTheme.typography.displayMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "Goal ${TimeFormatters.formatDuration(uiState.rules.sleepGoalMinutes)}",
                                                style = MonoTimestampStyle,
                                                color = MaterialTheme.colorScheme.tertiary,
                                            )
                                            if (comp.previousWeekCount > 0) {
                                                Text(
                                                    text = "${SleepAnalyticsEngine.formatSignedMinutes(comp.deltaMinutes)} vs prior week",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (comp.deltaMinutes >= 0) {
                                                        MaterialTheme.colorScheme.secondary
                                                    } else {
                                                        MaterialTheme.colorScheme.tertiary
                                                    },
                                                )
                                            }
                                        }
                                    }

                                    WeeklySleepChart(
                                        sessions = uiState.sessions,
                                        goalMinutes = uiState.rules.sleepGoalMinutes,
                                    )
                                }
                            }

                            HistoryChartMode.REGULARITY -> {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(
                                        text = "Bedtime & wake drift",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (uiState.regularitySeries.isEmpty()) {
                                        Text(
                                            text = "Log a few nights to compare how steady your sleep schedule stays.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        SleepRegularityDriftChart(
                                            items = uiState.regularitySeries,
                                            rules = uiState.rules,
                                            onSelectSession = onSelectSessionById,
                                        )
                                    }
                                }
                            }

                            HistoryChartMode.CALENDAR -> {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(
                                        text = "Monthly heatmap",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    MonthlySleepHeatmap(
                                        cells = uiState.monthlyHeatmap,
                                        onSelectSession = onSelectSessionById,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (uiState.sessions.isEmpty()) {
            item {
                GlassCard(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = "No nights logged yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Once your first night completes or you scan last night's usage, your sleep sessions appear here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = onOpenSimulator,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("history_open_simulator_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Science,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Try Night Simulator")
                        }
                    }
                }
            }
        } else {
            items(
                items = uiState.sessions,
                key = { it.session.id },
            ) { item ->
                SessionHistoryCard(
                    item = item,
                    onClick = { onSelectSession(item) },
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth(),
                )
            }
        }
    }

    val selected = uiState.selectedSession
    if (selected != null) {
        SessionDetailSheet(
            item = selected,
            onSaveReflection = { mood, tags, note ->
                onSaveReflection(selected.session.id, mood, tags, note)
            },
            onDelete = { onDeleteSession(selected.session.id) },
            onDismiss = { onSelectSession(null) },
        )
    }
}

@Composable
private fun SessionHistoryCard(
    item: SleepSessionWithInterruptions,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val briefCount = item.interruptions.count { it.isBrief }
    GlassCard(
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("session_card_${item.session.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = TimeFormatters.formatDate(item.session.wakeTimeMs),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = TimeFormatters.formatDuration(item.session.netSleepMinutes),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (item.session.sleepScore != null) {
                            Text(
                                text = "Score ${item.session.sleepScore}",
                                style = MonoTimestampStyle,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "${TimeFormatters.formatTime(item.session.sleepStartMs)} → ${TimeFormatters.formatTime(item.session.wakeTimeMs)}",
                        style = MonoTimestampStyle,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "${item.session.efficiencyPercent}% restful",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPill(
                    label = when (item.wakeSourceEnum) {
                        WakeSource.ALARM_DISMISSAL -> "Alarm wake"
                        WakeSource.SUSTAINED_USAGE -> "Phone wake"
                        WakeSource.MANUAL_STOP -> "Manual wake"
                        WakeSource.ESTIMATED_ONGOING -> "Ongoing"
                    },
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                    contentColor = MaterialTheme.colorScheme.tertiary,
                    icon = if (item.wakeSourceEnum == WakeSource.ALARM_DISMISSAL) {
                        Icons.Rounded.Alarm
                    } else {
                        Icons.Rounded.WbSunny
                    },
                )

                if (briefCount > 0) {
                    StatusPill(
                        label = "$briefCount brief ignored",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.secondary,
                        icon = Icons.Rounded.Call,
                    )
                }

                item.moodEnum?.let { mood ->
                    StatusPill(
                        label = mood.label,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                    )
                }

                if (item.sleepSourceEnum == SleepSource.NIGHT_SIMULATOR) {
                    StatusPill(
                        label = "Simulated",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        icon = Icons.Rounded.Science,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SessionDetailSheet(
    item: SleepSessionWithInterruptions,
    onSaveReflection: (SleepMood?, Set<HabitTag>, String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val records = remember(item) { item.toInterruptionRecords() }
    var pinnedInterruption by remember(item) { mutableStateOf<InterruptionRecord?>(records.firstOrNull()) }
    var selectedMood by remember(item) { mutableStateOf(item.moodEnum) }
    var selectedTags by remember(item) { mutableStateOf(item.habitTags.toSet()) }
    var noteText by remember(item) { mutableStateOf(item.session.noteText) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = TimeFormatters.formatDate(item.session.wakeTimeMs),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = TimeFormatters.formatDuration(item.session.netSleepMinutes),
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = "${item.session.efficiencyPercent}% restful",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }

            SleepClockDial24H(
                sleepStartMs = item.session.sleepStartMs,
                onsetConfirmedAtMs = item.session.onsetConfirmedAtMs,
                wakeTimeMs = item.session.wakeTimeMs,
                interruptions = records,
                wakeSource = item.wakeSourceEnum,
                netSleepMinutes = item.session.netSleepMinutes,
                sleepScore = item.session.sleepScore,
                size = 196.dp,
            )

            SleepTimelineBar(
                sleepStartMs = item.session.sleepStartMs,
                onsetConfirmedAtMs = item.session.onsetConfirmedAtMs,
                wakeTimeMs = item.session.wakeTimeMs,
                interruptions = records,
                wakeSource = item.wakeSourceEnum,
            )

            // Interactive pinned call / screen interruption selector
            if (records.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Detected interruption pins",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        records.forEach { rec ->
                            val isSelected = pinnedInterruption == rec
                            FilterChip(
                                selected = isSelected,
                                onClick = { pinnedInterruption = rec },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (rec.type == InterruptionType.PHONE_CALL) {
                                            Icons.Rounded.Call
                                        } else {
                                            Icons.Rounded.PhoneAndroid
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text("${TimeFormatters.formatTime(rec.startMs)} · ${rec.durationMinutes}m") },
                            )
                        }
                    }

                    pinnedInterruption?.let { pin ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Text(
                                text = "${if (pin.type == InterruptionType.PHONE_CALL) "Phone call" else "Screen glance"} from ${TimeFormatters.formatTime(pin.startMs)} to ${TimeFormatters.formatTime(pin.endMs)} (${pin.durationMinutes} min) — ${if (pin.isBrief) "under brief limit, ignored as wake time." else "exceeded brief limit, treated as waking."}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (pin.isBrief) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }

            // Morning reflection: mood, tags, and dream/sleep note
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Morning check-in",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SleepMood.entries.forEach { mood ->
                        FilterChip(
                            selected = selectedMood == mood,
                            onClick = { selectedMood = if (selectedMood == mood) null else mood },
                            label = { Text(mood.label) },
                            modifier = Modifier.testTag("mood_chip_${mood.name.lowercase()}"),
                        )
                    }
                }

                Text(
                    text = "Habit tags",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    HabitTag.entries.forEach { tag ->
                        val active = selectedTags.contains(tag)
                        FilterChip(
                            selected = active,
                            onClick = {
                                selectedTags = if (active) selectedTags - tag else selectedTags + tag
                            },
                            label = { Text(tag.label) },
                            modifier = Modifier.testTag("tag_chip_${tag.id}"),
                        )
                    }
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Sleep or dream note") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("session_note_input"),
                    minLines = 2,
                    maxLines = 4,
                )

                Button(
                    onClick = {
                        onSaveReflection(selectedMood, selectedTags, noteText)
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_reflection_button"),
                ) {
                    Text("Save Check-In")
                }
            }

            OutlinedButton(
                onClick = onDelete,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("delete_session_button"),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text("Delete Session")
            }
        }
    }
}
