package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.SleepSessionWithInterruptions
import com.example.domain.InterruptionType
import com.example.domain.SleepSource
import com.example.domain.TimeFormatters
import com.example.domain.WakeSource
import com.example.ui.SleepUiState
import com.example.ui.components.SleepTimelineBar
import com.example.ui.components.StatusPill
import com.example.ui.components.WeeklySleepChart
import com.example.ui.theme.MonoTimestampStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    uiState: SleepUiState,
    onSelectSession: (SleepSessionWithInterruptions?) -> Unit,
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
                        text = "Sleep History",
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
                    text = "Anchored to last phone usage and ended by alarm dismissal or sustained waking.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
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
                        Text(
                            text = "Goal ${TimeFormatters.formatDuration(uiState.rules.sleepGoalMinutes)}",
                            style = MonoTimestampStyle,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }

                    WeeklySleepChart(
                        sessions = uiState.sessions,
                        goalMinutes = uiState.rules.sleepGoalMinutes,
                    )
                }
            }
        }

        if (uiState.sessions.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.extraLarge,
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
    Surface(
        color = MaterialTheme.colorScheme.surface,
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
                    Text(
                        text = TimeFormatters.formatDuration(item.session.netSleepMinutes),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SessionDetailSheet(
    item: SleepSessionWithInterruptions,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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

            SleepTimelineBar(
                sleepStartMs = item.session.sleepStartMs,
                onsetConfirmedAtMs = item.session.onsetConfirmedAtMs,
                wakeTimeMs = item.session.wakeTimeMs,
                interruptions = item.toInterruptionRecords(),
                wakeSource = item.wakeSourceEnum,
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.large,
            ) {
                Text(
                    text = item.session.explanation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp),
                )
            }

            val records = item.toInterruptionRecords()
            if (records.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Detected interruptions",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    for (rec in records) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = if (rec.type == InterruptionType.PHONE_CALL) {
                                        Icons.Rounded.Call
                                    } else {
                                        Icons.Rounded.PhoneAndroid
                                    },
                                    contentDescription = null,
                                    tint = if (rec.isBrief) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "${TimeFormatters.formatTime(rec.startMs)} · ${rec.durationMinutes} min",
                                    style = MonoTimestampStyle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = if (rec.isBrief) "Ignored (kept asleep)" else "Wake trigger",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (rec.isBrief) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                            )
                        }
                    }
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
