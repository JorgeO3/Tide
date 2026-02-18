package com.example.tide.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.tide.data.entity.ReminderPriority
import com.example.tide.data.entity.ReminderType
import com.example.tide.ui.navigation.TideRoutes
import com.example.tide.ui.viewmodel.ReminderDetailViewModel
import java.time.Instant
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
    val state by vm.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(reminderId) {
        vm.bind(reminderId)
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
                        onClick = { /* Implement delete or archive */ },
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
