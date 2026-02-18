package com.example.tide.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.tide.R
import com.example.tide.ui.navigation.TideRoutes
import com.example.tide.ui.viewmodel.RecurringReminderItem
import com.example.tide.ui.viewmodel.RecurringViewModel
import com.example.tide.ui.theme.spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringScreen(
    navController: NavController,
    vm: RecurringViewModel = viewModel()
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(vm) {
        vm.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.title_recurring)) }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (state.sections.isEmpty()) {
                item { 
                    Text(
                        "No recurring reminders yet", 
                        modifier = Modifier.padding(horizontal = MaterialTheme.spacing.screenPadding),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ) 
                }
            }

            state.sections.forEach { section ->
                item(contentType = "recurring_section_header") {
                    Text(
                        text = section.category.uppercase(),
                        modifier = Modifier.padding(horizontal = MaterialTheme.spacing.screenPadding, vertical = MaterialTheme.spacing.large),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                items(
                    items = section.reminders,
                    key = { "rec_${it.id}" },
                    contentType = { "recurring_item" }
                ) { reminder ->
                    RecurringReminderRow(
                        reminder = reminder,
                        onEdit = {
                            navController.navigate(
                                TideRoutes.reminderForm(
                                    mode = "edit",
                                    reminderId = reminder.id
                                )
                            )
                        },
                        onDelete = {
                            vm.deleteReminder(reminder.id, reminder.title)
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = MaterialTheme.spacing.screenPadding))
                }
            }
        }
    }
}

@Composable
private fun RecurringReminderRow(
    reminder: RecurringReminderItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember(reminder.id) { mutableStateOf(false) }

    ListItem(
        overlineContent = {
            Text(
                reminder.cadenceBadge,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
        },
        headlineContent = { 
            Text(
                reminder.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            ) 
        },
        supportingContent = {
            androidx.compose.foundation.layout.Column {
                Text(
                    reminder.nextOccurrenceText,
                    style = MaterialTheme.typography.bodySmall
                )
                reminder.notes?.takeIf { it.isNotBlank() }?.let { note ->
                    Text(
                        note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }
        },
        trailingContent = {
            Box(contentAlignment = Alignment.Center) {
                IconButton(onClick = { expanded = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Options")
                }
                if (expanded) {
                    DropdownMenu(
                        expanded = true,
                        onDismissRequest = { expanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit") },
                            onClick = {
                                expanded = false
                                onEdit()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete") },
                            onClick = {
                                expanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }
        }
    )
}
