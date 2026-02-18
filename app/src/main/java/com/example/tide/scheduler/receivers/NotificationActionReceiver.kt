package com.example.tide.scheduler.receivers

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.WorkManager
import com.example.tide.MainActivity

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val instanceId = intent.getStringExtra("instanceId")
        val reminderId = intent.getStringExtra("reminderId")
        val action = intent.getStringExtra("action")

        if (instanceId != null && reminderId != null && action != null) {
            if (action.equals("OPEN", ignoreCase = true)) {
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(MainActivity.EXTRA_OPEN_REMINDER_ID, reminderId)
                }
                context.startActivity(openIntent)
            }

            WorkManager.getInstance(context).enqueue(
                com.example.tide.scheduler.workers.NotificationActionWorker.createRequest(
                    instanceId,
                    reminderId,
                    action
                )
            )
        }
    }

    companion object {
        fun getPendingIntent(
            context: Context,
            instanceId: String,
            reminderId: String,
            action: String
        ): PendingIntent {
            val intent = Intent(context, NotificationActionReceiver::class.java).apply {
                this.action = "ACTION_$action"
                putExtra("instanceId", instanceId)
                putExtra("reminderId", reminderId)
                putExtra("action", action)
            }

            return PendingIntent.getBroadcast(
                context,
                "$instanceId:$action".hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
