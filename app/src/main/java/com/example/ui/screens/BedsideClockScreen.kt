package com.example.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.SleepRules
import com.example.domain.SleepTrackingState
import com.example.domain.TimeFormatters
import com.example.ui.theme.MonoTimestampStyle
import kotlinx.coroutines.delay

/**
 * Ultra-dim pure-black OLED nightstand clock mode keeping the screen gently awake.
 * Tap anywhere or press Back to exit.
 */
@Composable
fun BedsideClockScreen(
    rules: SleepRules,
    trackingState: SleepTrackingState,
    onExit: () -> Unit,
) {
    BackHandler(onBack = onExit)

    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val dimText = Color(0xFFB39B7D)
    val dimmerText = Color(0xFF5A5248)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(onClick = onExit)
            .safeDrawingPadding()
            .padding(24.dp)
            .testTag("bedside_clock_overlay"),
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = TimeFormatters.formatDate(nowMs).uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
                color = dimmerText,
            )
            Text(
                text = TimeFormatters.formatTime(nowMs),
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 68.sp, letterSpacing = (-2).sp),
                fontWeight = FontWeight.Normal,
                color = dimText,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bedtime,
                    contentDescription = null,
                    tint = dimmerText,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = when (trackingState) {
                        SleepTrackingState.PENDING_ONSET -> "Checking ${rules.onsetCheckDelayMinutes}-min inactivity"
                        SleepTrackingState.SLEEPING -> "Sleep active"
                        SleepTrackingState.IN_INTERRUPTION -> "Brief interruption"
                        SleepTrackingState.AWAKE -> "Nightstand ready"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = dimmerText,
                )
            }
            if (rules.alarmEnabled) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = dimText.copy(alpha = 0.65f),
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = TimeFormatters.formatHourMinute(rules.alarmHour, rules.alarmMinute),
                        style = MonoTimestampStyle,
                        color = dimText.copy(alpha = 0.65f),
                    )
                }
            }
        }

        Text(
            text = "Tap anywhere to exit",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF332F2B),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp),
        )
    }
}
