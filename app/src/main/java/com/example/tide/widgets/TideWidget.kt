package com.example.tide.widgets

import android.content.Context
import android.content.Intent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.work.WorkManager
import com.example.tide.MainActivity
import com.example.tide.R
import com.example.tide.data.TideDatabase
import com.example.tide.data.dao.UpcomingScheduledReminderRow
import com.example.tide.data.entity.ReminderPriority
import com.example.tide.scheduler.workers.NotificationActionWorker
import com.example.tide.settings.AppSettings
import com.example.tide.settings.dataStore
import com.example.tide.ui.navigation.TideRoutes
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.Instant
import java.util.Locale

private val INSTANCE_ID_KEY = ActionParameters.Key<String>("instance_id")
private val REMINDER_ID_KEY = ActionParameters.Key<String>("reminder_id")

class TideWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val database = TideDatabase.getInstance(context)
        val upcoming = database.scheduledInstanceDao().getUpcomingScheduledWithReminderTitleSync(30)
        val appSettings = AppSettings(context.dataStore)
        val globalConfig = TideWidgetConfig(
            maxItems = appSettings.widgetMaxItems.first(),
            showDoneAction = appSettings.widgetShowDoneAction.first(),
            showSnoozeAction = appSettings.widgetShowSnoozeAction.first(),
            title = "",
            categoryFilter = "",
            importantOnly = false,
            showRelativeTime = true
        )
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val config = TideWidgetPreferences.read(
            context = context,
            appWidgetId = appWidgetId,
            fallback = globalConfig
        )

        provideContent {
            val size = LocalSize.current
            val maxItemsBySize = if (size.width >= 220.dp) config.maxItems else (config.maxItems - 1).coerceAtLeast(1)
            val maxItems = maxItemsBySize.coerceIn(1, 8)
            val filteredItems = applyWidgetFilters(upcoming = upcoming, config = config)
            val visibleItems = filteredItems.take(maxItems)
            val openAppAction = actionStartActivity(Intent(context, MainActivity::class.java))

            Column(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.Vertical.Top
            ) {
                Text(
                    text = config.title.ifBlank { "Tide" },
                    style = TextStyle(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                )

                if (visibleItems.isEmpty()) {
                    Text(
                        text = context.getString(R.string.widget_empty),
                        style = TextStyle(fontSize = 13.sp)
                    )
                }

                visibleItems.forEach { item ->
                    val openReminderAction = actionStartActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            android.net.Uri.parse(TideRoutes.reminderDeepLink(item.reminderId)),
                            context,
                            MainActivity::class.java
                        )
                    )
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalAlignment = Alignment.Horizontal.Start,
                        verticalAlignment = Alignment.Vertical.CenterVertically
                    ) {
                        val itemLabel = if (config.showRelativeTime) {
                            "${item.reminderTitle} · ${formatRelative(item.scheduledAt)}"
                        } else {
                            item.reminderTitle
                        }
                        Text(
                            text = itemLabel,
                            modifier = GlanceModifier.clickable(openReminderAction),
                            style = TextStyle(fontSize = 13.sp)
                        )
                        if (config.showDoneAction) {
                            Text(
                                text = context.getString(R.string.widget_mark_done),
                                modifier = GlanceModifier
                                    .padding(start = 8.dp)
                                    .clickable(
                                        actionRunCallback<WidgetDoneAction>(
                                            actionParametersOf(
                                                INSTANCE_ID_KEY to item.instanceId,
                                                REMINDER_ID_KEY to item.reminderId
                                            )
                                        )
                                    ),
                                style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            )
                        }
                        if (config.showSnoozeAction) {
                            Text(
                                text = context.getString(R.string.widget_snooze),
                                modifier = GlanceModifier
                                    .padding(start = 8.dp)
                                    .clickable(
                                        actionRunCallback<WidgetSnoozeAction>(
                                            actionParametersOf(
                                                INSTANCE_ID_KEY to item.instanceId,
                                                REMINDER_ID_KEY to item.reminderId
                                            )
                                        )
                                    ),
                                style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            )
                        }
                    }
                }

                Text(
                    text = "+ Add Reminder",
                    modifier = GlanceModifier
                        .padding(top = 12.dp)
                        .clickable(openAppAction),
                    style = TextStyle(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        }
    }
}

internal fun applyWidgetFilters(
    upcoming: List<UpcomingScheduledReminderRow>,
    config: TideWidgetConfig
): List<UpcomingScheduledReminderRow> {
    val normalizedCategoryFilter = config.categoryFilter.trim().lowercase(Locale.getDefault())
    return upcoming.filter { item ->
        val matchesCategory = normalizedCategoryFilter.isBlank() ||
            item.reminderCategory.lowercase(Locale.getDefault()).contains(normalizedCategoryFilter)
        val matchesPriority = !config.importantOnly || item.reminderPriority == ReminderPriority.IMPORTANT
        matchesCategory && matchesPriority
    }
}

class WidgetDoneAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val instanceId = parameters[INSTANCE_ID_KEY] ?: return
        val reminderId = parameters[REMINDER_ID_KEY] ?: return
        WorkManager.getInstance(context).enqueue(
            NotificationActionWorker.createRequest(
                instanceId = instanceId,
                reminderId = reminderId,
                action = "DONE"
            )
        )
        TideWidget().updateAll(context)
    }
}

class WidgetSnoozeAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val instanceId = parameters[INSTANCE_ID_KEY] ?: return
        val reminderId = parameters[REMINDER_ID_KEY] ?: return
        WorkManager.getInstance(context).enqueue(
            NotificationActionWorker.createRequest(
                instanceId = instanceId,
                reminderId = reminderId,
                action = "SNOOZE"
            )
        )
        TideWidget().updateAll(context)
    }
}

private fun formatRelative(instant: Instant): String {
    val now = Instant.now()
    val minutes = Duration.between(now, instant).toMinutes()
    return when {
        minutes <= 0 -> "now"
        minutes < 60 -> "in ${minutes}m"
        minutes < 24 * 60 -> "in ${minutes / 60}h"
        else -> "in ${minutes / (24 * 60)}d"
    }
}
