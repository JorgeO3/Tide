package com.example.tide.scheduler.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager

class TimeChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED -> {
                WorkManager.getInstance(context).enqueueUniqueWork(
                    "tide_reconcile_time_change",
                    ExistingWorkPolicy.REPLACE,
                    com.example.tide.scheduler.workers.ReconciliationWorker.createRequest()
                )
            }
        }
    }
}
