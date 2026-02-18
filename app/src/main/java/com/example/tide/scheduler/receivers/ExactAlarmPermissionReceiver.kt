package com.example.tide.scheduler.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager

class ExactAlarmPermissionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED") {
            WorkManager.getInstance(context).enqueueUniqueWork(
                "tide_reconcile_exact_alarm_permission",
                ExistingWorkPolicy.REPLACE,
                com.example.tide.scheduler.workers.ReconciliationWorker.createRequest()
            )
        }
    }
}
