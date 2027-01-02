package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.PhonePaused
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.SleepScoreBreakdown
import com.example.domain.SleepSource
import com.example.domain.SleepTrackingState
import com.example.domain.TimeFormatters
import com.example.ui.SleepUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.OnsetCountdownRing
import com.example.ui.components.SleepClockDial24H
import com.example.ui.components.SleepScoreRing
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoTimestampStyle
import kotlinx.coroutines.delay

@Composable
fun TonightScreen(
    uiState: SleepUiState,
    onStartSleepCheck: () -> Unit,
    onLogWake: () -> Unit,
    onCancelCheck: () -> Unit,
    onEvaluateNow: () -> Unit,
    onScanLastNight: () -> Unit,
    onRequestUsageAccess: () -> Unit,
    onOpenSimulator: () -> Unit,
    onOpenAlarmTab: () -> Unit,
    onOpenRulesTab: () -> Unit,
    onToggleChecklist: (String) -> Unit,
    onOpenScoreBreakdown: () -> Unit,
    onDismissScoreBreakdown: () -> Unit,
    onSelectLatestSession: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(uiState.liveSnapshot.state) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val snap = uiState.liveSnapshot
    val rules = uiState.rules
    val scoreBreakdown = uiState.latestScoreBreakdown
    val breathingActive = snap.state == SleepTrackingState.PENDING_ONSET || snap.state == SleepTrackingState.SLEEPING

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
            ) {
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_sleep_hero_1798815457457)
                } else {
                    null
                }
                AsyncImage(
                    model = R.drawable.img_sleep_hero_1798815457457,
                    contentDescription = "Calm midnight sky over quiet mountain horizon",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.6f),
                                    MaterialTheme.colorScheme.background,
                                ),
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .widthIn(max = 600.dp)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val (pillLabel, pillBg, pillFg, pillIcon) = when (snap.state) {
                        SleepTrackingState.AWAKE -> Quad(
                            "Ready for bedtime",
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f),
                            MaterialTheme.colorScheme.onSurface,
                            Icons.Rounded.NightlightRound,
                        )
                        SleepTrackingState.PENDING_ONSET -> Quad(
                            "Verifying ${rules.onsetCheckDelayMinutes}-min inactivity",
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.primary,
                            Icons.Rounded.HourglassTop,
                        )
                        SleepTrackingState.SLEEPING -> Quad(
                            "Asleep · tracking",
                            MaterialTheme.colorScheme.secondaryContainer,
                            MaterialTheme.colorScheme.secondary,
                            Icons.Rounded.Bedtime,
                        )
                        SleepTrackingState.IN_INTERRUPTION -> Quad(
                            "Brief interruption check",
                            MaterialTheme.colorScheme.tertiaryContainer,
                            MaterialTheme.colorScheme.tertiary,
                            Icons.Rounded.PhonePaused,
                        )
                    }
                    StatusPill(
                        label = pillLabel,
                        containerColor = pillBg,
                        contentColor = pillFg,
                        icon = pillIcon,
                    )
                    Text(
                        text = "Stillnight",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Live tracker dial card with breathing glow
                GlassCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        val ringData = remember(snap, nowMs, rules) {
                            computeRingDisplay(snap, nowMs, rules.onsetCheckDelayMinutes, rules.sleepGoalMinutes)
                        }

                        OnsetCountdownRing(
                            progress = ringData.progress,
                            accentColor = when (snap.state) {
                                SleepTrackingState.SLEEPING -> MaterialTheme.colorScheme.secondary
                                SleepTrackingState.IN_INTERRUPTION -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.primary
                            },
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            breathingActive = breathingActive,
                        ) {
                            AnimatedContent(targetState = ringData, label = "ringContent") { data ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = data.topLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = data.primaryValue,
                                        style = MaterialTheme.typography.displayMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = data.bottomLabel,
                                        style = MonoTimestampStyle,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }

                        Text(
                            text = snap.lastEventSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        when (snap.state) {
                            SleepTrackingState.AWAKE -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Button(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onStartSleepCheck()
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(52.dp)
                                            .testTag("start_sleep_check_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Bedtime,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text("Start Check")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            if (uiState.permissions.usageAccessGranted) {
                                                onScanLastNight()
                                            } else {
                                                onRequestUsageAccess()
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(52.dp)
                                            .testTag("scan_last_night_button"),
                                    ) {
                                        if (uiState.isScanning) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text("Scan Night")
                                    }
                                }
                            }

                            SleepTrackingState.PENDING_ONSET -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Button(
                                        onClick = onEvaluateNow,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .testTag("check_now_button"),
                                    ) {
                                        Text("Check Status")
                                    }
                                    OutlinedButton(
                                        onClick = onCancelCheck,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .testTag("cancel_check_button"),
                                    ) {
                                        Text("Cancel")
                                    }
                                }
                            }

                            SleepTrackingState.SLEEPING, SleepTrackingState.IN_INTERRUPTION -> {
                                Button(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onLogWake()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("log_wake_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.tertiary,
                                        contentColor = MaterialTheme.colorScheme.onTertiary,
                                    ),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WbSunny,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text("I'm Awake · Log Wake Time")
                                }
                            }
                        }
                    }
                }

                // Sleep Score, Debt & Streak intelligence strip (shown once at least 1 session exists)
                if (scoreBreakdown != null) {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.extraLarge)
                            .clickable(onClick = onOpenScoreBreakdown)
                            .testTag("sleep_score_card"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            SleepScoreRing(
                                score = scoreBreakdown.totalScore,
                                gradeLabel = scoreBreakdown.gradeLabel,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Sleep Score",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Details",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    val debtMin = uiState.weeklyDebtMinutes
                                    Column {
                                        Text(
                                            text = if (debtMin > 0) "7d debt" else "7d surplus",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = TimeFormatters.formatDuration(kotlin.math.abs(debtMin)),
                                            style = MonoTimestampStyle,
                                            color = if (debtMin > 30) {
                                                MaterialTheme.colorScheme.tertiary
                                            } else {
                                                MaterialTheme.colorScheme.secondary
                                            },
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "Bedtime streak",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.LocalFireDepartment,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.tertiary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = "${uiState.consistencyStreak} nights",
                                                style = MonoTimestampStyle,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 24-Hour Circular Sleep Clock preview for latest night
                val latest = uiState.latestSession
                if (latest != null) {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.extraLarge)
                            .clickable(onClick = onSelectLatestSession)
                            .testTag("latest_clock_card"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = "Latest night clock",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${TimeFormatters.formatTime(latest.session.sleepStartMs)} → ${TimeFormatters.formatTime(latest.session.wakeTimeMs)}",
                                        style = MonoTimestampStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                StatusPill(
                                    label = when (latest.sleepSourceEnum) {
                                        SleepSource.NIGHT_SIMULATOR -> "Simulated"
                                        SleepSource.AUTO_USAGE_STATS -> "Auto scan"
                                        SleepSource.LIVE_MONITOR -> "Live"
                                        SleepSource.MANUAL -> "Manual"
                                    },
                                    containerColor = if (latest.sleepSourceEnum == SleepSource.NIGHT_SIMULATOR) {
                                        MaterialTheme.colorScheme.tertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    },
                                    contentColor = if (latest.sleepSourceEnum == SleepSource.NIGHT_SIMULATOR) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.secondary
                                    },
                                    icon = if (latest.sleepSourceEnum == SleepSource.NIGHT_SIMULATOR) {
                                        Icons.Rounded.Science
                                    } else {
                                        Icons.Rounded.CheckCircle
                                    },
                                )
                            }

                            SleepClockDial24H(
                                sleepStartMs = latest.session.sleepStartMs,
                                onsetConfirmedAtMs = latest.session.onsetConfirmedAtMs,
                                wakeTimeMs = latest.session.wakeTimeMs,
                                interruptions = latest.toInterruptionRecords(),
                                wakeSource = latest.wakeSourceEnum,
                                netSleepMinutes = latest.session.netSleepMinutes,
                                sleepScore = scoreBreakdown?.totalScore ?: latest.session.sleepScore,
                            )

                            Text(
                                text = latest.session.explanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    GlassCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "How Stillnight tracks your sleep",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Put your phone down at night (e.g., 10:00 PM). After ${rules.onsetCheckDelayMinutes} minutes of inactivity, sleep is anchored back to 10:00 PM. Brief calls under ${rules.maxBriefInterruptionMinutes} minutes never end your sleep, and morning alarm dismissal logs your exact wake time.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = onOpenSimulator,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("open_simulator_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Science,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("Try Night Simulator", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // Quick Alarm & Rules shortcuts
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlassCard(
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.large)
                            .clickable(onClick = onOpenAlarmTab)
                            .testTag("quick_alarm_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Alarm,
                                contentDescription = null,
                                tint = if (rules.alarmEnabled) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = TimeFormatters.formatHourMinute(rules.alarmHour, rules.alarmMinute),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (rules.alarmEnabled) {
                                    "Fade-in ${rules.alarmFadeInSeconds}s"
                                } else {
                                    "Wake alarm off"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    GlassCard(
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.large)
                            .clickable(onClick = onOpenRulesTab)
                            .testTag("quick_rules_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "${rules.onsetCheckDelayMinutes}m · ${rules.maxBriefInterruptionMinutes}m",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Check · call limit",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Daily Wind-Down Checklist
                if (uiState.checklist.isNotEmpty()) {
                    val doneCount = uiState.checklist.count { it.completed }
                    GlassCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Wind-down routine",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "$doneCount/${uiState.checklist.size}",
                                    style = MonoTimestampStyle,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                            uiState.checklist.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onToggleChecklist(item.id)
                                        }
                                        .padding(horizontal = 4.dp)
                                        .testTag("checklist_${item.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        imageVector = if (item.completed) {
                                            Icons.Rounded.CheckCircle
                                        } else {
                                            Icons.Rounded.RadioButtonUnchecked
                                        },
                                        contentDescription = if (item.completed) "Completed" else "Not completed",
                                        tint = if (item.completed) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None,
                                        ),
                                        color = if (item.completed) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // Missing permissions prompt card
                if (!uiState.permissions.usageAccessGranted) {
                    GlassCard(shape = MaterialTheme.shapes.large) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Enable automatic detection",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Grant Usage Access so Stillnight reads your last phone interaction at night.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(
                                onClick = onRequestUsageAccess,
                                modifier = Modifier.testTag("tonight_enable_usage_button"),
                            ) {
                                Text("Enable")
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.showScoreBreakdownSheet && scoreBreakdown != null) {
        ScoreBreakdownSheet(
            breakdown = scoreBreakdown,
            targetBedtimeLabel = TimeFormatters.formatHourMinute(rules.targetBedtimeHour, rules.targetBedtimeMinute),
            onDismiss = onDismissScoreBreakdown,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScoreBreakdownSheet(
    breakdown: SleepScoreBreakdown,
    targetBedtimeLabel: String,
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
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SleepScoreRing(
                    score = breakdown.totalScore,
                    gradeLabel = breakdown.gradeLabel,
                    size = 92.dp,
                )
                Column {
                    Text(
                        text = "Sleep Score Breakdown",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Transparent on-device formula from your last night.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            ScoreSubBar(
                label = "Duration vs. goal",
                points = breakdown.durationScore,
                maxPoints = 50,
                color = MaterialTheme.colorScheme.primary,
            )
            ScoreSubBar(
                label = "Restfulness (brief interruptions filtered)",
                points = breakdown.efficiencyScore,
                maxPoints = 25,
                color = MaterialTheme.colorScheme.secondary,
            )
            ScoreSubBar(
                label = "Bedtime consistency (target $targetBedtimeLabel)",
                points = breakdown.consistencyScore,
                maxPoints = 25,
                color = MaterialTheme.colorScheme.tertiary,
            )

            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text("Done")
            }
        }
    }
}

@Composable
private fun ScoreSubBar(
    label: String,
    points: Int,
    maxPoints: Int,
    color: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "$points / $maxPoints",
                style = MonoTimestampStyle,
                color = color,
            )
        }
        LinearProgressIndicator(
            progress = { (points.toFloat() / maxPoints.toFloat()).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
    }
}

private data class RingDisplay(
    val progress: Float,
    val topLabel: String,
    val primaryValue: String,
    val bottomLabel: String,
)

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

private fun computeRingDisplay(
    snap: com.example.domain.LiveSleepSnapshot,
    nowMs: Long,
    onsetDelayMinutes: Int,
    goalMinutes: Int,
): RingDisplay {
    return when (snap.state) {
        SleepTrackingState.AWAKE -> RingDisplay(
            progress = 0.08f,
            topLabel = "ONSET CHECK",
            primaryValue = "${onsetDelayMinutes}m",
            bottomLabel = "idle window",
        )

        SleepTrackingState.PENDING_ONSET -> {
            val start = snap.pendingLastUsageMs ?: nowMs
            val delayMs = onsetDelayMinutes.coerceAtLeast(1) * 60_000L
            val elapsedMs = (nowMs - start).coerceAtLeast(0L)
            val remainingMin = (((delayMs - elapsedMs).coerceAtLeast(0L)) / 60_000L).toInt()
            val progress = (elapsedMs.toFloat() / delayMs.toFloat()).coerceIn(0.05f, 1f)
            RingDisplay(
                progress = progress,
                topLabel = "CHECKING FROM",
                primaryValue = "${remainingMin}m left",
                bottomLabel = TimeFormatters.formatTime(start),
            )
        }

        SleepTrackingState.SLEEPING -> {
            val start = snap.confirmedSleepStartMs ?: nowMs
            val elapsedMin = ((nowMs - start).coerceAtLeast(0L) / 60_000L).toInt()
            val progress = (elapsedMin.toFloat() / goalMinutes.coerceAtLeast(60)).coerceIn(0.05f, 1f)
            RingDisplay(
                progress = progress,
                topLabel = "ASLEEP SINCE",
                primaryValue = TimeFormatters.formatDurationCompact(elapsedMin),
                bottomLabel = TimeFormatters.formatTime(start),
            )
        }

        SleepTrackingState.IN_INTERRUPTION -> {
            val start = snap.activeInterruptionStartMs ?: nowMs
            val interMin = ((nowMs - start).coerceAtLeast(0L) / 60_000L).toInt()
            RingDisplay(
                progress = 0.72f,
                topLabel = "INTERRUPTION",
                primaryValue = "${interMin}m",
                bottomLabel = "brief check",
            )
        }
    }
}
