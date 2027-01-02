package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.SleepSessionWithInterruptions
import com.example.domain.InterruptionRecord
import com.example.domain.InterruptionType
import com.example.domain.TimeFormatters
import com.example.domain.WakeSource
import com.example.ui.theme.MonoTimestampStyle

@Composable
fun StatusPill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(50),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/**
 * Circular Canvas indicator for the 30-minute sleep onset check countdown or live sleep halo.
 */
@Composable
fun OnsetCountdownRing(
    progress: Float,
    accentColor: Color,
    trackColor: Color,
    size: Dp = 176.dp,
    strokeWidth: Dp = 10.dp,
    breathingActive: Boolean = false,
    content: @Composable () -> Unit,
) {
    val haloScale = rememberBreathingScale(active = breathingActive)
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(inset, inset)

            // Soft radial breathing glow behind the ring
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = if (breathingActive) 0.24f else 0.14f),
                        Color.Transparent,
                    ),
                    center = Offset(this.size.width / 2f, this.size.height / 2f),
                    radius = this.size.minDimension * 0.52f * haloScale,
                ),
            )

            // Background track
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            // Progress sweep
            drawArc(
                brush = Brush.sweepGradient(
                    listOf(
                        accentColor.copy(alpha = 0.55f),
                        accentColor,
                        accentColor.copy(alpha = 0.9f),
                    ),
                ),
                startAngle = -90f,
                sweepAngle = (progress.coerceIn(0f, 1f)) * 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }
        content()
    }
}

/**
 * Custom Canvas timeline showing:
 * - Last phone usage anchor (e.g., 10:00 PM)
 * - 30-min verification bracket (e.g., 10:00 -> 10:30 PM)
 * - Continuous sleep bar
 * - Brief interruption markers (e.g., 2:00 AM 2m call kept asleep)
 * - Morning alarm dismissal / wake marker (e.g., 6:30 AM)
 */
@Composable
fun SleepTimelineBar(
    sleepStartMs: Long,
    onsetConfirmedAtMs: Long,
    wakeTimeMs: Long,
    interruptions: List<InterruptionRecord>,
    wakeSource: WakeSource,
    modifier: Modifier = Modifier,
) {
    val sleepColor = MaterialTheme.colorScheme.primary
    val onsetVerifyColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val briefColor = MaterialTheme.colorScheme.secondary
    val longInterColor = MaterialTheme.colorScheme.error
    val wakeColor = if (wakeSource == WakeSource.ALARM_DISMISSAL) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.primary
    }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val totalMs = (wakeTimeMs - sleepStartMs).coerceAtLeast(1L).toFloat()

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
        ) {
            val padX = 10.dp.toPx()
            val barWidth = (size.width - padX * 2f).coerceAtLeast(1f)
            val barHeight = 16.dp.toPx()
            val barTop = (size.height - barHeight) / 2f

            // Base track
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(padX, barTop),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f),
            )

            // Main continuous sleep block
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(sleepColor.copy(alpha = 0.85f), sleepColor, wakeColor.copy(alpha = 0.85f)),
                    startX = padX,
                    endX = padX + barWidth,
                ),
                topLeft = Offset(padX, barTop),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f),
            )

            // Verification bracket overlay (e.g. 10:00 -> 10:30 PM)
            val verifyFraction = ((onsetConfirmedAtMs - sleepStartMs).coerceAtLeast(0L).toFloat() / totalMs).coerceIn(0f, 1f)
            if (verifyFraction > 0.01f) {
                val verifyX = padX + barWidth * verifyFraction
                drawRoundRect(
                    color = onsetVerifyColor,
                    topLeft = Offset(padX, barTop),
                    size = Size((verifyX - padX).coerceAtLeast(6f), barHeight),
                    cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f),
                )
                drawLine(
                    color = sleepColor,
                    start = Offset(verifyX, barTop - 6.dp.toPx()),
                    end = Offset(verifyX, barTop + barHeight + 6.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f),
                )
            }

            // Interruption markers (mint = brief, kept asleep; rose = extended)
            for (inter in interruptions) {
                val startFrac = ((inter.startMs - sleepStartMs).toFloat() / totalMs).coerceIn(0f, 1f)
                val endFrac = ((inter.endMs - sleepStartMs).toFloat() / totalMs).coerceIn(startFrac, 1f)
                val xStart = padX + barWidth * startFrac
                val markerW = (barWidth * (endFrac - startFrac)).coerceAtLeast(5.dp.toPx())
                val color = if (inter.isBrief) briefColor else longInterColor
                drawRoundRect(
                    color = color,
                    topLeft = Offset(xStart, barTop - 3.dp.toPx()),
                    size = Size(markerW, barHeight + 6.dp.toPx()),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                )
            }

            // Start anchor dot (last usage)
            drawCircle(
                color = sleepColor,
                radius = 5.dp.toPx(),
                center = Offset(padX, barTop + barHeight / 2f),
            )
            // Wake / Alarm dismissal anchor dot
            drawCircle(
                color = wakeColor,
                radius = 6.dp.toPx(),
                center = Offset(padX + barWidth, barTop + barHeight / 2f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = TimeFormatters.formatTime(sleepStartMs),
                    style = MonoTimestampStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Last usage",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (onsetConfirmedAtMs > sleepStartMs) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = TimeFormatters.formatTime(onsetConfirmedAtMs),
                        style = MonoTimestampStyle,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Confirmed",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = TimeFormatters.formatTime(wakeTimeMs),
                    style = MonoTimestampStyle,
                    color = wakeColor,
                )
                Text(
                    text = if (wakeSource == WakeSource.ALARM_DISMISSAL) "Alarm dismissed" else "Wake",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (interruptions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(briefColor),
                )
                val first = interruptions.first()
                val kind = if (first.type == InterruptionType.PHONE_CALL) "call" else "check"
                Text(
                    text = if (interruptions.size == 1) {
                        "${TimeFormatters.formatTime(first.startMs)} · ${first.durationMinutes}m $kind (${if (first.isBrief) "ignored" else "wake"})"
                    } else {
                        "${interruptions.size} brief interruptions ignored as wake time"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (first.isBrief) briefColor else longInterColor,
                )
            }
        }
    }
}

/**
 * 7-night rounded bar chart with dashed sleep goal line.
 */
@Composable
fun WeeklySleepChart(
    sessions: List<SleepSessionWithInterruptions>,
    goalMinutes: Int,
    modifier: Modifier = Modifier,
) {
    val displayed = sessions.take(7).reversed()
    val maxMinutes = maxOf(goalMinutes + 90, displayed.maxOfOrNull { it.session.netSleepMinutes } ?: 600, 600)
    val barColor = MaterialTheme.colorScheme.primary
    val goalMetColor = MaterialTheme.colorScheme.secondary
    val goalColor = MaterialTheme.colorScheme.tertiary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(144.dp),
        ) {
            val count = maxOf(displayed.size, 7)
            val gap = 12.dp.toPx()
            val slotWidth = (size.width - gap * (count - 1)) / count
            val barWidth = slotWidth.coerceAtMost(32.dp.toPx())
            val chartHeight = size.height - 8.dp.toPx()

            // Dashed goal line
            val goalRatio = (goalMinutes.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f)
            val goalY = chartHeight * (1f - goalRatio) + 4.dp.toPx()
            drawLine(
                color = goalColor.copy(alpha = 0.75f),
                start = Offset(0f, goalY),
                end = Offset(size.width, goalY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
            )

            for (i in 0 until count) {
                val xCenter = i * (slotWidth + gap) + slotWidth / 2f
                val left = xCenter - barWidth / 2f

                // Track bar
                drawRoundRect(
                    color = trackColor.copy(alpha = 0.6f),
                    topLeft = Offset(left, 4.dp.toPx()),
                    size = Size(barWidth, chartHeight),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                )

                val item = displayed.getOrNull(i)
                if (item != null) {
                    val ratio = (item.session.netSleepMinutes.toFloat() / maxMinutes.toFloat()).coerceIn(0.06f, 1f)
                    val h = chartHeight * ratio
                    val top = chartHeight - h + 4.dp.toPx()
                    val meetsGoal = item.session.netSleepMinutes >= goalMinutes
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            if (meetsGoal) {
                                listOf(goalMetColor, barColor)
                            } else {
                                listOf(barColor, barColor.copy(alpha = 0.65f))
                            },
                        ),
                        topLeft = Offset(left, top),
                        size = Size(barWidth, h),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val count = maxOf(displayed.size, 7)
            for (i in 0 until count) {
                val item = displayed.getOrNull(i)
                Text(
                    text = item?.let { TimeFormatters.formatDayShort(it.session.wakeTimeMs) } ?: "–",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item != null) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    },
                    modifier = Modifier.width(34.dp),
                )
            }
        }
    }
}
