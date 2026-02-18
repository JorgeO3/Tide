package com.example.tide.scheduler.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.WorkManager

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val instanceId = intent.getStringExtra("instanceId")
        val reminderId = intent.getStringExtra("reminderId")
        
        if (instanceId != null && reminderId != null) {
            WorkManager.getInstance(context).enqueue(
                com.example.tide.scheduler.workers.NotificationWorker.createRequest(
                    instanceId,
                    reminderId
                )
            )
        }
    }
}