package com.example.tide.widgets

import android.content.Context
import android.content.Intent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.action.clickable
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.tide.MainActivity
import com.example.tide.data.TideDatabase
import com.example.tide.R
import java.time.Duration
import java.time.Instant

class TideWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val database = TideDatabase.getInstance(context)
        val remindersById = database.reminderDao().getAllRemindersSync().associateBy { it.id }
        val upcomingReminders = database.scheduledInstanceDao().getUpcomingScheduledSync(3)
            .mapNotNull { instance ->
                val reminder = remindersById[instance.reminderId] ?: return@mapNotNull null
                "${reminder.title} - ${formatRelative(instance.scheduledAt)}"
            }
        val openAppAction = actionStartActivity(Intent(context, MainActivity::class.java))

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalAlignment = androidx.glance.layout.Alignment.Vertical.Top
            ) {
                Text(
                    text = "Tide Reminders",
                    style = TextStyle(
                        color = ColorProvider(R.color.purple_500),
                        fontSize = 20.sp
                    )
                )

                if (upcomingReminders.isEmpty()) {
                    Text(text = "No upcoming reminders")
                }

                upcomingReminders.forEach { reminder ->
                    Text(text = reminder)
                }

                Text(
                    text = "+ Add Reminder",
                    modifier = GlanceModifier.clickable(openAppAction),
                    style = TextStyle(
                        color = ColorProvider(R.color.purple_500)
                    )
                )
            }
        }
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
