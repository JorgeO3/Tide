package com.example.tide.data.repository

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import com.example.tide.scheduler.TideNotificationManager
import com.example.tide.scheduler.TideScheduler
import com.example.tide.settings.ReliabilitySettings
import com.example.tide.settings.dataStore
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.Instant

class ReliabilityRepository(private val context: Context) {
    private val scheduler by lazy { TideScheduler(context) }
    private val notificationManager by lazy { TideNotificationManager(context) }
    private val reliabilitySettings by lazy { ReliabilitySettings(context.dataStore) }

    fun canScheduleExactAlarms(): Boolean = scheduler.checkExactAlarmPermission()

    fun notificationsEnabled(): Boolean = notificationManager.checkNotificationPermission()

    fun isIgnoringBatteryOptimizations(): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun getNotificationChannelDiagnostics(): List<ChannelDiagnostic> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return emptyList()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channels = listOf(
            TideNotificationManager.CHANNEL_REMINDERS_NORMAL,
            TideNotificationManager.CHANNEL_REMINDERS_IMPORTANT_SOFT,
            TideNotificationManager.CHANNEL_REMINDERS_IMPORTANT,
            TideNotificationManager.CHANNEL_QUIET
        )
        return channels.map { id ->
            val channel = manager.getNotificationChannel(id)
            val importance = channel?.importance ?: NotificationManager.IMPORTANCE_NONE
            ChannelDiagnostic(
                id = id,
                name = channel?.name?.toString() ?: id,
                importance = importance,
                enabled = importance != NotificationManager.IMPORTANCE_NONE
            )
        }
    }

    suspend fun refreshPersistentReliabilityState() {
        val now = Instant.now()
        val previousLaunch = reliabilitySettings.lastAppLaunch.first()
        val previousFullRebuild = reliabilitySettings.lastFullRebuild.first()
        val minutesSinceLaunch = if (previousLaunch > 0L) {
            Duration.between(Instant.ofEpochMilli(previousLaunch), now).toMinutes()
        } else {
            0L
        }
        val forceStopLikely = previousLaunch > 0L &&
            previousFullRebuild in 1 until previousLaunch &&
            minutesSinceLaunch > 15

        reliabilitySettings.setCanScheduleExactAlarms(canScheduleExactAlarms())
        reliabilitySettings.setNotificationsEnabled(notificationsEnabled())
        reliabilitySettings.setWasForceStopped(forceStopLikely)
        reliabilitySettings.setLastAppLaunch(now.toEpochMilli())
    }
}

data class ChannelDiagnostic(
    val id: String,
    val name: String,
    val importance: Int,
    val enabled: Boolean
)
