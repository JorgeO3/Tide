package com.example.tide.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tide.data.dao.CalendarScheduledRow
import com.example.tide.data.repository.TideServiceLocator
import com.example.tide.ui.utils.StableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TideServiceLocator.reminderRepository(application)
    private val settingsRepository = TideServiceLocator.settingsRepository(application)
    private val zoneId = ZoneId.systemDefault()

    private val monthStart = MutableStateFlow(LocalDate.now(zoneId).withDayOfMonth(1))
    private val selectedDay = MutableStateFlow(LocalDate.now(zoneId))
    private val _uiState = MutableStateFlow(CalendarUiState())
    val uiState: StateFlow<CalendarUiState> = _uiState.asStateFlow()

    init {
        val monthItemsFlow = monthStart.flatMapLatest { month ->
            val start = LocalDateTime.of(month, LocalTime.MIN).atZone(zoneId).toInstant()
            val end = LocalDateTime.of(month.plusMonths(1), LocalTime.MIN).atZone(zoneId).toInstant()
            repository.calendarItems(start, end)
        }
        viewModelScope.launch {
            combine(
                monthStart,
                selectedDay,
                settingsRepository.use24HourFormat,
                monthItemsFlow
            ) { month, selected, use24h, items ->
                buildState(month = month, selectedDay = selected, items = items, use24h = use24h)
            }
                .flowOn(Dispatchers.Default)
                .distinctUntilChanged()
                .collect { _uiState.value = it }
        }
    }

    fun goToPreviousMonth() {
        val updated = monthStart.value.minusMonths(1)
        monthStart.value = updated
        selectedDay.value = updated.withDayOfMonth(1)
    }

    fun goToNextMonth() {
        val updated = monthStart.value.plusMonths(1)
        monthStart.value = updated
        selectedDay.value = updated.withDayOfMonth(1)
    }

    fun selectDay(date: LocalDate) {
        selectedDay.value = date
    }

    private fun buildState(
        month: LocalDate,
        selectedDay: LocalDate,
        items: List<CalendarScheduledRow>,
        use24h: Boolean
    ): CalendarUiState {
        val selectedInMonth = if (selectedDay.month == month.month && selectedDay.year == month.year) {
            selectedDay
        } else {
            month.withDayOfMonth(1)
        }
        val countsByDay = items.groupingBy { it.scheduledAt.atZone(zoneId).toLocalDate() }.eachCount()
        val firstGridDay = month.minusDays((month.dayOfWeek.value - 1).toLong())
        val dayCells = (0..41).map { index ->
            val date = firstGridDay.plusDays(index.toLong())
            CalendarDayCell(
                date = date,
                inCurrentMonth = date.month == month.month && date.year == month.year,
                isSelected = date == selectedInMonth,
                eventCount = countsByDay[date] ?: 0
            )
        }
        val formatter = DateTimeFormatter.ofPattern(
            if (use24h) "HH:mm" else "h:mm a",
            Locale.getDefault()
        )
        val selectedItems = items
            .filter { it.scheduledAt.atZone(zoneId).toLocalDate() == selectedInMonth }
            .sortedBy { it.scheduledAt }
            .map { row ->
                CalendarReminderItem(
                    instanceId = row.instanceId,
                    reminderId = row.reminderId,
                    title = row.reminderTitle,
                    category = row.reminderCategory,
                    timeLabel = row.scheduledAt.atZone(zoneId).format(formatter)
                )
            }

        return CalendarUiState(
            monthLabel = month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())),
            selectedDateLabel = selectedInMonth.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())),
            dayCells = StableList(dayCells),
            selectedDayItems = StableList(selectedItems),
            selectedDate = selectedInMonth
        )
    }
}

data class CalendarUiState(
    val monthLabel: String = "",
    val selectedDateLabel: String = "",
    val selectedDate: LocalDate = LocalDate.now(),
    val dayCells: StableList<CalendarDayCell> = StableList(),
    val selectedDayItems: StableList<CalendarReminderItem> = StableList()
)

data class CalendarDayCell(
    val date: LocalDate,
    val inCurrentMonth: Boolean,
    val isSelected: Boolean,
    val eventCount: Int
)

data class CalendarReminderItem(
    val instanceId: String,
    val reminderId: String,
    val title: String,
    val category: String,
    val timeLabel: String
)
