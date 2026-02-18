package com.example.tide.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.tide.data.entity.*
import com.example.tide.ui.viewmodel.ReminderFormEvent
import com.example.tide.ui.viewmodel.ReminderFormViewModel
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderFormScreen(
    navController: NavController,
    mode: String,
    reminderId: String?,
    initialType: String? = null,
    vm: ReminderFormViewModel = viewModel()
) {
    val context = LocalContext.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    LaunchedEffect(mode, reminderId, initialType) {
        vm.initialize(mode = mode, reminderId = reminderId, initialType = initialType)
    }

    LaunchedEffect(vm) {
        vm.events.collect { event ->
            when (event) {
                is ReminderFormEvent.Message -> snackbarHostState.showSnackbar(event.value)
                is ReminderFormEvent.Saved -> {
                    if (event.isNewReminder && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
                        context is Activity
                    ) {
                        ActivityCompat.requestPermissions(context, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
                    }
                    navController.popBackStack()
                }
            }
        }
    }

    // Dialogs
    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.parse(state.scheduledDate)
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let {
                        val date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        vm.updateScheduledDate(date.toString())
                    }
                    showDatePicker = false
                }) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = datePickerState) }
    }

    if (showTimePicker) {
        val time = LocalTime.parse(state.scheduledTime)
        val timePickerState = rememberTimePickerState(
            initialHour = time.hour, 
            initialMinute = time.minute, 
            is24Hour = state.use24HourFormat
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    vm.updateScheduledTime(String.format(Locale.US, "%02d:%02d", timePickerState.hour, timePickerState.minute))
                    showTimePicker = false
                }) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("Cancel") } },
            title = { Text("Select Time") },
            text = { TimePicker(state = timePickerState) }
        )
    }

    Scaffold(
        modifier = Modifier.clickable(
            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            indication = null
        ) { focusManager.clearFocus() }, // Clear focus when clicking empty Scaffold area
        topBar = {
            FormTopBar(
                title = if (state.isEditMode) "Edit Reminder" else "New Reminder",
                subtitle = if (state.isEditMode) "Update your existing task" else "Create a new tide in your life",
                onBack = { navController.popBackStack() }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null
                ) { focusManager.clearFocus() }, // Clear focus when clicking empty list area
            contentPadding = PaddingValues(24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // BASIC INFO SECTION
            item {
                FormSection(title = "General") {
                    OutlinedTextField(
                        value = state.title,
                        onValueChange = vm::updateTitle,
                        label = { Text("What needs to be done?") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = state.notes,
                        onValueChange = vm::updateNotes,
                        label = { Text("Add some notes (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // SCHEDULE SECTION
            item {
                FormSection(title = "Schedule") {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(
                            modifier = Modifier.weight(1f).clickable { showDatePicker = true },
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Date", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text(state.scheduledDate, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            }
                        }
                        Surface(
                            modifier = Modifier.weight(1f).clickable { showTimePicker = true },
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            val displayTime = remember(state.scheduledTime, state.use24HourFormat) {
                                if (state.scheduledTime.isBlank()) "--:--"
                                else runCatching {
                                    val time = LocalTime.parse(state.scheduledTime)
                                    val pattern = if (state.use24HourFormat) "HH:mm" else "h:mm a"
                                    time.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
                                }.getOrDefault(state.scheduledTime)
                            }
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Time", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text(displayTime, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Type:", style = MaterialTheme.typography.bodyMedium)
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

            // RECURRENCE SECTION (Dynamic)
            if (state.type == ReminderType.RECURRING) {
                item {
                    FormSection(title = "Routine Configuration") {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Repeat every", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                ) {
                                    IconButton(
                                        onClick = { 
                                            val current = state.recurrenceInterval.toIntOrNull() ?: 1
                                            if (current > 1) vm.updateRecurrenceInterval((current - 1).toString())
                                        }
                                    ) { Icon(Icons.Default.Remove, null, modifier = Modifier.size(20.dp)) }
                                    OutlinedTextField(
                                        value = state.recurrenceInterval,
                                        onValueChange = { if (it.all { ch -> ch.isDigit() }) vm.updateRecurrenceInterval(it) },
                                        modifier = Modifier.width(64.dp),
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center, fontWeight = FontWeight.Bold),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent)
                                    )
                                    IconButton(
                                        onClick = { 
                                            val current = state.recurrenceInterval.toIntOrNull() ?: 1
                                            vm.updateRecurrenceInterval((current + 1).toString())
                                        }
                                    ) { Icon(Icons.Default.Add, null, modifier = Modifier.size(20.dp)) }
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                items(RecurrenceUnit.entries) { unit ->
                                    FilterChip(
                                        selected = state.recurrenceUnit == unit,
                                        onClick = { vm.updateRecurrenceUnit(unit) },
                                        label = { Text(unit.name.lowercase().capitalize(), modifier = Modifier.padding(horizontal = 4.dp)) },
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // EXTRA OPTIONS
            item {
                FormSection(title = "Details") {
                    OutlinedTextField(
                        value = state.category,
                        onValueChange = vm::updateCategory,
                        label = { Text("Category") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        trailingIcon = { Icon(Icons.AutoMirrored.Filled.Label, null) }
                    )
                    
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Priority", style = MaterialTheme.typography.bodyLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = state.priority == ReminderPriority.NORMAL,
                                onClick = { vm.updatePriority(ReminderPriority.NORMAL) },
                                label = { Text("Normal") }
                            )
                            FilterChip(
                                selected = state.priority == ReminderPriority.IMPORTANT,
                                onClick = { vm.updatePriority(ReminderPriority.IMPORTANT) },
                                label = { Text("High") },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.errorContainer)
                            )
                        }
                    }
                }
            }

            // REFINED PREVIEW SECTION (Forecast)
            item {
                FormSection(title = "Forecast Preview") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Cadence Strategy", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = CircleShape) {
                                Text(
                                    text = state.selectedCadenceLabel.ifBlank { "Normal" }.uppercase(),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }

                        if (state.nextOccurrencesPreview.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                state.nextOccurrencesPreview.take(3).forEachIndexed { index, date ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Box(
                                            modifier = Modifier.size(8.dp).background(if (index == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                        )
                                        Text(
                                            text = date,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (index == 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = if (index == 0) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        } else {
                            Text("No occurrences projected yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // SAVE BUTTON
            item {
                Button(
                    onClick = vm::save,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    enabled = !state.isSaving
                ) {
                    if (state.isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Text(if (state.isEditMode) "Update Reminder" else "Create Reminder", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun FormTopBar(title: String, subtitle: String, onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 12.dp, end = 24.dp, top = 16.dp, bottom = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Spacer(Modifier.width(4.dp))
            Column {
                Text(text = title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                Text(text = subtitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun FormSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text = title.uppercase(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
        }
    }
}

private fun String.capitalize() = this.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }