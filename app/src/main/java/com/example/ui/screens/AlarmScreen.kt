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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.alarm.WakeAlarmScheduler
import com.example.alarm.WindDownScheduler
import com.example.domain.SleepRules
import com.example.domain.TimeFormatters
import com.example.ui.SleepUiState
import com.example.ui.components.GlassCard
import com.example.ui.theme.MonoTimestampStyle
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmScreen(
    uiState: SleepUiState,
    onUpdateRules: ((SleepRules) -> SleepRules) -> Unit,
    onOpenTimePicker: () -> Unit,
    onDismissTimePicker: () -> Unit,
    onSetAlarmTime: (Int, Int) -> Unit,
    onOpenBedtimePicker: () -> Unit,
    onDismissBedtimePicker: () -> Unit,
    onSetTargetBedtime: (Int, Int) -> Unit,
    onPreviewAlarm: () -> Unit,
    onOpenBedsideClock: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rules = uiState.rules
    val nextTriggerMs = remember(rules.alarmHour, rules.alarmMinute, rules.alarmEnabled) {
        if (rules.alarmEnabled) {
            WakeAlarmScheduler.computeNextTriggerMs(rules.alarmHour, rules.alarmMinute)
        } else {
            null
        }
    }
    val remainingMinutes = remember(nextTriggerMs) {
        nextTriggerMs?.let { ((it - System.currentTimeMillis()).coerceAtLeast(0L) / 60_000L).toInt() }
    }
    val nextWindDownMs = remember(
        rules.targetBedtimeHour,
        rules.targetBedtimeMinute,
        rules.windDownMinutesBefore,
        rules.windDownEnabled,
    ) {
        if (rules.windDownEnabled) {
            WindDownScheduler.computeNextTriggerMs(
                rules.targetBedtimeHour,
                rules.targetBedtimeMinute,
                rules.windDownMinutesBefore,
            )
        } else {
            null
        }
    }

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
                Text(
                    text = "Alarm & Wind-Down",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Gentle fade-in wake alarm, bedtime reminders, and nightstand clock.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Hero Alarm Clock Card
        item {
            GlassCard(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = if (rules.alarmEnabled) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(34.dp),
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.large)
                            .clickable(onClick = onOpenTimePicker)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("alarm_time_display"),
                    ) {
                        Text(
                            text = TimeFormatters.formatHourMinute(rules.alarmHour, rules.alarmMinute),
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 48.sp),
                            color = if (rules.alarmEnabled) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit alarm time",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    Text(
                        text = if (remainingMinutes != null) {
                            "Rings in ${TimeFormatters.formatDuration(remainingMinutes)}"
                        } else {
                            "Built-in alarm is turned off"
                        },
                        style = MonoTimestampStyle,
                        color = if (rules.alarmEnabled) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Enable wake alarm",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Switch(
                            checked = rules.alarmEnabled,
                            onCheckedChange = { checked -> onUpdateRules { it.copy(alarmEnabled = checked) } },
                            modifier = Modifier.testTag("alarm_enabled_switch"),
                        )
                    }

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
                                imageVector = Icons.Rounded.Vibration,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Vibrate gently",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Switch(
                            checked = rules.alarmVibrate,
                            onCheckedChange = { checked -> onUpdateRules { it.copy(alarmVibrate = checked) } },
                            modifier = Modifier.testTag("alarm_vibrate_switch"),
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    // Progressive volume fade-in
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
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
                                    imageVector = Icons.Rounded.VolumeUp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Volume fade-in",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = if (rules.alarmFadeInSeconds == 0) "Instant" else "${rules.alarmFadeInSeconds}s",
                                style = MonoTimestampStyle,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                        Slider(
                            value = rules.alarmFadeInSeconds.toFloat(),
                            onValueChange = { v ->
                                val rounded = ((v / 15f).roundToInt() * 15).coerceIn(0, 120)
                                onUpdateRules { it.copy(alarmFadeInSeconds = rounded) }
                            },
                            valueRange = 0f..120f,
                            steps = 7,
                            modifier = Modifier.testTag("alarm_fadein_slider"),
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Snooze duration",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf(5, 10, 15).forEach { mins ->
                                FilterChip(
                                    selected = rules.snoozeMinutes == mins,
                                    onClick = { onUpdateRules { it.copy(snoozeMinutes = mins) } },
                                    label = { Text("${mins} min") },
                                    modifier = Modifier.testTag("snooze_chip_$mins"),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onPreviewAlarm,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("preview_alarm_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Preview")
                        }
                        Button(
                            onClick = onOpenBedsideClock,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("open_bedside_clock_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NightsStay,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Bedside")
                        }
                    }
                }
            }
        }

        // Bedtime Wind-Down Reminder Card
        item {
            GlassCard(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bedtime,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Column {
                                Text(
                                    text = "Wind-down reminder",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = nextWindDownMs?.let {
                                        "Next nudge at ${TimeFormatters.formatTime(it)}"
                                    } ?: "Daily bedtime prep alert",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = rules.windDownEnabled,
                            onCheckedChange = { checked -> onUpdateRules { it.copy(windDownEnabled = checked) } },
                            modifier = Modifier.testTag("wind_down_switch"),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable(onClick = onOpenBedtimePicker)
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                            .testTag("target_bedtime_row"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Target bedtime",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = TimeFormatters.formatHourMinute(rules.targetBedtimeHour, rules.targetBedtimeMinute),
                            style = MonoTimestampStyle,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(30, 45, 60).forEach { mins ->
                            FilterChip(
                                selected = rules.windDownMinutesBefore == mins,
                                onClick = { onUpdateRules { it.copy(windDownMinutesBefore = mins) } },
                                label = { Text("${mins}m before") },
                                modifier = Modifier.testTag("wind_down_chip_$mins"),
                            )
                        }
                    }
                }
            }
        }

        if (!uiState.permissions.exactAlarmGranted) {
            item {
                GlassCard(
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Exact alarm permission",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Allow exact scheduling so the alarm rings right on the minute.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = onRequestExactAlarm) {
                            Text("Allow")
                        }
                    }
                }
            }
        }

        item {
            GlassCard(
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Also syncs with Clock app alarms",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Stillnight listens for dismissal broadcasts from Android, Google, and Samsung Clock alarms as well.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (uiState.showTimePickerDialog) {
        val timePickerState = rememberTimePickerState(
            initialHour = rules.alarmHour,
            initialMinute = rules.alarmMinute,
            is24Hour = false,
        )
        AlertDialog(
            onDismissRequest = onDismissTimePicker,
            title = { Text("Set Wake Alarm") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                Button(
                    onClick = { onSetAlarmTime(timePickerState.hour, timePickerState.minute) },
                    modifier = Modifier.testTag("time_picker_confirm"),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissTimePicker) {
                    Text("Cancel")
                }
            },
        )
    }

    if (uiState.showBedtimePickerDialog) {
        val bedtimePickerState = rememberTimePickerState(
            initialHour = rules.targetBedtimeHour,
            initialMinute = rules.targetBedtimeMinute,
            is24Hour = false,
        )
        AlertDialog(
            onDismissRequest = onDismissBedtimePicker,
            title = { Text("Set Target Bedtime") },
            text = { TimePicker(state = bedtimePickerState) },
            confirmButton = {
                Button(
                    onClick = { onSetTargetBedtime(bedtimePickerState.hour, bedtimePickerState.minute) },
                    modifier = Modifier.testTag("bedtime_picker_confirm"),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissBedtimePicker) {
                    Text("Cancel")
                }
            },
        )
    }
}
