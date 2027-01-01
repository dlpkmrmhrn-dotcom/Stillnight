package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import com.example.data.SleepPreferencesStore
import com.example.data.SleepRepository
import com.example.data.StillnightDatabase
import com.example.tracking.SleepEventCoordinator
import com.example.tracking.SystemEventReceiver

class AppContainer(context: Context) {
    val database: StillnightDatabase = StillnightDatabase.getInstance(context)
    val preferencesStore: SleepPreferencesStore = SleepPreferencesStore(context)
    val repository: SleepRepository = SleepRepository(
        dao = database.sleepDao(),
        preferencesStore = preferencesStore,
    )
    val coordinator: SleepEventCoordinator = SleepEventCoordinator(
        appContext = context.applicationContext,
        repository = repository,
    )
}

class StillnightApp : Application() {

    lateinit var container: AppContainer
        private set

    private var screenStateReceiver: SystemEventReceiver? = null

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createNotificationChannels()
        registerScreenStateReceiver()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return

            val alarmChannel = NotificationChannel(
                SleepEventCoordinator.CHANNEL_ALARM_ID,
                getString(R.string.channel_alarm_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = getString(R.string.channel_alarm_desc)
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                setSound(
                    uri,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                enableVibration(true)
            }

            val sleepChannel = NotificationChannel(
                SleepEventCoordinator.CHANNEL_SLEEP_ID,
                getString(R.string.channel_sleep_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.channel_sleep_desc)
            }

            nm.createNotificationChannel(alarmChannel)
            nm.createNotificationChannel(sleepChannel)
        }
    }

    private fun registerScreenStateReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        val receiver = SystemEventReceiver()
        screenStateReceiver = receiver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(receiver, filter)
        }
    }
}
