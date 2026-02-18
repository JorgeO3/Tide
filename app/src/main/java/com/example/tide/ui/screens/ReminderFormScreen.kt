package com.example.tide.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.tide.data.entity.AdvancedRecurrenceType
import com.example.tide.data.entity.DayOfWeek
import com.example.tide.data.entity.RecurrenceUnit
import com.example.tide.data.entity.ReminderPriority
import com.example.tide.data.entity.ReminderType
import com.example.tide.data.entity.TimezonePolicy
import com.example.tide.ui.viewmodel.ReminderFormEvent
import com.example.tide.ui.viewmodel.ReminderFormViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderFormScreen(
    navController: NavController,
    mode: String,
    reminderId: String?,
    vm: ReminderFormViewModel = viewModel()
) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    LaunchedEffect(mode, reminderId) {
        vm.initialize(mode = mode, reminderId = reminderId)
    }

    LaunchedEffect(vm) {
        vm.events.collect { event ->
            when (event) {
                is ReminderFormEvent.Message -> snackbarHostState.showSnackbar(event.value)
                is ReminderFormEvent.Saved -> {
                    if (event.isNewReminder &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED &&
                        context is Activity
                    ) {
                        ActivityCompat.requestPermissions(
                            context,
                            arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                            1001
                        )
                    }
                    navController.popBackStack()
                }
            }
        }
    }

    if (showDatePicker) {
        val initialDate = parseDate(state.scheduledDate)
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialDate
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val selectedDate = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            vm.updateScheduledDate(selectedDate.toString())
                        }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val initialTime = parseTime(state.scheduledTime)
        val timePickerState = rememberTimePickerState(
            initialHour = initialTime.hour,
            initialMinute = initialTime.minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select time") },
            text = {
                TimePicker(state = timePickerState)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.updateScheduledTime(
                            String.format(
                                Locale.US,
                                "%02d:%02d",
                                timePickerState.hour,
                                timePickerState.minute
                            )
                        )
                        showTimePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(if (state.isEditMode) "Edit Reminder" else "Create Reminder") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors()
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.isEditMode && !state.reminderId.isNullOrBlank()) {
                item {
                    Text(
                        text = "Editing ID: ${state.reminderId}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = state.title,
                    onValueChange = vm::updateTitle,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Title") },
                    singleLine = true
                )
            }

            item {
                OutlinedTextField(
                    value = state.notes,
                    onValueChange = vm::updateNotes,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Notes") },
                    minLines = 3
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Date and time", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        value = state.scheduledDate,
                        onValueChange = {},
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Date (YYYY-MM-DD)") },
                        singleLine = true,
                        readOnly = true,
                        trailingIcon = {
                            Button(onClick = { showDatePicker = true }) {
                                Text("Pick")
                            }
                        }
                    )
                    OutlinedTextField(
                        value = state.scheduledTime,
                        onValueChange = {},
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Time (HH:MM)") },
                        singleLine = true,
                        readOnly = true,
                        trailingIcon = {
                            Button(onClick = { showTimePicker = true }) {
                                Text("Pick")
                            }
                        }
                    )
                    Text(
                        text = if (state.type == ReminderType.ONE_SHOT) {
                            "One-shot fires on this date/time."
                        } else {
                            "Recurring uses this as first occurrence anchor."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Timezone policy", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = state.timezonePolicy == TimezonePolicy.WALL_CLOCK_LOCAL,
                            onClick = { vm.updateTimezonePolicy(TimezonePolicy.WALL_CLOCK_LOCAL) },
                            label = { Text("Wall clock") }
                        )
                        FilterChip(
                            selected = state.timezonePolicy == TimezonePolicy.ABSOLUTE_INSTANT,
                            onClick = { vm.updateTimezonePolicy(TimezonePolicy.ABSOLUTE_INSTANT) },
                            label = { Text("Absolute instant") }
                        )
                    }
                    Text(
                        text = if (state.timezonePolicy == TimezonePolicy.WALL_CLOCK_LOCAL) {
                            "Keeps local date/time stable when timezone changes."
                        } else {
                            "Keeps the exact instant stable across timezone changes."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Type", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = state.type == ReminderType.ONE_SHOT,
                            onClick = { vm.updateType(ReminderType.ONE_SHOT) },
                            label = { Text("One-shot") }
                        )
                        FilterChip(
                            selected = state.type == ReminderType.RECURRING,
                            onClick = { vm.updateType(ReminderType.RECURRING) },
                            label = { Text("Recurring") }
                        )
                    }
                }
            }

            if (state.type == ReminderType.RECURRING) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Recurrence", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(RecurrenceUnit.entries.toList(), key = { it.name }) { unit ->
                                FilterChip(
                                    selected = state.recurrenceUnit == unit,
                                    onClick = { vm.updateRecurrenceUnit(unit) },
                                    label = { Text(unit.name.lowercase().replaceFirstChar { it.uppercase() }) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = state.recurrenceInterval,
                            onValueChange = vm::updateRecurrenceInterval,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Repeat every N") },
                            singleLine = true
                        )

                        Text("Advanced rule", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = state.advancedRecurrenceType == null,
                                    onClick = { vm.updateAdvancedRecurrenceType(null) },
                                    label = { Text("Standard") }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = state.advancedRecurrenceType == AdvancedRecurrenceType.WEEKDAYS_ONLY,
                                    onClick = { vm.updateAdvancedRecurrenceType(AdvancedRecurrenceType.WEEKDAYS_ONLY) },
                                    label = { Text("Weekdays") }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = state.advancedRecurrenceType == AdvancedRecurrenceType.LAST_DAY_OF_MONTH,
                                    onClick = { vm.updateAdvancedRecurrenceType(AdvancedRecurrenceType.LAST_DAY_OF_MONTH) },
                                    label = { Text("Last day") }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = state.advancedRecurrenceType == AdvancedRecurrenceType.LAST_BUSINESS_DAY,
                                    onClick = { vm.updateAdvancedRecurrenceType(AdvancedRecurrenceType.LAST_BUSINESS_DAY) },
                                    label = { Text("Last business day") }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = state.advancedRecurrenceType == AdvancedRecurrenceType.NTH_WEEKDAY_OF_MONTH,
                                    onClick = { vm.updateAdvancedRecurrenceType(AdvancedRecurrenceType.NTH_WEEKDAY_OF_MONTH) },
                                    label = { Text("Nth weekday") }
                                )
                            }
                        }

                        if (state.advancedRecurrenceType == AdvancedRecurrenceType.NTH_WEEKDAY_OF_MONTH) {
                            Text("Week number", style = MaterialTheme.typography.bodySmall)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items((1..5).toList(), key = { it }) { nth ->
                                    FilterChip(
                                        selected = state.nthWeek == nth,
                                        onClick = { vm.updateNthWeek(nth) },
                                        label = { Text(nth.toString()) }
                                    )
                                }
                            }
                            Text("Weekday", style = MaterialTheme.typography.bodySmall)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(DayOfWeek.entries.toList(), key = { it.name }) { day ->
                                    FilterChip(
                                        selected = state.nthWeekday == day,
                                        onClick = { vm.updateNthWeekday(day) },
                                        label = { Text(dayLabel(day)) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Priority", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(
                            onClick = { vm.updatePriority(ReminderPriority.NORMAL) },
                            label = {
                                Text(if (state.priority == ReminderPriority.NORMAL) "Normal selected" else "Normal")
                            }
                        )
                        AssistChip(
                            onClick = { vm.updatePriority(ReminderPriority.IMPORTANT) },
                            label = {
                                Text(if (state.priority == ReminderPriority.IMPORTANT) "Important selected" else "Important")
                            }
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = state.category,
                    onValueChange = vm::updateCategory,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Category") },
                    singleLine = true
                )
            }

            item {
                Card {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Preview", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Cadence preset in use: ${state.selectedCadenceLabel.ifBlank { "Normal" }}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        state.previewError?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        if (state.nextOccurrencesPreview.isNotEmpty()) {
                            Text("Next occurrences", style = MaterialTheme.typography.labelLarge)
                            state.nextOccurrencesPreview.forEach { value ->
                                Text("- $value", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (state.cadencePreview.isNotEmpty()) {
                            Text("Notifications for first due", style = MaterialTheme.typography.labelLarge)
                            state.cadencePreview.forEach { value ->
                                Text("- $value", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { navController.popBackStack() }) {
                        Text("Cancel")
                    }
                    TextButton(
                        enabled = !state.isSaving,
                        onClick = vm::save
                    ) {
                        Text(
                            if (state.isSaving) "Saving..."
                            else if (state.isEditMode) "Save changes"
                            else "Create"
                        )
                    }
                }
            }
        }
    }
}

private fun parseDate(value: String): LocalDate {
    return runCatching { LocalDate.parse(value, DateTimeFormatter.ISO_LOCAL_DATE) }
        .getOrElse { LocalDate.now() }
}

private fun parseTime(value: String): LocalTime {
    return runCatching { LocalTime.parse(value, REMINDER_FORM_TIME_FORMATTER) }
        .getOrElse { LocalTime.now().withSecond(0).withNano(0) }
}

private fun dayLabel(value: DayOfWeek): String {
    return when (value) {
        DayOfWeek.MONDAY -> "Mon"
        DayOfWeek.TUESDAY -> "Tue"
        DayOfWeek.WEDNESDAY -> "Wed"
        DayOfWeek.THURSDAY -> "Thu"
        DayOfWeek.FRIDAY -> "Fri"
        DayOfWeek.SATURDAY -> "Sat"
        DayOfWeek.SUNDAY -> "Sun"
    }
}

private val REMINDER_FORM_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
