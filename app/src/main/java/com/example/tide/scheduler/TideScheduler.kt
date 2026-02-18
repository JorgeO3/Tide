package com.example.tide.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.AlarmManagerCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.tide.data.entity.AlarmMapEntity
import com.example.tide.data.entity.ScheduledInstanceEntity
import com.example.tide.scheduler.receivers.AlarmReceiver
import com.example.tide.scheduler.workers.ReconciliationWorker
import java.time.Instant
import java.util.concurrent.TimeUnit

class TideScheduler(private val context: Context) {
    private val alarmManager: AlarmManager by lazy {
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    }

    fun scheduleAlarm(instance: ScheduledInstanceEntity): AlarmMapEntity {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = "ALARM_${instance.instanceId}"
            putExtra("instanceId", instance.instanceId)
            putExtra("reminderId", instance.reminderId)
        }

        val requestCode = instance.instanceId.hashCode()
        val pendingIntentKey = "alarm:${instance.instanceId}"
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val triggerTime = instance.scheduledAt.toEpochMilli()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && alarmManager.canScheduleExactAlarms()) {
            AlarmManagerCompat.setExactAndAllowWhileIdle(
                alarmManager,
                AlarmManager.RTC_WAKEUP,
                triggerTime,
                pendingIntent
            )
        } else {
            AlarmManagerCompat.setAndAllowWhileIdle(
                alarmManager,
                AlarmManager.RTC_WAKEUP,
                triggerTime,
                pendingIntent
            )
        }

        return AlarmMapEntity(
            id = instance.instanceId,
            instanceId = instance.instanceId,
            requestCode = requestCode,
            pendingIntentKey = pendingIntentKey,
            scheduledAt = instance.scheduledAt
        )
    }

    fun cancelAlarm(instanceId: String) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = "ALARM_$instanceId"
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            instanceId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    fun scheduleAuditorWork() {
        val request = PeriodicWorkRequestBuilder<ReconciliationWorker>(24, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            AUDITOR_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun checkExactAlarmPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    companion object {
        private const val AUDITOR_WORK_NAME = "tide_reconciliation_auditor"
    }
}
