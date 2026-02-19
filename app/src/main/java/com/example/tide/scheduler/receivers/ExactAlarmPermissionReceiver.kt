package com.example.tide.scheduler.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.WorkManager
import com.example.tide.scheduler.workers.ReconcileEnqueuer

class ExactAlarmPermissionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED") {
            ReconcileEnqueuer.enqueue(WorkManager.getInstance(context))
        }
    }
}
