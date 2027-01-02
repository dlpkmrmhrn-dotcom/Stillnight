package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.CalendarDayCell
import com.example.domain.InterruptionRecord
import com.example.domain.RegularityBarItem
import com.example.domain.SleepAnalyticsEngine
import com.example.domain.SleepRules
import com.example.domain.TimeFormatters
import com.example.domain.WakeSource
import com.example.ui.theme.MonoTimestampStyle
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Refined modern translucent sanctuary card with subtle 1dp luminous outline.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = MaterialTheme.shapes.extraLarge,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        shape = shape,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        ),
    ) {
        content()
    }
}

/**
 * Circular animated Sleep Score ring (0–100) with grade label.
 */
@Composable
fun SleepScoreRing(
    score: Int,
    gradeLabel: String,
    size: Dp = 84.dp,
    strokeWidth: Dp = 7.dp,
    modifier: Modifier = Modifier,
) {
    val targetProgress = (score.coerceIn(0, 100) / 100f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "scoreRing",
    )
    val ringColor = when {
        score >= 85 -> MaterialTheme.colorScheme.secondary
        score >= 65 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.tertiary
    }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$score",
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = gradeLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = ringColor,
            )
        }
    }
}

/**
 * 24-Hour Circular Sleep Clock Dial:
 * - Maps 12:00 AM at top (-90°), 6:00 AM right (0°), 12:00 PM bottom (90°), 6:00 PM left (180°).
 * - Displays continuous sleep arc from last usage (e.g., 10:00 PM) to morning alarm dismissal (6:30 AM).
 * - Overlays the 30-min verification bracket, mint dots for ignored brief calls, and amber alarm wake pin.
 */
@Composable
fun SleepClockDial24H(
    sleepStartMs: Long,
    onsetConfirmedAtMs: Long,
    wakeTimeMs: Long,
    interruptions: List<InterruptionRecord>,
    wakeSource: WakeSource,
    netSleepMinutes: Int,
    sleepScore: Int?,
    modifier: Modifier = Modifier,
    size: Dp = 220.dp,
) {
    val sleepColor = MaterialTheme.colorScheme.primary
    val confirmColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
    val briefColor = MaterialTheme.colorScheme.secondary
    val longInterColor = MaterialTheme.colorScheme.error
    val wakeColor = if (wakeSource == WakeSource.ALARM_DISMISSAL) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.primary
    }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)

    fun angleForEpoch(epochMs: Long): Float {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
        val mins = cal.get(Calendar.HOUR_OF_DAY) * 60f + cal.get(Calendar.MINUTE)
        return (mins / 1440f) * 360f - 90f
    }

    val startAngle = angleForEpoch(sleepStartMs)
    val durationHours = ((wakeTimeMs - sleepStartMs).coerceAtLeast(0L) / 3_600_000f)
    val rawSweep = (durationHours / 24f) * 360f
    val animatedSweep by animateFloatAsState(
        targetValue = rawSweep.coerceIn(6f, 355f),
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "clockSweep",
    )
    val confirmSweep = (((onsetConfirmedAtMs - sleepStartMs).coerceAtLeast(0L) / 3_600_000f) / 24f * 360f)
        .coerceIn(0f, animatedSweep)

    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(size)) {
                val strokePx = 18.dp.toPx()
                val radius = (this.size.minDimension - strokePx * 2f) / 2f
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val topLeft = Offset(center.x - radius, center.y - radius)
                val arcSize = Size(radius * 2f, radius * 2f)

                // Soft inner glow
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(sleepColor.copy(alpha = 0.12f), Color.Transparent),
                        center = center,
                        radius = radius * 1.1f,
                    ),
                )

                // 24-hour clock ticks
                for (hour in 0 until 24) {
                    val isMajor = hour % 6 == 0
                    val rad = ((hour / 24f) * 360f - 90f) * (PI / 180.0)
                    val innerR = radius + if (isMajor) 12.dp.toPx() else 14.dp.toPx()
                    val outerR = radius + if (isMajor) 20.dp.toPx() else 18.dp.toPx()
                    drawLine(
                        color = if (isMajor) tickColor.copy(alpha = 0.85f) else tickColor,
                        start = Offset(center.x + (cos(rad) * innerR).toFloat(), center.y + (sin(rad) * innerR).toFloat()),
                        end = Offset(center.x + (cos(rad) * outerR).toFloat(), center.y + (sin(rad) * outerR).toFloat()),
                        strokeWidth = if (isMajor) 2.2.dp.toPx() else 1.2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }

                // Track ring
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )

                // Sleep arc
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(sleepColor, sleepColor.copy(alpha = 0.8f), wakeColor.copy(alpha = 0.9f), sleepColor),
                        center = center,
                    ),
                    startAngle = startAngle,
                    sweepAngle = animatedSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )

                // 30-min verification dashed overlay
                if (confirmSweep > 0.5f) {
                    drawArc(
                        color = confirmColor,
                        startAngle = startAngle,
                        sweepAngle = confirmSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(
                            width = strokePx,
                            cap = StrokeCap.Butt,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f),
                        ),
                    )
                }

                // Interruption pin dots on the ring
                for (inter in interruptions) {
                    val interAngle = angleForEpoch(inter.startMs) * (PI / 180.0)
                    val pt = Offset(
                        x = center.x + (cos(interAngle) * radius).toFloat(),
                        y = center.y + (sin(interAngle) * radius).toFloat(),
                    )
                    drawCircle(
                        color = if (inter.isBrief) briefColor else longInterColor,
                        radius = 5.5.dp.toPx(),
                        center = pt,
                    )
                    drawCircle(
                        color = Color(0xFF0B1020),
                        radius = 2.dp.toPx(),
                        center = pt,
                    )
                }

                // Bedtime anchor dot
                val startRad = startAngle * (PI / 180.0)
                drawCircle(
                    color = Color.White.copy(alpha = 0.95f),
                    radius = 4.5.dp.toPx(),
                    center = Offset(
                        x = center.x + (cos(startRad) * radius).toFloat(),
                        y = center.y + (sin(startRad) * radius).toFloat(),
                    ),
                )

                // Wake / alarm dismissal anchor dot
                val endRad = (startAngle + animatedSweep) * (PI / 180.0)
                drawCircle(
                    color = wakeColor,
                    radius = 6.dp.toPx(),
                    center = Offset(
                        x = center.x + (cos(endRad) * radius).toFloat(),
                        y = center.y + (sin(endRad) * radius).toFloat(),
                    ),
                )
            }

            // Center metric readout
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "24H CLOCK",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = TimeFormatters.formatDuration(netSleepMinutes),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (sleepScore != null) {
                    Text(
                        text = "Score $sleepScore",
                        style = MonoTimestampStyle,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            // Cardinal labels (12 AM top, 6 AM right, 12 PM bottom, 6 PM left)
            Text(
                text = "12a",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.TopCenter),
            )
            Text(
                text = "12p",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
            Text(
                text = "6a",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
            Text(
                text = "6p",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterStart),
            )
        }
    }
}

/**
 * Breathing ambient pulse multiplier used around the onset ring during active checks/sleep.
 */
@Composable
fun rememberBreathingScale(active: Boolean): Float {
    if (!active) return 1f
    val infinite = rememberInfiniteTransition(label = "breathingHalo")
    val pulse by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "haloScale",
    )
    return pulse
}

/**
 * Horizontal Bedtime & Wake Drift Chart on a shared 8 PM -> 11 AM clock axis.
 */
@Composable
fun SleepRegularityDriftChart(
    items: List<RegularityBarItem>,
    rules: SleepRules,
    onSelectSession: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val targetCycle = SleepAnalyticsEngine.targetBedtimeCycleMinutes(rules)
    val span = (SleepAnalyticsEngine.WINDOW_END_MINUTE_OF_DAY - SleepAnalyticsEngine.WINDOW_START_MINUTE_OF_DAY).toFloat()
    val targetFrac = ((targetCycle - SleepAnalyticsEngine.WINDOW_START_MINUTE_OF_DAY) / span).coerceIn(0f, 1f)
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val track = MaterialTheme.colorScheme.surfaceVariant

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Time axis labels
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 42.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            listOf("8p", "11p", "2a", "5a", "8a", "11a").forEach { lbl ->
                Text(
                    text = lbl,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        items.forEach { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectSession(item.sessionId) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.dayShort,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(42.dp),
                )
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(18.dp),
                ) {
                    val h = size.height
                    val trackH = 10.dp.toPx()
                    val top = (h - trackH) / 2f

                    drawRoundRect(
                        color = track.copy(alpha = 0.55f),
                        topLeft = Offset(0f, top),
                        size = Size(size.width, trackH),
                        cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
                    )

                    // Target bedtime vertical marker
                    val tx = size.width * targetFrac
                    drawLine(
                        color = tertiary.copy(alpha = 0.65f),
                        start = Offset(tx, 0f),
                        end = Offset(tx, h),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f), 0f),
                    )

                    val startX = size.width * item.startFraction
                    val barW = (size.width * (item.endFraction - item.startFraction)).coerceAtLeast(10.dp.toPx())
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            if (item.meetsGoal) {
                                listOf(primary, secondary)
                            } else {
                                listOf(primary.copy(alpha = 0.7f), primary)
                            },
                            startX = startX,
                            endX = startX + barW,
                        ),
                        topLeft = Offset(startX, top),
                        size = Size(barW, trackH),
                        cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "┆ Target bedtime ${TimeFormatters.formatHourMinute(rules.targetBedtimeHour, rules.targetBedtimeMinute)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
    }
}

/**
 * Monthly Sleep Calendar Heatmap showing goal intensity across a 6x7 aligned calendar grid.
 */
@Composable
fun MonthlySleepHeatmap(
    cells: List<CalendarDayCell>,
    onSelectSession: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                Text(
                    text = d,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        val rows = cells.chunked(7)
        rows.forEach { week ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                week.forEach { cell ->
                    val bgColor = when {
                        cell.sessionId == null -> MaterialTheme.colorScheme.surfaceVariant.copy(
                            alpha = if (cell.isCurrentMonth) 0.42f else 0.16f,
                        )
                        cell.goalRatio >= 0.95f -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.72f)
                        cell.goalRatio >= 0.78f -> MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.36f)
                    }
                    val borderMod = if (cell.isToday) {
                        Modifier.border(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.tertiary,
                            shape = RoundedCornerShape(10.dp),
                        )
                    } else {
                        Modifier
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .then(borderMod)
                            .background(bgColor)
                            .clickable(enabled = cell.sessionId != null) {
                                cell.sessionId?.let(onSelectSession)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${cell.dayNumber}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                fontWeight = if (cell.sessionId != null) FontWeight.SemiBold else FontWeight.Normal,
                                color = when {
                                    cell.sessionId != null && cell.goalRatio >= 0.95f -> MaterialTheme.colorScheme.onSecondary
                                    cell.sessionId != null -> MaterialTheme.colorScheme.onPrimaryContainer
                                    cell.isCurrentMonth -> MaterialTheme.colorScheme.onSurfaceVariant
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                },
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LegendDot(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), label = "Short")
            LegendDot(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f), label = "Good")
            LegendDot(color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.78f), label = "Goal met")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
