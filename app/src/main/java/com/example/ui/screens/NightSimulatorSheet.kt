package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.AnalyzedSleepResult
import com.example.domain.SleepRules
import com.example.domain.TimeFormatters
import com.example.domain.WakeSource
import com.example.ui.SimulatorConfig
import com.example.ui.components.SleepTimelineBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoTimestampStyle
import kotlin.math.roundToInt

/**
 * Interactive Night Simulator sheet allowing users to verify exactly how the
 * 30-min onset check, brief call filtering, and morning alarm dismissal work.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NightSimulatorSheet(
    config: SimulatorConfig,
    result: AnalyzedSleepResult?,
    rules: SleepRules,
    onUpdateConfig: ((SimulatorConfig) -> SimulatorConfig) -> Unit,
    onSave: () -> Unit,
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                StatusPill(
                    label = "Simulation Preview",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                    icon = Icons.Rounded.Bedtime,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Night Simulator",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Test how Stillnight checks ${rules.onsetCheckDelayMinutes} min after last usage and filters calls under ${rules.maxBriefInterruptionMinutes} min.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Live engine verdict card
            if (result != null) {
                val callWasIgnored = result.interruptions.any { it.isBrief }
                val wakeByCall = result.wakeSource == WakeSource.SUSTAINED_USAGE
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.large,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "Calculated sleep",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = TimeFormatters.formatDuration(result.netSleepMinutes),
                                    style = MaterialTheme.typography.displayMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            StatusPill(
                                label = when {
                                    wakeByCall -> "Ended at call"
                                    callWasIgnored -> "Call ignored"
                                    else -> "Full night"
                                },
                                containerColor = if (wakeByCall) {
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.2f)
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                },
                                contentColor = if (wakeByCall) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                },
                                icon = if (wakeByCall) Icons.Rounded.Warning else Icons.Rounded.CheckCircle,
                            )
                        }

                        SleepTimelineBar(
                            sleepStartMs = result.sleepStartMs,
                            onsetConfirmedAtMs = result.onsetConfirmedAtMs,
                            wakeTimeMs = result.wakeTimeMs,
                            interruptions = result.interruptions,
                            wakeSource = result.wakeSource,
                        )

                        Text(
                            text = result.explanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Bedtime slider (8:00 PM - 2:00 AM -> 20..26)
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Last phone usage",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = TimeFormatters.formatHourMinute(config.lastUsageHour, config.lastUsageMinute),
                        style = MonoTimestampStyle,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                val bedtimeSlider = if (config.lastUsageHour < 12) config.lastUsageHour + 24 else config.lastUsageHour
                Slider(
                    value = bedtimeSlider.toFloat(),
                    onValueChange = { v ->
                        val hour = v.roundToInt() % 24
                        onUpdateConfig { it.copy(lastUsageHour = hour, lastUsageMinute = 0) }
                    },
                    valueRange = 20f..26f,
                    steps = 5,
                    modifier = Modifier.testTag("sim_bedtime_slider"),
                )
            }

            // Phone call interruption toggle & duration
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = MaterialTheme.shapes.medium,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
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
                                imageVector = Icons.Rounded.Call,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Include phone call at ${TimeFormatters.formatHourMinute(config.callHour, config.callMinute)}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Switch(
                            checked = config.hasCall,
                            onCheckedChange = { checked -> onUpdateConfig { it.copy(hasCall = checked) } },
                            modifier = Modifier.testTag("sim_call_toggle"),
                        )
                    }

                    if (config.hasCall) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Call duration",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "${config.callDurationMinutes} min (limit ${rules.maxBriefInterruptionMinutes} min)",
                                style = MonoTimestampStyle,
                                color = if (config.callDurationMinutes <= rules.maxBriefInterruptionMinutes) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Slider(
                            value = config.callDurationMinutes.toFloat(),
                            onValueChange = { v ->
                                onUpdateConfig { it.copy(callDurationMinutes = v.roundToInt().coerceIn(1, 20)) }
                            },
                            valueRange = 1f..20f,
                            steps = 18,
                            modifier = Modifier.testTag("sim_call_duration_slider"),
                        )
                    }
                }
            }

            // Wake alarm slider (4:00 AM - 10:00 AM)
            Column {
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
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Morning alarm dismissed",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = TimeFormatters.formatHourMinute(config.wakeAlarmHour, config.wakeAlarmMinute),
                        style = MonoTimestampStyle,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
                Slider(
                    value = config.wakeAlarmHour.toFloat(),
                    onValueChange = { v ->
                        onUpdateConfig { it.copy(wakeAlarmHour = v.roundToInt(), wakeAlarmMinute = 30) }
                    },
                    valueRange = 4f..10f,
                    steps = 5,
                    modifier = Modifier.testTag("sim_wake_slider"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    Text("Close")
                }
                Button(
                    onClick = onSave,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("sim_save_button"),
                ) {
                    Text("Save Simulation")
                }
            }
        }
    }
}
