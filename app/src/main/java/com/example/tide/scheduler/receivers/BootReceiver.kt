package com.example.tide.scheduler.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_LOCKED_BOOT_COMPLETED) {
            // After reboot, rebuild schedule/alarm state deterministically.
            WorkManager.getInstance(context).enqueueUniqueWork(
                "tide_full_rebuild_boot",
                ExistingWorkPolicy.REPLACE,
                com.example.tide.scheduler.workers.FullRebuildWorker.createRequest()
            )
        }
    }
}
