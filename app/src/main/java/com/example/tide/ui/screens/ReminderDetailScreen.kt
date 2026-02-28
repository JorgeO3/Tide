package com.example.tide.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.tide.R
import com.example.tide.ui.theme.extendedColorScheme
import com.example.tide.ui.theme.spacing
import com.example.tide.data.entity.InstanceStatus
import com.example.tide.data.entity.QuickActionType
import com.example.tide.data.entity.ReminderSound
import com.example.tide.data.entity.ReminderType
import com.example.tide.ui.navigation.TideRoutes
import com.example.tide.ui.viewmodel.ReminderDetailViewModel
import com.example.tide.util.TagCodec
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderDetailScreen(
    navController: NavController,
    reminderId: String,
    vm: ReminderDetailViewModel = viewModel()
) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var checklistInput by remember { mutableStateOf("") }
    var showDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(reminderId) {
        vm.bind(reminderId)
    }
    LaunchedEffect(vm) {
        vm.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    val reminder = state.reminder
    if (reminder == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val use24h = state.use24HourFormat
    val zoneId = remember { ZoneId.systemDefault() }
    val formatter = remember(use24h) {
        val pattern = if (use24h) "EEE, MMM d yyyy HH:mm" else "EEE, MMM d yyyy h:mm a"
        DateTimeFormatter.ofPattern(pattern, Locale.getDefault())
    }

    Scaffold(
        topBar = {
            DetailTopBar(
                title = reminder.title,
                subtitle = "${reminder.category.uppercase()} • ${reminder.priority}",
                onBack = { navController.popBackStack() }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(MaterialTheme.spacing.screenPadding),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.sectionSpacing)
        ) {
            // HERO CARD: NEXT DUE
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.extraLarge
                ) {
                    Column(
                        modifier = Modifier.padding(MaterialTheme.spacing.extraLarge).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
                    ) {
                        Icon(Icons.Rounded.Event, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(32.dp))
                        Text(stringResource(R.string.label_preview), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                        Text(
                            text = reminder.dueAt?.atZone(zoneId)?.format(formatter) ?: "Not scheduled",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }

            // DETAILS SECTION
            item {
                DetailSection(title = stringResource(R.string.label_details)) {
                    DetailRow(icon = Icons.AutoMirrored.Rounded.Notes, label = stringResource(R.string.label_notes), value = reminder.notes ?: "No additional notes")
                    DetailRow(
                        icon = if (reminder.type == ReminderType.RECURRING) Icons.Rounded.Repeat else Icons.Rounded.Notifications,
                        label = stringResource(R.string.label_type),
                        value = if (reminder.type == ReminderType.RECURRING) "Recurring Routine" else "One-shot Task"
                    )
                    state.schedule?.let {
                        DetailRow(
                            icon = Icons.Rounded.Update,
                            label = "Frequency",
                            value = "Every ${it.recurrenceRule.interval} ${it.recurrenceRule.unit.name.lowercase()}"
                        )
                    }
                    DetailRow(
                        icon = Icons.Rounded.PushPin,
                        label = stringResource(R.string.label_sticky),
                        value = if (reminder.isSticky) "Enabled" else "Disabled"
                    )
                    DetailRow(
                        icon = Icons.Rounded.NotificationsActive,
                        label = stringResource(R.string.label_sound),
                        value = when (reminder.notificationSound ?: ReminderSound.DEFAULT) {
                            ReminderSound.DEFAULT -> stringResource(R.string.sound_default)
                            ReminderSound.CHIME -> stringResource(R.string.sound_chime)
                            ReminderSound.BELL -> stringResource(R.string.sound_bell)
                            ReminderSound.ALERT -> stringResource(R.string.sound_alert)
                        }
                    )
                    val quickActionLabel = when (reminder.quickActionType) {
                        QuickActionType.URL -> stringResource(R.string.quick_action_url)
                        QuickActionType.PHONE_DIAL -> stringResource(R.string.quick_action_phone)
                        QuickActionType.OPEN_APP_PACKAGE -> stringResource(R.string.quick_action_app)
                        QuickActionType.SET_TIMER -> stringResource(R.string.quick_action_timer)
                        null -> stringResource(R.string.quick_action_none)
                    }
                    DetailRow(
                        icon = Icons.Rounded.Bolt,
                        label = stringResource(R.string.label_quick_action),
                        value = if (reminder.quickActionData.isNullOrBlank()) quickActionLabel else "$quickActionLabel • ${reminder.quickActionData}"
                    )
                    val tags = TagCodec.deserialize(reminder.tags)
                    if (tags.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                            Text(
                                text = stringResource(R.string.label_tags),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                                tags.take(4).forEach { tag ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                        shape = MaterialTheme.shapes.extraSmall
                                    ) {
                                        Text(
                                            text = "#$tag",
                                            modifier = Modifier.padding(horizontal = MaterialTheme.spacing.small, vertical = MaterialTheme.spacing.tiny),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // CHECKLIST SECTION
            item {
                DetailSection(title = stringResource(R.string.label_checklist)) {
                    if (state.checklistItems.isEmpty()) {
                        Text(
                            text = "No checklist items yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    state.checklistItems.forEach { item ->
                        val rowScale by androidx.compose.animation.core.animateFloatAsState(
                            targetValue = if (item.isDone) 0.985f else 1f,
                            label = "checklistRowScale"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    scaleX = rowScale
                                    scaleY = rowScale
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
                        ) {
                            Checkbox(
                                checked = item.isDone,
                                onCheckedChange = { vm.toggleChecklistItem(item.id, it) }
                            )
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                                color = if (item.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                            )
                            IconButton(onClick = { vm.deleteChecklistItem(item.id) }) {
                                Icon(Icons.Rounded.Close, null)
                            }
                        }
                        AnimatedVisibility(
                            visible = item.isDone,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Text(
                                text = stringResource(R.string.status_completed),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
                    ) {
                        OutlinedTextField(
                            value = checklistInput,
                            onValueChange = { checklistInput = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            label = { Text(stringResource(R.string.hint_checklist_item)) },
                            shape = MaterialTheme.shapes.medium
                        )
                        TextButton(
                            onClick = {
                                vm.addChecklistItem(checklistInput)
                                checklistInput = ""
                            }
                        ) {
                            Text(stringResource(R.string.action_add_item))
                        }
                    }
                }
            }

            item {
                DetailSection(title = stringResource(R.string.label_attachments)) {
                    if (state.attachments.isEmpty()) {
                        Text(
                            text = stringResource(R.string.label_attachments_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        state.attachments.forEach { attachment ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(MaterialTheme.spacing.medium),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        attachmentIcon(attachment.mimeType),
                                        null,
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
                                        Text(
                                            text = attachment.mimeType ?: stringResource(R.string.label_attachments),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val openIntent = Intent(Intent.ACTION_VIEW).apply {
                                                data = Uri.parse(attachment.contentUri)
                                                flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
                                            }
                                            runCatching { context.startActivity(openIntent) }
                                        }
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null)
                                    }
                                    IconButton(onClick = { vm.deleteAttachment(attachment.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, null)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // INSTANCES SECTION
            item {
                DetailSection(title = stringResource(R.string.label_history)) {
                    if (state.instances.isEmpty()) {
                        Text(stringResource(R.string.empty_history), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        state.instances.take(5).forEach { instance ->
                            TimelineItem(
                                time = instance.scheduledAt.atZone(zoneId).format(formatter),
                                status = instance.status,
                                kind = instance.kind.name
                            )
                        }
                    }
                }
            }

            // ACTIONS
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
                    Button(
                        onClick = { navController.navigate(TideRoutes.reminderForm("edit", reminder.id)) },
                        modifier = Modifier.weight(1f).height(56.dp),
                        shape = MaterialTheme.shapes.large,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
                    ) {
                        Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(MaterialTheme.spacing.small))
                        Text(stringResource(R.string.action_edit))
                    }
                    
                    OutlinedButton(
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier.height(56.dp),
                        shape = MaterialTheme.shapes.large,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Rounded.Delete, null)
                    }
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.action_delete_reminder)) },
            text = { Text(stringResource(R.string.confirm_delete_reminder)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        vm.deleteReminder {
                            navController.popBackStack()
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.action_remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun DetailTopBar(title: String, subtitle: String, onBack: () -> Unit) {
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
            Text(text = title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text = subtitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DetailSection(title: String, content: @Composable ColumnScope.() -> Unit) {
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

@Composable
private fun DetailRow(icon: ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.large)) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun TimelineItem(time: String, status: InstanceStatus, kind: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)
    ) {
        Box(modifier = Modifier.size(8.dp).background(if (status == InstanceStatus.SCHEDULED) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape))
        Column(modifier = Modifier.weight(1f)) {
            Text(time, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            Text(kind, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Surface(
            color = when(status) {
                InstanceStatus.DONE -> MaterialTheme.colorScheme.primaryContainer
                InstanceStatus.SCHEDULED -> MaterialTheme.colorScheme.secondaryContainer
                else -> MaterialTheme.colorScheme.surfaceVariant
            },
            shape = MaterialTheme.shapes.extraSmall
        ) {
            Text(
                text = status.name,
                modifier = Modifier.padding(horizontal = MaterialTheme.spacing.small, vertical = MaterialTheme.spacing.tiny),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun attachmentIcon(mimeType: String?): ImageVector {
    return when {
        mimeType?.startsWith("image/") == true -> Icons.Rounded.Photo
        mimeType?.startsWith("audio/") == true -> Icons.Rounded.GraphicEq
        mimeType?.startsWith("video/") == true -> Icons.Rounded.Videocam
        else -> Icons.Rounded.AttachFile
    }
}
