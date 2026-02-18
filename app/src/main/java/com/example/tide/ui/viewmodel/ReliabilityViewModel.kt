package com.example.tide.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import com.example.tide.data.TideDatabase
import com.example.tide.data.entity.InstanceKind
import com.example.tide.data.entity.InstanceStatus
import com.example.tide.data.entity.ReminderEntity
import com.example.tide.data.entity.ReminderPriority
import com.example.tide.data.entity.ReminderType
import com.example.tide.data.entity.ScheduledInstanceEntity
import com.example.tide.data.entity.TimezonePolicy
import com.example.tide.data.repository.ChannelDiagnostic
import com.example.tide.data.repository.TideServiceLocator
import com.example.tide.scheduler.TideNotificationManager
import com.example.tide.scheduler.TideScheduler
import com.example.tide.scheduler.workers.ReconciliationWorker
import kotlinx.coroutines.Dispatchers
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
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

class ReliabilityViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsRepository = TideServiceLocator.settingsRepository(application)
    private val reliabilityRepository = TideServiceLocator.reliabilityRepository(application)
    private val reminderRepository = TideServiceLocator.reminderRepository(application)
    private val database = TideDatabase.getInstance(application)
    private val scheduler = TideScheduler(application)
    private val notificationManager = TideNotificationManager(application)

    private val _uiState = MutableStateFlow(ReliabilityUiState())
    val uiState: StateFlow<ReliabilityUiState> = _uiState.asStateFlow()
    private val diagnosticsState = MutableStateFlow(ReliabilityDiagnosticsState())

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            val baseState = combine(
                settingsRepository.canScheduleExactAlarms,
                settingsRepository.notificationsEnabled,
                settingsRepository.wasForceStopped,
                settingsRepository.lastAuditRun,
                reminderRepository.upcomingScheduled(500)
            ) { exact, notifications, forceStopped, lastAudit, upcoming ->
                ReliabilityBaseState(
                    canScheduleExactAlarms = exact,
                    notificationsEnabled = notifications,
                    wasForceStopped = forceStopped,
                    lastAuditText = if (lastAudit == 0L) "Never" else {
                        Instant.ofEpochMilli(lastAudit)
                            .atZone(ZoneId.systemDefault())
                            .format(AUDIT_FORMATTER)
                    },
                    upcomingCount = upcoming.size
                )
            }

            baseState.combine(diagnosticsState) { base, diagnostics ->
                ReliabilityUiState(
                    canScheduleExactAlarms = base.canScheduleExactAlarms,
                    notificationsEnabled = base.notificationsEnabled,
                    wasForceStopped = base.wasForceStopped,
                    isIgnoringBatteryOptimizations = diagnostics.isIgnoringBatteryOptimizations,
                    channelDiagnostics = diagnostics.channels,
                    lastAuditText = base.lastAuditText,
                    upcomingCount = base.upcomingCount
                )
            }
                .flowOn(Dispatchers.Default)
                .distinctUntilChanged()
                .collect { state ->
                    _uiState.value = state
                }
        }
    }

    fun refreshStatus() {
        viewModelScope.launch {
            reliabilityRepository.refreshPersistentReliabilityState()
            refreshDiagnostics()
        }
    }

    private suspend fun refreshDiagnostics() = withContext(Dispatchers.IO) {
        diagnosticsState.value = ReliabilityDiagnosticsState(
            channels = reliabilityRepository.getNotificationChannelDiagnostics(),
            isIgnoringBatteryOptimizations = reliabilityRepository.isIgnoringBatteryOptimizations()
        )
    }

    fun sendTestNotification() {
        val posted = notificationManager.showNotification(
            instanceId = "test-instance-${System.currentTimeMillis()}",
            reminderId = "test-reminder",
            title = "Tide Test Notification",
            content = "If you can see this, notifications are working.",
            priority = ReminderPriority.NORMAL,
            category = "Debug",
            scheduledAt = Instant.now()
        )
        viewModelScope.launch {
            _messages.emit(if (posted) "Test notification sent" else "Notification blocked by system settings")
        }
    }

    fun scheduleTestAlarm() {
        viewModelScope.launch {
            val reminderId = "test-reminder"
            val now = Instant.now()
            database.reminderDao().insert(
                ReminderEntity(
                    id = reminderId,
                    title = "Tide test reminder",
                    notes = "Autogenerated by reliability screen",
                    type = ReminderType.ONE_SHOT,
                    enabled = true,
                    archived = false,
                    category = "Debug",
                    priority = ReminderPriority.NORMAL,
                    createdAt = now,
                    updatedAt = now,
                    timezonePolicy = TimezonePolicy.WALL_CLOCK_LOCAL
                )
            )
            val instance = ScheduledInstanceEntity(
                instanceId = UUID.randomUUID().toString(),
                reminderId = reminderId,
                scheduledAt = Instant.now().plusSeconds(120),
                kind = InstanceKind.DUE,
                status = InstanceStatus.SCHEDULED
            )
            database.scheduledInstanceDao().insert(instance)
            val alarmMap = scheduler.scheduleAlarm(instance)
            database.alarmMapDao().insert(alarmMap)
            _messages.emit("Test alarm scheduled in 2 minutes")
        }
    }

    fun reconcileNow() {
        WorkManager.getInstance(getApplication()).enqueueUniqueWork(
            "tide_manual_reconcile",
            ExistingWorkPolicy.REPLACE,
            ReconciliationWorker.createRequest()
        )
        viewModelScope.launch { _messages.emit("Reconciliation started") }
    }

    companion object {
        private val AUDIT_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    }
}

data class ReliabilityUiState(
    val canScheduleExactAlarms: Boolean = false,
    val notificationsEnabled: Boolean = false,
    val wasForceStopped: Boolean = false,
    val isIgnoringBatteryOptimizations: Boolean = true,
    val channelDiagnostics: List<ChannelDiagnostic> = emptyList(),
    val lastAuditText: String = "Never",
    val upcomingCount: Int = 0
)

private data class ReliabilityDiagnosticsState(
    val channels: List<ChannelDiagnostic> = emptyList(),
    val isIgnoringBatteryOptimizations: Boolean = true
)

private data class ReliabilityBaseState(
    val canScheduleExactAlarms: Boolean,
    val notificationsEnabled: Boolean,
    val wasForceStopped: Boolean,
    val lastAuditText: String,
    val upcomingCount: Int
)
