package com.example.alarm

import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.example.StillnightApp
import com.example.domain.SleepEvent
import com.example.domain.SleepEventType
import com.example.domain.SleepSource
import com.example.domain.TimeFormatters
import com.example.ui.theme.StillnightTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AlarmRingingActivity : ComponentActivity() {

    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            )
        }

        val app = application as StillnightApp
        startAlarmFeedback(app)

        setContent {
            StillnightTheme(darkTheme = true) {
                var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
                LaunchedEffect(Unit) {
                    while (true) {
                        nowMs = System.currentTimeMillis()
                        delay(1000L)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.background,
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f),
                                    MaterialTheme.colorScheme.background,
                                ),
                            ),
                        )
                        .safeDrawingPadding()
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Spacer(modifier = Modifier.height(40.dp))
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WbTwilight,
                                    contentDescription = "Morning wake alarm",
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(36.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(24.dp))
                            Text(
                                text = "Good morning",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = TimeFormatters.formatTime(nowMs),
                                style = MaterialTheme.typography.displayLarge.copy(fontSize = 54.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Dismissing logs your exact wake time.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Button(
                                onClick = { dismissAndFinish(app) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(58.dp)
                                    .testTag("alarm_dismiss_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.tertiary,
                                    contentColor = MaterialTheme.colorScheme.onTertiary,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AlarmOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = "Dismiss & Log Sleep",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }

                            OutlinedButton(
                                onClick = { snoozeAndFinish(app) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("alarm_snooze_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Snooze,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(text = "Snooze 5 minutes")
                            }
                        }
                    }
                }
            }
        }
    }

    private fun startAlarmFeedback(app: StillnightApp) {
        lifecycleScope.launch {
            val rules = app.container.repository.getRules()
            val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val activeRingtone = runCatching {
                RingtoneManager.getRingtone(this@AlarmRingingActivity, alarmUri)?.apply {
                    audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && rules.alarmFadeInSeconds > 0) {
                        volume = 0.08f
                    }
                    play()
                }
            }.getOrNull()
            ringtone = activeRingtone

            if (activeRingtone != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && rules.alarmFadeInSeconds > 0) {
                launch {
                    val steps = 20
                    val stepDelayMs = (rules.alarmFadeInSeconds * 1000L / steps).coerceAtLeast(250L)
                    for (step in 1..steps) {
                        delay(stepDelayMs)
                        val nextVol = (0.08f + (0.92f * step / steps)).coerceIn(0f, 1f)
                        runCatching {
                            if (ringtone?.isPlaying == true) {
                                ringtone?.volume = nextVol
                            }
                        }
                    }
                }
            }

            if (rules.alarmVibrate) {
                val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    getSystemService(VibratorManager::class.java)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    getSystemService(Vibrator::class.java)
                }
                vibrator = vib
                val pattern = longArrayOf(0, 600, 600)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vib?.vibrate(VibrationEffect.createWaveform(pattern, 0))
                } else {
                    @Suppress("DEPRECATION")
                    vib?.vibrate(pattern, 0)
                }
            }
        }
    }

    private fun stopFeedback() {
        runCatching { ringtone?.stop() }
        runCatching { vibrator?.cancel() }
        WakeAlarmReceiver.dismissAlarmNotification(this)
    }

    private fun dismissAndFinish(app: StillnightApp) {
        stopFeedback()
        lifecycleScope.launch {
            val now = System.currentTimeMillis()
            app.container.coordinator.handleEvent(
                event = SleepEvent(now, SleepEventType.ALARM_DISMISSED, "Morning alarm dismissed"),
                source = SleepSource.LIVE_MONITOR,
                ignoreBedtimeWindow = true,
            )
            val rules = app.container.repository.getRules()
            if (rules.alarmEnabled) {
                WakeAlarmScheduler.scheduleNextAlarm(app, rules.alarmHour, rules.alarmMinute)
            }
            finish()
        }
    }

    private fun snoozeAndFinish(app: StillnightApp) {
        stopFeedback()
        lifecycleScope.launch {
            val rules = app.container.repository.getRules()
            WakeAlarmScheduler.scheduleSnooze(app, rules.snoozeMinutes)
            finish()
        }
    }

    override fun onDestroy() {
        stopFeedback()
        super.onDestroy()
    }
}
