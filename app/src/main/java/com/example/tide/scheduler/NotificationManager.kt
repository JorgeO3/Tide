package com.example.tide.scheduler

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.tide.MainActivity
import com.example.tide.R
import com.example.tide.data.entity.ReminderPriority
import com.example.tide.scheduler.receivers.NotificationActionReceiver
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class TideNotificationManager(private val context: Context) {
    private val notificationManager: NotificationManagerCompat by lazy {
        NotificationManagerCompat.from(context)
    }

    fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val normalChannel = NotificationChannel(
                CHANNEL_REMINDERS_NORMAL,
                context.getString(R.string.channel_reminders_normal),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.channel_reminders_normal_desc)
            }

            val importantChannel = NotificationChannel(
                CHANNEL_REMINDERS_IMPORTANT,
                context.getString(R.string.channel_reminders_important),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_reminders_important_desc)
                enableVibration(true)
            }

            val quietChannel = NotificationChannel(
                CHANNEL_QUIET,
                context.getString(R.string.channel_quiet),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.channel_quiet_desc)
                setSound(null, null)
            }

            notificationManager.createNotificationChannels(
                listOf(normalChannel, importantChannel, quietChannel)
            )
        }
    }

    fun showNotification(
        instanceId: String,
        reminderId: String,
        title: String,
        content: String,
        priority: ReminderPriority,
        category: String,
        scheduledAt: Instant,
        useQuietChannel: Boolean = false
    ): Boolean {
        if (!checkNotificationPermission()) {
            return false
        }

        val channelId = when {
            useQuietChannel && priority != ReminderPriority.IMPORTANT -> CHANNEL_QUIET
            priority == ReminderPriority.IMPORTANT -> CHANNEL_REMINDERS_IMPORTANT
            else -> CHANNEL_REMINDERS_NORMAL
        }
        val groupKey = buildGroupKey(category, scheduledAt)
        val openPendingIntent = getOpenReminderPendingIntent(reminderId, instanceId)

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(
                when {
                    useQuietChannel -> NotificationCompat.PRIORITY_LOW
                    priority == ReminderPriority.IMPORTANT -> NotificationCompat.PRIORITY_HIGH
                    else -> NotificationCompat.PRIORITY_DEFAULT
                }
            )
            .setAutoCancel(true)
            .setGroup(groupKey)
            .setContentIntent(openPendingIntent)
            .addAction(
                R.drawable.ic_done,
                context.getString(R.string.action_done),
                NotificationActionReceiver.getPendingIntent(context, instanceId, reminderId, "DONE")
            )
            .addAction(
                R.drawable.ic_snooze,
                context.getString(R.string.action_snooze),
                NotificationActionReceiver.getPendingIntent(context, instanceId, reminderId, "SNOOZE")
            )
            .addAction(
                R.drawable.ic_notification,
                context.getString(R.string.action_open),
                NotificationActionReceiver.getPendingIntent(
                    context = context,
                    instanceId = instanceId,
                    reminderId = reminderId,
                    action = "OPEN"
                )
            )
            .build()

        notificationManager.notify(instanceId.hashCode(), notification)
        notificationManager.notify(groupKey.hashCode(), buildGroupSummary(groupKey, category, scheduledAt, channelId))
        return true
    }

    fun checkNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationManager.areNotificationsEnabled()
        } else {
            true
        }
    }

    fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Activity-level API is used by UI flow in ReminderForm.
        }
    }

    private fun getOpenReminderPendingIntent(reminderId: String, instanceId: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_REMINDER_ID, reminderId)
        }
        return PendingIntent.getActivity(
            context,
            "open:$reminderId:$instanceId".hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildGroupSummary(groupKey: String, category: String, scheduledAt: Instant, channel: String = CHANNEL_REMINDERS_NORMAL): android.app.Notification {
        val dayText = scheduledAt
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .format(DateTimeFormatter.ISO_LOCAL_DATE)
        return NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("$category reminders")
            .setContentText("Notifications for $dayText")
            .setStyle(NotificationCompat.InboxStyle().setSummaryText("Open Tide for details"))
            .setGroup(groupKey)
            .setGroupSummary(true)
            .setAutoCancel(true)
            .build()
    }

    private fun buildGroupKey(category: String, scheduledAt: Instant): String {
        val day = scheduledAt.atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)
        return "tide_${category}_$day"
    }

    companion object {
        const val CHANNEL_REMINDERS_NORMAL = "reminders_normal"
        const val CHANNEL_REMINDERS_IMPORTANT = "reminders_important"
        const val CHANNEL_QUIET = "reminders_quiet"
    }
}
