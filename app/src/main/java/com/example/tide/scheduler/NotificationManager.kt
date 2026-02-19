package com.example.tide.scheduler

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.tide.MainActivity
import com.example.tide.data.entity.QuickActionType
import com.example.tide.R
import com.example.tide.data.entity.ReminderPriority
import com.example.tide.data.entity.ReminderSound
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
            val importantSoftChannel = NotificationChannel(
                CHANNEL_REMINDERS_IMPORTANT_SOFT,
                context.getString(R.string.channel_reminders_important_soft),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.channel_reminders_important_soft_desc)
                enableVibration(false)
                setSound(null, null)
            }

            val quietChannel = NotificationChannel(
                CHANNEL_QUIET,
                context.getString(R.string.channel_quiet),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.channel_quiet_desc)
                setSound(null, null)
            }

            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val normalChannels = ReminderSound.entries.map { sound ->
                NotificationChannel(
                    NotificationSoundChannelPolicy.channelIdFor(CHANNEL_REMINDERS_NORMAL, sound),
                    context.getString(R.string.channel_reminders_normal),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = context.getString(R.string.channel_reminders_normal_desc)
                    val soundUri = ReminderSoundPolicy.soundUri(context, sound)
                    if (soundUri != null) {
                        setSound(soundUri, audioAttributes)
                    }
                }
            }
            val importantChannels = ReminderSound.entries.map { sound ->
                NotificationChannel(
                    NotificationSoundChannelPolicy.channelIdFor(CHANNEL_REMINDERS_IMPORTANT, sound),
                    context.getString(R.string.channel_reminders_important),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.channel_reminders_important_desc)
                    enableVibration(true)
                    val soundUri = ReminderSoundPolicy.soundUri(context, sound)
                    if (soundUri != null) {
                        setSound(soundUri, audioAttributes)
                    }
                }
            }

            notificationManager.createNotificationChannels(
                buildList {
                    addAll(normalChannels)
                    addAll(importantChannels)
                    add(importantSoftChannel)
                    add(quietChannel)
                }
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
        useQuietChannel: Boolean = false,
        isSticky: Boolean = false,
        escalationLevel: Int = 0,
        quickActionType: QuickActionType? = null,
        quickActionData: String? = null,
        reminderSound: ReminderSound? = null
    ): Boolean {
        if (!checkNotificationPermission()) {
            return false
        }

        val behavior = NotificationPostPolicy.resolve(
            priority = priority,
            useQuietChannel = useQuietChannel,
            escalationLevel = escalationLevel,
            reminderSound = reminderSound
        )
        val groupKey = buildGroupKey(category, scheduledAt)
        val openPendingIntent = getOpenReminderPendingIntent(reminderId, instanceId)
        val categoryForNotification = if (behavior.fullScreenIntent) {
            NotificationCompat.CATEGORY_ALARM
        } else {
            NotificationCompat.CATEGORY_REMINDER
        }

        val builder = NotificationCompat.Builder(context, behavior.channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setCategory(categoryForNotification)
            .setPriority(behavior.priority)
            .setAutoCancel(!isSticky)
            .setOngoing(isSticky)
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
                    action = "OPEN",
                    quickActionType = quickActionType,
                    quickActionData = quickActionData
                )
            )

        if (behavior.defaults != 0) {
            builder.setDefaults(behavior.defaults)
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            ReminderSoundPolicy.soundUri(context, reminderSound)?.let { builder.setSound(it) }
        }
        if (behavior.fullScreenIntent) {
            builder.setFullScreenIntent(openPendingIntent, true)
        }

        val notification = builder.build()

        notificationManager.notify(instanceId.hashCode(), notification)
        notificationManager.notify(
            groupKey.hashCode(),
            buildGroupSummary(
                groupKey = groupKey,
                category = category,
                scheduledAt = scheduledAt,
                channel = behavior.channelId,
                isSticky = isSticky
            )
        )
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

    private fun buildGroupSummary(
        groupKey: String,
        category: String,
        scheduledAt: Instant,
        channel: String = CHANNEL_REMINDERS_NORMAL,
        isSticky: Boolean = false
    ): android.app.Notification {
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
            .setAutoCancel(!isSticky)
            .setOngoing(isSticky)
            .build()
    }

    private fun buildGroupKey(category: String, scheduledAt: Instant): String {
        val day = scheduledAt.atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)
        return "tide_${category}_$day"
    }

    companion object {
        const val CHANNEL_REMINDERS_NORMAL = "reminders_normal"
        const val CHANNEL_REMINDERS_IMPORTANT_SOFT = "reminders_important_soft"
        const val CHANNEL_REMINDERS_IMPORTANT = "reminders_important"
        const val CHANNEL_QUIET = "reminders_quiet"
    }
}

internal data class NotificationPostBehavior(
    val channelId: String,
    val priority: Int,
    val defaults: Int,
    val fullScreenIntent: Boolean
)

internal object NotificationPostPolicy {
    fun resolve(
        priority: ReminderPriority,
        useQuietChannel: Boolean,
        escalationLevel: Int,
        reminderSound: ReminderSound?
    ): NotificationPostBehavior {
        if (useQuietChannel && priority != ReminderPriority.IMPORTANT) {
            return NotificationPostBehavior(
                channelId = TideNotificationManager.CHANNEL_QUIET,
                priority = NotificationCompat.PRIORITY_LOW,
                defaults = 0,
                fullScreenIntent = false
            )
        }
        if (priority != ReminderPriority.IMPORTANT) {
            return NotificationPostBehavior(
                channelId = NotificationSoundChannelPolicy.channelIdFor(
                    TideNotificationManager.CHANNEL_REMINDERS_NORMAL,
                    reminderSound
                ),
                priority = NotificationCompat.PRIORITY_DEFAULT,
                defaults = 0,
                fullScreenIntent = false
            )
        }

        val stage = escalationLevel.coerceAtLeast(0)
        return when {
            stage <= 0 -> NotificationPostBehavior(
                channelId = TideNotificationManager.CHANNEL_REMINDERS_IMPORTANT_SOFT,
                priority = NotificationCompat.PRIORITY_DEFAULT,
                defaults = 0,
                fullScreenIntent = false
            )

            stage == 1 -> NotificationPostBehavior(
                channelId = NotificationSoundChannelPolicy.channelIdFor(
                    TideNotificationManager.CHANNEL_REMINDERS_IMPORTANT,
                    reminderSound
                ),
                priority = NotificationCompat.PRIORITY_HIGH,
                defaults = NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE,
                fullScreenIntent = false
            )

            else -> NotificationPostBehavior(
                channelId = NotificationSoundChannelPolicy.channelIdFor(
                    TideNotificationManager.CHANNEL_REMINDERS_IMPORTANT,
                    reminderSound
                ),
                priority = NotificationCompat.PRIORITY_MAX,
                defaults = NotificationCompat.DEFAULT_ALL,
                fullScreenIntent = true
            )
        }
    }
}

internal object NotificationSoundChannelPolicy {
    fun channelIdFor(baseChannel: String, reminderSound: ReminderSound?): String {
        val normalized = reminderSound ?: ReminderSound.DEFAULT
        return if (normalized == ReminderSound.DEFAULT) {
            baseChannel
        } else {
            "${baseChannel}_${normalized.name.lowercase()}"
        }
    }
}

internal object ReminderSoundPolicy {
    fun resolve(category: String, reminderSound: ReminderSound?): ReminderSound {
        if (reminderSound != null) return reminderSound
        return when (category.trim().lowercase()) {
            "health", "medicine", "medical" -> ReminderSound.BELL
            "work", "office", "career" -> ReminderSound.CHIME
            "urgent", "critical" -> ReminderSound.ALERT
            else -> ReminderSound.DEFAULT
        }
    }

    fun soundUri(@Suppress("UNUSED_PARAMETER") context: Context, reminderSound: ReminderSound?): Uri? {
        return when (reminderSound ?: ReminderSound.DEFAULT) {
            ReminderSound.DEFAULT -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ReminderSound.CHIME -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ReminderSound.BELL -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ReminderSound.ALERT -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        }
    }
}
