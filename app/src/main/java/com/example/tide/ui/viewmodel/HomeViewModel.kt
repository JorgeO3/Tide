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

import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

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
                repository.upcomingScheduled(limit = 20),
                settingsRepository.canScheduleExactAlarms,
                settingsRepository.notificationsEnabled,
                settingsRepository.wasForceStopped
            ) { reminders, upcoming, canScheduleExact, notificationsEnabled, wasForceStopped ->
                val reminderMap = reminders.associateBy { it.id }
                val nextUp = buildList {
                    for (instance in upcoming) {
                        val reminder = reminderMap[instance.reminderId] ?: continue
                        add(
                            HomeNextUpItem(
                                instanceId = instance.instanceId,
                                reminderId = reminder.id,
                                title = reminder.title,
                                dueText = formatRelativeTime(instance.scheduledAt),
                                category = reminder.category,
                                day = formatDay(instance.scheduledAt),
                                month = formatMonth(instance.scheduledAt)
                            )
                        )
                    }
                }
                
                // For the weekly list, we take items that are not in the top 3 (which go to carousel)
                // or just format them differently. The design shows "Up Next" as a list.
                
                HomeContentState(
                    nextUp = nextUp,
                    canScheduleExact = canScheduleExact,
                    notificationsEnabled = notificationsEnabled,
                    wasForceStopped = wasForceStopped
                )
            }

            contentFlow
                .combine(reliabilityDiagnostics) { content, diagnostics ->
                    val reliabilityIssues = buildList {
                        if (!content.notificationsEnabled) add("Notifications disabled")
                        if (diagnostics.channelsMutedCount > 0) {
                            add("${diagnostics.channelsMutedCount} channels muted")
                        }
                        if (!content.canScheduleExact) add("Exact alarms fallback")
                        if (diagnostics.batteryOptimized) add("Battery optimized")
                        if (content.wasForceStopped) add("Force-stop detected")
                    }

                    HomeUiState(
                        nextUp = content.nextUp,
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
    val dueText: String,
    val category: String,
    val day: String,
    val month: String
)

private data class HomeContentState(
    val nextUp: List<HomeNextUpItem>,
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
    val duration = Duration.between(now, scheduledAt)
    val minutes = duration.toMinutes()
    return when {
        minutes <= 0 -> "Due now"
        minutes < 60 -> "${minutes}m left"
        minutes < 24 * 60 -> "${minutes / 60}h left"
        else -> "${minutes / (24 * 60)}d left"
    }
}

private val dayFormatter = DateTimeFormatter.ofPattern("dd").withZone(ZoneId.systemDefault())
private val monthFormatter = DateTimeFormatter.ofPattern("MMM").withZone(ZoneId.systemDefault())

private fun formatDay(scheduledAt: Instant): String = dayFormatter.format(scheduledAt)
private fun formatMonth(scheduledAt: Instant): String = monthFormatter.format(scheduledAt).uppercase()
