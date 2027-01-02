package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.SleepRules
import com.example.domain.TimeFormatters
import com.example.ui.SleepUiState
import com.example.ui.components.GlassCard
import com.example.ui.theme.MonoTimestampStyle
import kotlin.math.roundToInt

@Composable
fun RulesScreen(
    uiState: SleepUiState,
    onUpdateRules: ((SleepRules) -> SleepRules) -> Unit,
    onRequestUsageAccess: () -> Unit,
    onRequestPhonePermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onExportJson: () -> Unit,
    onExportCsv: () -> Unit,
    onImportJson: () -> Unit,
    onOpenSimulator: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rules = uiState.rules
    val perms = uiState.permissions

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
                    text = "Rules & Backup",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Configure onset verification, OLED theme, permissions, and local backups.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Core algorithm thresholds
        item {
            GlassCard(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                    imageVector = Icons.Rounded.HourglassTop,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "Sleep onset check",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = "${rules.onsetCheckDelayMinutes} min",
                                style = MonoTimestampStyle,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Text(
                            text = "After your phone goes idle, wait ${rules.onsetCheckDelayMinutes} min to verify sleep—then calculate sleep from that exact last-usage time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Slider(
                            value = rules.onsetCheckDelayMinutes.toFloat(),
                            onValueChange = { v ->
                                val rounded = ((v / 5f).roundToInt() * 5).coerceIn(10, 60)
                                onUpdateRules { it.copy(onsetCheckDelayMinutes = rounded) }
                            },
                            valueRange = 10f..60f,
                            steps = 9,
                            modifier = Modifier.testTag("rule_onset_slider"),
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "Brief interruption limit",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = "${rules.maxBriefInterruptionMinutes} min",
                                style = MonoTimestampStyle,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        Text(
                            text = "Calls or quick glances up to ${rules.maxBriefInterruptionMinutes} min are logged and ignored as wake time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Slider(
                            value = rules.maxBriefInterruptionMinutes.toFloat(),
                            onValueChange = { v ->
                                onUpdateRules { it.copy(maxBriefInterruptionMinutes = v.roundToInt().coerceIn(1, 15)) }
                            },
                            valueRange = 1f..15f,
                            steps = 13,
                            modifier = Modifier.testTag("rule_brief_slider"),
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Sleep goal",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = TimeFormatters.formatDuration(rules.sleepGoalMinutes),
                                style = MonoTimestampStyle,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                        Slider(
                            value = (rules.sleepGoalMinutes / 60f),
                            onValueChange = { hours ->
                                val mins = ((hours * 2f).roundToInt() * 30).coerceIn(360, 600)
                                onUpdateRules { it.copy(sleepGoalMinutes = mins) }
                            },
                            valueRange = 6f..10f,
                            steps = 7,
                            modifier = Modifier.testTag("rule_goal_slider"),
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                    RuleToggleRow(
                        title = "Auto-detect bedtime",
                        subtitle = "Active ${TimeFormatters.formatHourMinute(rules.bedtimeWindowStartHour, 0)} – ${TimeFormatters.formatHourMinute(rules.bedtimeWindowEndHour, 0)}",
                        checked = rules.autoDetectEnabled,
                        onCheckedChange = { checked -> onUpdateRules { it.copy(autoDetectEnabled = checked) } },
                        testTag = "rule_autodetect_switch",
                    )

                    RuleToggleRow(
                        title = "Ignore brief calls during sleep",
                        subtitle = "Distinguish phone calls from waking up",
                        checked = rules.callFilteringEnabled,
                        onCheckedChange = { checked -> onUpdateRules { it.copy(callFilteringEnabled = checked) } },
                        testTag = "rule_callfilter_switch",
                    )

                    RuleToggleRow(
                        title = "Subtract brief interruptions",
                        subtitle = "Deduct short call minutes from total sleep duration",
                        checked = rules.deductBriefInterruptions,
                        onCheckedChange = { checked -> onUpdateRules { it.copy(deductBriefInterruptions = checked) } },
                        testTag = "rule_deduct_switch",
                    )
                }
            }
        }

        // Appearance card (Pure-black OLED toggle)
        item {
            GlassCard(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DarkMode,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Column {
                            Text(
                                text = "Pure-Black OLED mode",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Switches background to true black for dim bedside viewing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = rules.oledBedsideMode,
                        onCheckedChange = { checked -> onUpdateRules { it.copy(oledBedsideMode = checked) } },
                        modifier = Modifier.testTag("rule_oled_switch"),
                    )
                }
            }
        }

        // Offline Backup & Export card (zero-permission SAF pickers)
        item {
            GlassCard(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Offline Backup & Export",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = rules.lastBackupMs?.let {
                                "Last exported ${TimeFormatters.formatDate(it)} at ${TimeFormatters.formatTime(it)}"
                            } ?: "100% private on device. Export anytime without accounts or cloud access.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onExportJson,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_json_button"),
                        ) {
                            Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("JSON")
                        }
                        OutlinedButton(
                            onClick = onExportCsv,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_csv_button"),
                        ) {
                            Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("CSV")
                        }
                    }
                    OutlinedButton(
                        onClick = onImportJson,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("import_json_button"),
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Import JSON Backup")
                    }
                }
            }
        }

        // Permissions checklist card
        item {
            GlassCard(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Device Permissions",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    PermissionRow(
                        icon = Icons.Rounded.Visibility,
                        title = "Usage Access",
                        subtitle = "Reads last phone interaction timestamp",
                        granted = perms.usageAccessGranted,
                        onEnable = onRequestUsageAccess,
                        testTag = "perm_usage_button",
                    )
                    PermissionRow(
                        icon = Icons.Rounded.Call,
                        title = "Call State Detection",
                        subtitle = "Detects brief phone calls during sleep",
                        granted = perms.phoneStateGranted,
                        onEnable = onRequestPhonePermission,
                        testTag = "perm_phone_button",
                    )
                    PermissionRow(
                        icon = Icons.Rounded.Notifications,
                        title = "Alarm & Status Alerts",
                        subtitle = "Delivers wake alarm and onset confirmations",
                        granted = perms.notificationsGranted,
                        onEnable = onRequestNotificationPermission,
                        testTag = "perm_notif_button",
                    )
                    PermissionRow(
                        icon = Icons.Rounded.Alarm,
                        title = "Exact Wake Alarm",
                        subtitle = "Ensures on-time alarm dismissal tracking",
                        granted = perms.exactAlarmGranted,
                        onEnable = onRequestExactAlarm,
                        testTag = "perm_exact_alarm_button",
                    )
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onOpenSimulator,
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("rules_open_simulator_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Science,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text("Test Rules in Night Simulator")
            }
        }
    }
}

@Composable
private fun RuleToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onEnable: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
            contentDescription = null,
            tint = if (granted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (granted) {
            Text(
                text = "Active",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        } else {
            TextButton(
                onClick = onEnable,
                modifier = Modifier.testTag(testTag),
            ) {
                Text("Enable")
            }
        }
    }
}
