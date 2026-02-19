package com.example.tide.scheduler.workers

import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager

object ReconcileEnqueuer {
    const val UNIQUE_WORK_NAME = "tide_reconcile"

    fun enqueue(workManager: WorkManager) {
        workManager.enqueueUniqueWork(
            UNIQUE_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            ReconciliationWorker.createRequest()
        )
    }
}
