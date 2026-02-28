package com.example.tide.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tide.data.entity.EventType
import com.example.tide.data.repository.TideServiceLocator
import com.example.tide.ui.utils.StableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class HabitsDashboardViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TideServiceLocator.reminderRepository(application)
    private val zoneId = ZoneId.systemDefault()

    private val _uiState = MutableStateFlow(HabitsDashboardUiState())
    val uiState: StateFlow<HabitsDashboardUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                repository.allReminders(),
                repository.recentEvents(5_000)
            ) { reminders, events ->
                val now = Instant.now()
                val sevenDaysAgo = now.minusSeconds(7L * 24L * 60L * 60L)
                val events7d = events.filter { !it.timestamp.isBefore(sevenDaysAgo) }
                val doneEvents = events.filter { it.eventType == EventType.DONE }
                val done7d = events7d.count { it.eventType == EventType.DONE }
                val posted7d = events7d.count { it.eventType == EventType.NOTIF_POSTED }
                val snooze7d = events7d.count { it.eventType == EventType.SNOOZE }

                HabitsDashboardUiState(
                    totalActiveReminders = reminders.count { !it.archived },
                    doneLast7Days = done7d,
                    postedLast7Days = posted7d,
                    snoozedLast7Days = snooze7d,
                    completionRate = if (posted7d <= 0) 0f else done7d.toFloat() / posted7d.toFloat(),
                    currentStreakDays = computeDoneStreak(doneEvents.map {
                        it.timestamp.atZone(zoneId).toLocalDate()
                    }),
                    weeklyDoneSeries = StableList(buildWeeklySeries(doneEvents))
                )
            }
                .flowOn(Dispatchers.Default)
                .distinctUntilChanged()
                .collect { _uiState.value = it }
        }
    }

    private fun buildWeeklySeries(doneEvents: List<com.example.tide.data.entity.EventLogEntity>): List<DailyDonePoint> {
        val today = LocalDate.now(zoneId)
        val doneByDay = doneEvents
            .groupingBy { it.timestamp.atZone(zoneId).toLocalDate() }
            .eachCount()
        return (6 downTo 0).map { offset ->
            val day = today.minusDays(offset.toLong())
            DailyDonePoint(
                dayLabel = day.dayOfWeek.name.take(3),
                totalDone = doneByDay[day] ?: 0
            )
        }
    }

    private fun computeDoneStreak(doneDays: List<LocalDate>): Int {
        if (doneDays.isEmpty()) return 0
        val normalized = doneDays.toSet()
        var streak = 0
        var cursor = LocalDate.now(zoneId)
        while (cursor in normalized) {
            streak += 1
            cursor = cursor.minusDays(1)
        }
        return streak
    }
}

data class HabitsDashboardUiState(
    val totalActiveReminders: Int = 0,
    val doneLast7Days: Int = 0,
    val postedLast7Days: Int = 0,
    val snoozedLast7Days: Int = 0,
    val completionRate: Float = 0f,
    val currentStreakDays: Int = 0,
    val weeklyDoneSeries: StableList<DailyDonePoint> = StableList()
)

data class DailyDonePoint(
    val dayLabel: String,
    val totalDone: Int
)
