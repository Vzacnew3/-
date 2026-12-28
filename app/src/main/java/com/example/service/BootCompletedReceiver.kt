package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.ShagomerApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val app = context.applicationContext as? ShagomerApp ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = app.preferencesRepository.getSnapshot()
                if (action == Intent.ACTION_BOOT_COMPLETED) {
                    app.preferencesRepository.resetSensorBaseline()
                }
                if (prefs.isTrackingEnabled &&
                    StepCounterService.hasRequiredRuntimePermission(context, prefs.countingSource)
                ) {
                    StepCounterService.start(context, prefs.countingSource)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
