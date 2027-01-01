package com.example.tracking

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.StillnightApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SleepCheckReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != SleepCheckScheduler.ACTION_CHECK_SLEEP_ONSET) return
        val app = context.applicationContext as? StillnightApp ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.container.coordinator.runDelayedOnsetCheck(System.currentTimeMillis())
            } finally {
                pendingResult.finish()
            }
        }
    }
}
