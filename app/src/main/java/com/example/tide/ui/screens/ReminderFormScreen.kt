package com.example.tide.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
import com.example.tide.R
import com.example.tide.ui.theme.extendedColorScheme
import com.example.tide.ui.theme.spacing
import com.example.tide.data.entity.*
import com.example.tide.ui.viewmodel.ReminderFormEvent
import com.example.tide.ui.viewmodel.ReminderFormViewModel
import com.example.tide.util.LocalAttachmentManager
import kotlinx.coroutines.launch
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
    templateId: String? = null,
    vm: ReminderFormViewModel = viewModel()
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val defaultAttachmentLabel = stringResource(R.string.label_attachments)
    val voicePrompt = stringResource(R.string.voice_prompt_speak_reminder)
    val cameraUnavailableMessage = stringResource(R.string.message_camera_unavailable)
    val audioRecordFailedMessage = stringResource(R.string.message_audio_recording_failed)
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var isRecordingAudio by remember { mutableStateOf(false) }
    val attachmentManager = remember(appContext) { LocalAttachmentManager(appContext) }
    val audioRecorder = remember(appContext) { attachmentManager.createAudioRecorder() }

    fun attachUri(
        uri: Uri?,
        displayNameOverride: String? = null,
        mimeTypeOverride: String? = null,
        sizeBytesOverride: Long? = null,
        persistReadPermission: Boolean = false
    ) {
        if (uri == null) return
        if (persistReadPermission) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
        val metadata = context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                val name = if (nameIndex >= 0) cursor.getString(nameIndex) else null
                val size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else null
                name to size
            } else {
                null
            }
        }
        vm.addAttachment(
            contentUri = uri.toString(),
            displayName = displayNameOverride?.takeIf { it.isNotBlank() }
                ?: metadata?.first
                ?: defaultAttachmentLabel,
            mimeType = mimeTypeOverride ?: context.contentResolver.getType(uri),
            sizeBytes = sizeBytesOverride ?: metadata?.second
        )
    }

    DisposableEffect(audioRecorder) {
        onDispose {
            if (audioRecorder.isRecording()) {
                val discarded = audioRecorder.stopRecording()
                attachmentManager.deleteIfAppManaged(discarded?.contentUri?.toString())
            }
            audioRecorder.release()
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data ?: return@rememberLauncherForActivityResult
        val matches = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        val transcript = matches?.firstOrNull().orEmpty()
        if (transcript.isNotBlank()) {
            vm.applyVoiceTranscript(transcript)
        }
    }
    val documentsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        uris.forEach { uri ->
            attachUri(uri = uri, persistReadPermission = true)
        }
    }
    val photoGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        attachUri(uri = uri, persistReadPermission = true)
    }
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            attachUri(uri = pendingCameraUri)
        } else {
            attachmentManager.deleteIfAppManaged(pendingCameraUri?.toString())
        }
        pendingCameraUri = null
    }
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) return@rememberLauncherForActivityResult
        val started = audioRecorder.startRecording()
        if (started) {
            isRecordingAudio = true
        } else {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(audioRecordFailedMessage)
            }
        }
    }

    LaunchedEffect(mode, reminderId, initialType, templateId) {
        vm.initialize(mode = mode, reminderId = reminderId, initialType = initialType, templateId = templateId)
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
                }) { Text(stringResource(R.string.action_apply)) }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.action_cancel)) } }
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
                }) { Text(stringResource(R.string.action_apply)) }
            },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text(stringResource(R.string.action_cancel)) } },
            title = { Text(stringResource(R.string.label_time)) },
            text = { 
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timePickerState) 
                }
            }
        )
    }

    Scaffold(
        modifier = Modifier.clickable(
            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            indication = null
        ) { focusManager.clearFocus() },
        topBar = {
            FormTopBar(
                title = if (state.isEditMode) stringResource(R.string.screen_reminder_edit_title) else stringResource(R.string.screen_reminder_new_title),
                subtitle = if (state.isEditMode) stringResource(R.string.screen_reminder_edit_subtitle) else stringResource(R.string.screen_reminder_new_subtitle),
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
                ) { focusManager.clearFocus() },
            contentPadding = PaddingValues(MaterialTheme.spacing.screenPadding),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.sectionSpacing)
        ) {
            // BASIC INFO SECTION
            item {
                FormSection(title = stringResource(R.string.label_content)) {
                    OutlinedTextField(
                        value = state.title,
                        onValueChange = vm::updateTitle,
                        label = { Text(stringResource(R.string.label_title)) },
                        placeholder = { Text(stringResource(R.string.placeholder_reminder_title)) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium
                    )
                    OutlinedTextField(
                        value = state.notes,
                        onValueChange = vm::updateNotes,
                        label = { Text(stringResource(R.string.label_notes)) },
                        placeholder = { Text(stringResource(R.string.placeholder_notes)) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        shape = MaterialTheme.shapes.medium
                    )
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                )
                                putExtra(RecognizerIntent.EXTRA_PROMPT, voicePrompt)
                            }
                            runCatching { voiceLauncher.launch(intent) }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(Icons.Rounded.Mic, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(MaterialTheme.spacing.small))
                        Text(stringResource(R.string.action_use_voice))
                    }
                }
            }

            // SCHEDULE SECTION
            item {
                FormSection(title = stringResource(R.string.label_schedule)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
                        Surface(
                            modifier = Modifier.weight(1f).clickable { showDatePicker = true },
                            color = MaterialTheme.extendedColorScheme.surfaceContainerHigh,
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Column(modifier = Modifier.padding(MaterialTheme.spacing.medium)) {
                                Text(stringResource(R.string.label_date), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text(state.scheduledDate, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Surface(
                            modifier = Modifier.weight(1f).clickable { showTimePicker = true },
                            color = MaterialTheme.extendedColorScheme.surfaceContainerHigh,
                            shape = MaterialTheme.shapes.medium
                        ) {
                            val displayTime = remember(state.scheduledTime, state.use24HourFormat) {
                                if (state.scheduledTime.isBlank()) "--:--"
                                else runCatching {
                                    val time = LocalTime.parse(state.scheduledTime)
                                    val pattern = if (state.use24HourFormat) "HH:mm" else "h:mm a"
                                    time.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
                                }.getOrDefault(state.scheduledTime)
                            }
                            Column(modifier = Modifier.padding(MaterialTheme.spacing.medium)) {
                                Text(stringResource(R.string.label_time), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text(displayTime, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                        Text(stringResource(R.string.label_type) + ":", style = MaterialTheme.typography.bodyMedium)
                        FilterChip(
                            selected = state.type == ReminderType.ONE_SHOT,
                            onClick = { vm.updateType(ReminderType.ONE_SHOT) },
                            label = { Text("One-shot") },
                            shape = MaterialTheme.shapes.small
                        )
                        FilterChip(
                            selected = state.type == ReminderType.RECURRING,
                            onClick = { vm.updateType(ReminderType.RECURRING) },
                            label = { Text("Routine") },
                            shape = MaterialTheme.shapes.small
                        )
                    }
                }
            }

            // RECURRENCE SECTION (Dynamic)
            if (state.type == ReminderType.RECURRING) {
                item {
                    FormSection(title = stringResource(R.string.label_routine)) {
                        Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.large)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.large),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.label_repeat_every), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(MaterialTheme.shapes.medium)
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f))
                                ) {
                                    IconButton(
                                        onClick = { 
                                            val current = state.recurrenceInterval.toIntOrNull() ?: 1
                                            if (current > 1) vm.updateRecurrenceInterval((current - 1).toString())
                                        }
                                    ) { Icon(Icons.Rounded.Remove, null, modifier = Modifier.size(20.dp)) }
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
                                    ) { Icon(Icons.Rounded.Add, null, modifier = Modifier.size(20.dp)) }
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small), modifier = Modifier.fillMaxWidth()) {
                                items(RecurrenceUnit.entries) { unit ->
                                    FilterChip(
                                        selected = state.recurrenceUnit == unit,
                                        onClick = { vm.updateRecurrenceUnit(unit) },
                                        label = { Text(unit.name.lowercase().replaceFirstChar { it.uppercase() }, modifier = Modifier.padding(horizontal = 4.dp)) },
                                        shape = MaterialTheme.shapes.medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // EXTRA OPTIONS
            item {
                FormSection(title = stringResource(R.string.label_details)) {
                    OutlinedTextField(
                        value = state.category,
                        onValueChange = vm::updateCategory,
                        label = { Text(stringResource(R.string.label_category)) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        trailingIcon = { Icon(Icons.AutoMirrored.Rounded.Label, null) }
                    )

                    OutlinedTextField(
                        value = state.tagsInput,
                        onValueChange = vm::updateTagsInput,
                        label = { Text(stringResource(R.string.label_tags)) },
                        placeholder = { Text(stringResource(R.string.hint_tags_csv)) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        trailingIcon = { Icon(Icons.AutoMirrored.Rounded.Label, null) }
                    )
                    if (state.tags.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                            items(state.tags, key = { it }) { tag ->
                                SuggestionChip(
                                    onClick = {},
                                    label = { Text("#$tag") },
                                    shape = MaterialTheme.shapes.small
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.label_priority), style = MaterialTheme.typography.bodyLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                            FilterChip(
                                selected = state.priority == ReminderPriority.NORMAL,
                                onClick = { vm.updatePriority(ReminderPriority.NORMAL) },
                                label = { Text("Normal") },
                                shape = MaterialTheme.shapes.small
                            )
                            FilterChip(
                                selected = state.priority == ReminderPriority.IMPORTANT,
                                onClick = { vm.updatePriority(ReminderPriority.IMPORTANT) },
                                label = { Text("High") },
                                shape = MaterialTheme.shapes.small,
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.errorContainer)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(stringResource(R.string.label_sticky), style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = state.isSticky,
                            onCheckedChange = vm::updateSticky
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                        Text(
                            text = stringResource(R.string.label_quick_action),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                            val quickActions = listOf<QuickActionType?>(null) + QuickActionType.entries
                            items(quickActions, key = { it?.name ?: "none" }) { action ->
                                FilterChip(
                                    selected = state.quickActionType == action,
                                    onClick = { vm.updateQuickActionType(action) },
                                    label = {
                                        Text(
                                            when (action) {
                                                null -> stringResource(R.string.quick_action_none)
                                                QuickActionType.URL -> stringResource(R.string.quick_action_url)
                                                QuickActionType.PHONE_DIAL -> stringResource(R.string.quick_action_phone)
                                                QuickActionType.OPEN_APP_PACKAGE -> stringResource(R.string.quick_action_app)
                                                QuickActionType.SET_TIMER -> stringResource(R.string.quick_action_timer)
                                            }
                                        )
                                    },
                                    shape = MaterialTheme.shapes.small
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = state.quickActionType != null) {
                        OutlinedTextField(
                            value = state.quickActionData,
                            onValueChange = vm::updateQuickActionData,
                            label = { Text(stringResource(R.string.label_quick_action_data)) },
                            placeholder = {
                                Text(
                                    when (state.quickActionType) {
                                        QuickActionType.URL -> stringResource(R.string.hint_quick_action_url)
                                        QuickActionType.PHONE_DIAL -> stringResource(R.string.hint_quick_action_phone)
                                        QuickActionType.OPEN_APP_PACKAGE -> stringResource(R.string.hint_quick_action_package)
                                        QuickActionType.SET_TIMER -> stringResource(R.string.hint_quick_action_timer)
                                        null -> ""
                                    }
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                        Text(
                            text = stringResource(R.string.label_sound),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                            items(ReminderSound.entries, key = { it.name }) { sound ->
                                FilterChip(
                                    selected = state.notificationSound == sound,
                                    onClick = { vm.updateNotificationSound(sound) },
                                    label = {
                                        Text(
                                            when (sound) {
                                                ReminderSound.DEFAULT -> stringResource(R.string.sound_default)
                                                ReminderSound.CHIME -> stringResource(R.string.sound_chime)
                                                ReminderSound.BELL -> stringResource(R.string.sound_bell)
                                                ReminderSound.ALERT -> stringResource(R.string.sound_alert)
                                            }
                                        )
                                    },
                                    shape = MaterialTheme.shapes.small
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                        Text(
                            text = stringResource(R.string.label_checklist),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        state.checklistItems.forEachIndexed { index, item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
                            ) {
                                Checkbox(
                                    checked = item.isDone,
                                    onCheckedChange = { vm.toggleChecklistItem(index, it) }
                                )
                                OutlinedTextField(
                                    value = item.title,
                                    onValueChange = { vm.updateChecklistItemTitle(index, it) },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.medium
                                )
                                IconButton(onClick = { vm.removeChecklistItem(index) }) {
                                    Icon(Icons.Rounded.Close, null)
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
                        ) {
                            OutlinedTextField(
                                value = state.checklistInput,
                                onValueChange = vm::updateChecklistInput,
                                label = { Text(stringResource(R.string.hint_checklist_item)) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = MaterialTheme.shapes.medium
                            )
                            TextButton(onClick = vm::addChecklistItem) {
                                Text(stringResource(R.string.action_add_item))
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                        Text(
                            text = stringResource(R.string.label_attachments),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (state.attachments.isEmpty()) {
                            Text(
                                text = stringResource(R.string.label_attachments_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            state.attachments.forEachIndexed { index, attachment ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                                    shape = MaterialTheme.shapes.medium
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(
                                                horizontal = MaterialTheme.spacing.medium,
                                                vertical = MaterialTheme.spacing.small
                                            ),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            attachmentIconForMime(attachment.mimeType),
                                            null,
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.width(MaterialTheme.spacing.small))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = attachment.displayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            attachment.sizeBytes?.let { bytes ->
                                                Text(
                                                    text = formatAttachmentSize(bytes),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                                    data = Uri.parse(attachment.contentUri)
                                                    flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
                                                }
                                                runCatching { context.startActivity(intent) }
                                            }
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, null)
                                        }
                                        IconButton(
                                            onClick = {
                                                if (attachment.id == null) {
                                                    attachmentManager.deleteIfAppManaged(attachment.contentUri)
                                                }
                                                vm.removeAttachment(index)
                                            }
                                        ) {
                                            Icon(Icons.Rounded.Close, null)
                                        }
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
                        ) {
                            OutlinedButton(
                                onClick = { documentsLauncher.launch(arrayOf("*/*")) },
                                modifier = Modifier.weight(1f),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(Icons.Rounded.AttachFile, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(MaterialTheme.spacing.small))
                                Text(stringResource(R.string.action_add_document))
                            }
                            OutlinedButton(
                                onClick = { photoGalleryLauncher.launch(arrayOf("image/*")) },
                                modifier = Modifier.weight(1f),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(Icons.Rounded.Photo, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(MaterialTheme.spacing.small))
                                Text(stringResource(R.string.action_add_photo))
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val uri = attachmentManager.createImageCaptureUri()
                                    pendingCameraUri = uri
                                    if (uri != null) {
                                        cameraLauncher.launch(uri)
                                    } else {
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(cameraUnavailableMessage)
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(Icons.Rounded.PhotoCamera, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(MaterialTheme.spacing.small))
                                Text(stringResource(R.string.action_take_photo))
                            }
                            OutlinedButton(
                                onClick = {
                                    if (isRecordingAudio) {
                                        val note = audioRecorder.stopRecording()
                                        isRecordingAudio = false
                                        if (note != null) {
                                            attachUri(
                                                uri = note.contentUri,
                                                displayNameOverride = note.displayName,
                                                mimeTypeOverride = note.mimeType,
                                                sizeBytesOverride = note.sizeBytes
                                            )
                                        }
                                    } else {
                                        if (ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                        ) {
                                            val started = audioRecorder.startRecording()
                                            if (started) {
                                                isRecordingAudio = true
                                            } else {
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar(audioRecordFailedMessage)
                                                }
                                            }
                                        } else {
                                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(Icons.Rounded.GraphicEq, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(MaterialTheme.spacing.small))
                                Text(
                                    if (isRecordingAudio) {
                                        stringResource(R.string.action_stop_audio_note)
                                    } else {
                                        stringResource(R.string.action_add_audio_note)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // REFINED PREVIEW SECTION (Forecast)
            item {
                FormSection(title = stringResource(R.string.label_preview)) {
                    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.label_strategy), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = CircleShape) {
                                Text(
                                    text = state.selectedCadenceLabel.ifBlank { "Normal" }.uppercase(),
                                    modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.extraSmall),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }

                        if (state.nextOccurrencesPreview.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                                state.nextOccurrencesPreview.take(3).forEachIndexed { index, date ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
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
                    shape = MaterialTheme.shapes.extraLarge,
                    enabled = !state.isSaving && !isRecordingAudio
                ) {
                    if (state.isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Text(
                            text = if (state.isEditMode) stringResource(R.string.action_save_changes) else stringResource(R.string.action_create),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FormTopBar(title: String, subtitle: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(
                start = 12.dp,
                end = MaterialTheme.spacing.screenPadding,
                top = MaterialTheme.spacing.large,
                bottom = MaterialTheme.spacing.small
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
        }
        Spacer(Modifier.width(MaterialTheme.spacing.extraSmall))
        Column {
            Text(text = title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Text(text = subtitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FormSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = MaterialTheme.spacing.extraSmall)
        )
        Surface(
            color = MaterialTheme.extendedColorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(MaterialTheme.spacing.large),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.large),
                content = content
            )
        }
    }
}

private fun formatAttachmentSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    if (bytes < 1024 * 1024) return "${bytes / 1024} KB"
    return String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
}

private fun attachmentIconForMime(mimeType: String?): ImageVector {
    return when {
        mimeType?.startsWith("image/") == true -> Icons.Rounded.Photo
        mimeType?.startsWith("audio/") == true -> Icons.Rounded.GraphicEq
        mimeType?.startsWith("video/") == true -> Icons.Rounded.Videocam
        else -> Icons.Rounded.AttachFile
    }
}
