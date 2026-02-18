package com.example.tide.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import com.example.tide.data.entity.ReminderType
import com.example.tide.data.repository.TideServiceLocator
import com.example.tide.scheduler.workers.NotificationActionWorker
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import java.time.Duration
import java.time.Instant

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TideServiceLocator.reminderRepository(application)
    private val settingsRepository = TideServiceLocator.settingsRepository(application)
    private val reliabilityRepository = TideServiceLocator.reliabilityRepository(application)
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()
    private val reliabilityDiagnostics = MutableStateFlow(ReliabilityDiagnostics())

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        refreshReliabilityDiagnostics()

        viewModelScope.launch {
            val contentFlow = combine(
                repository.allReminders(),
                repository.upcomingScheduled(limit = 200),
                settingsRepository.canScheduleExactAlarms,
                settingsRepository.notificationsEnabled,
                settingsRepository.wasForceStopped
            ) { reminders, upcoming, canScheduleExact, notificationsEnabled, wasForceStopped ->
                val reminderMap = reminders.associateBy { it.id }
                val nextUp = buildList(capacity = 5) {
                    for (instance in upcoming) {
                        val reminder = reminderMap[instance.reminderId] ?: continue
                        add(
                            HomeNextUpItem(
                                instanceId = instance.instanceId,
                                reminderId = reminder.id,
                                title = reminder.title,
                                dueText = formatRelativeTime(instance.scheduledAt)
                            )
                        )
                        if (size == 5) break
                    }
                }
                val recurringReminderIds = HashSet<String>(8)
                val weekly = buildList(capacity = 5) {
                    for (instance in upcoming) {
                        val reminder = reminderMap[instance.reminderId] ?: continue
                        if (reminder.type != ReminderType.RECURRING) continue
                        if (!recurringReminderIds.add(reminder.id)) continue
                        add(
                            HomeWeeklyItem(
                                reminderId = reminder.id,
                                nextInstanceId = instance.instanceId,
                                title = reminder.title,
                                scheduleText = formatWeeklyTime(instance.scheduledAt)
                            )
                        )
                        if (size == 5) break
                    }
                }

                HomeContentState(
                    nextUp = nextUp,
                    weekly = weekly,
                    canScheduleExact = canScheduleExact,
                    notificationsEnabled = notificationsEnabled,
                    wasForceStopped = wasForceStopped
                )
            }

            contentFlow
                .combine(reliabilityDiagnostics) { content, diagnostics ->
                    val reliabilityIssues = buildList {
                        if (!content.notificationsEnabled) add("Notifications are disabled")
                        if (diagnostics.channelsMutedCount > 0) {
                            add("${diagnostics.channelsMutedCount} reminder channel(s) are muted")
                        }
                        if (!content.canScheduleExact) add("Exact alarms unavailable (fallback mode)")
                        if (diagnostics.batteryOptimized) add("Battery optimization may delay reminders")
                        if (content.wasForceStopped) add("Recent force-stop detected")
                    }

                    HomeUiState(
                        nextUp = content.nextUp,
                        weekly = content.weekly,
                        reliabilityBanner = reliabilityIssues
                            .takeIf { it.isNotEmpty() }
                            ?.let {
                                HomeReliabilityBanner(
                                    title = "Reliability attention needed",
                                    message = it.joinToString(" • ")
                                )
                            }
                    )
                }
                .flowOn(Dispatchers.Default)
                .distinctUntilChanged()
                .collect { state ->
                _uiState.value = state
            }
        }
    }

    private fun refreshReliabilityDiagnostics() {
        viewModelScope.launch(Dispatchers.IO) {
            val channelsMutedCount = reliabilityRepository
                .getNotificationChannelDiagnostics()
                .count { !it.enabled }
            val batteryOptimized = !reliabilityRepository.isIgnoringBatteryOptimizations()
            reliabilityDiagnostics.value = ReliabilityDiagnostics(
                channelsMutedCount = channelsMutedCount,
                batteryOptimized = batteryOptimized
            )
        }
    }

    fun markDone(instanceId: String, reminderId: String, title: String) {
        enqueueNotificationAction(instanceId, reminderId, "DONE")
        viewModelScope.launch { _messages.emit("$title marked as done") }
    }

    fun snooze(instanceId: String, reminderId: String, title: String) {
        enqueueNotificationAction(instanceId, reminderId, "SNOOZE")
        viewModelScope.launch { _messages.emit("$title snoozed") }
    }

    fun skipThisWeek(instanceId: String, reminderId: String, title: String) {
        enqueueNotificationAction(instanceId, reminderId, "DONE")
        viewModelScope.launch { _messages.emit("$title skipped this week") }
    }

    private fun enqueueNotificationAction(instanceId: String, reminderId: String, action: String) {
        WorkManager.getInstance(getApplication()).enqueue(
            NotificationActionWorker.createRequest(
                instanceId = instanceId,
                reminderId = reminderId,
                action = action
            )
        )
    }
}

data class HomeUiState(
    val nextUp: List<HomeNextUpItem> = emptyList(),
    val weekly: List<HomeWeeklyItem> = emptyList(),
    val reliabilityBanner: HomeReliabilityBanner? = null
)

data class HomeReliabilityBanner(
    val title: String,
    val message: String
)

data class HomeNextUpItem(
    val instanceId: String,
    val reminderId: String,
    val title: String,
    val dueText: String
)

data class HomeWeeklyItem(
    val reminderId: String,
    val nextInstanceId: String,
    val title: String,
    val scheduleText: String
)

private data class HomeContentState(
    val nextUp: List<HomeNextUpItem>,
    val weekly: List<HomeWeeklyItem>,
    val canScheduleExact: Boolean,
    val notificationsEnabled: Boolean,
    val wasForceStopped: Boolean
)

private data class ReliabilityDiagnostics(
    val channelsMutedCount: Int = 0,
    val batteryOptimized: Boolean = false
)

private fun formatRelativeTime(scheduledAt: Instant): String {
    val now = Instant.now()
    val minutes = Duration.between(now, scheduledAt).toMinutes()
    return when {
        minutes <= 0 -> "Due now"
        minutes < 60 -> "In ${minutes}m"
        minutes < 24 * 60 -> "In ${minutes / 60}h"
        else -> "In ${minutes / (24 * 60)}d"
    }
}

private fun formatWeeklyTime(scheduledAt: Instant): String {
    val now = Instant.now()
    val days = Duration.between(now, scheduledAt).toDays()
    return when {
        days <= 0 -> "Today"
        days == 1L -> "Tomorrow"
        else -> "In $days days"
    }
}
