package com.example.tide.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.tide.ui.navigation.TideRoutes
import com.example.tide.ui.viewmodel.OneShotViewModel
import com.example.tide.ui.viewmodel.RecurringViewModel
import com.example.tide.ui.viewmodel.OneShotFilter

private enum class RemindersTab(val title: String) {
    TASKS("Tasks"),
    ROUTINES("Routines")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersScreen(
    navController: NavController,
    oneShotVm: OneShotViewModel = viewModel(),
    recurringVm: RecurringViewModel = viewModel()
) {
    val oneShotState by oneShotVm.uiState.collectAsStateWithLifecycle()
    val recurringState by recurringVm.uiState.collectAsStateWithLifecycle()
    
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by remember { mutableStateOf(RemindersTab.TASKS) }

    LaunchedEffect(oneShotVm) {
        oneShotVm.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        topBar = {
            RemindersTopBar()
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            SecondaryTabRow(
                selectedTabIndex = selectedTab.ordinal,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.primary,
                divider = {}
            ) {
                RemindersTab.entries.forEach { tab ->
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        text = {
                            Text(
                                text = tab.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (selectedTab == tab) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 100.dp, top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (selectedTab) {
                    RemindersTab.TASKS -> {
                        item {
                            TaskFilters(
                                selected = oneShotState.selectedFilter,
                                onSelect = oneShotVm::setFilter
                            )
                        }

                        if (oneShotState.reminders.isEmpty()) {
                            item { EmptyState("No tasks for this filter") }
                        }

                        items(oneShotState.reminders, key = { "task_${it.id}" }) { item ->
                            UnifiedReminderCard(
                                title = item.title,
                                subtitle = item.dueText,
                                category = "Task",
                                icon = Icons.AutoMirrored.Filled.Assignment,
                                onClick = { navController.navigate(TideRoutes.reminderDetail(item.id)) },
                                onAction = { oneShotVm.deleteReminder(item.id, item.title) },
                                actionIcon = Icons.Default.DeleteOutline
                            )
                        }
                    }

                    RemindersTab.ROUTINES -> {
                        if (recurringState.sections.isEmpty()) {
                            item { EmptyState("No active routines yet") }
                        }

                        recurringState.sections.forEach { section ->
                            item { SectionLabel(section.category) }
                            items(section.reminders, key = { "routine_${it.id}" }) { item ->
                                UnifiedReminderCard(
                                    title = item.title,
                                    subtitle = item.nextOccurrenceText,
                                    category = item.cadenceBadge,
                                    icon = Icons.Default.Cached,
                                    onClick = { navController.navigate(TideRoutes.reminderDetail(item.id)) },
                                    onAction = { recurringVm.deleteReminder(item.id, item.title) },
                                    actionIcon = Icons.Default.DeleteOutline
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RemindersTopBar() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp)
    ) {
        Text(
            text = "Reminders",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Manage your tasks and routines",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
private fun TaskFilters(selected: OneShotFilter, onSelect: (OneShotFilter) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OneShotFilter.entries.forEach { filter ->
            FilterChip(
                selected = selected == filter,
                onClick = { onSelect(filter) },
                label = { Text(filter.name.lowercase().replaceFirstChar { it.uppercase() }) },
                shape = RoundedCornerShape(12.dp)
            )
        }
    }
}

@Composable
private fun UnifiedReminderCard(
    title: String,
    subtitle: String,
    category: String,
    icon: ImageVector,
    onClick: () -> Unit,
    onAction: () -> Unit,
    actionIcon: ImageVector
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clickable { onClick() },
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = category.uppercase(),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            IconButton(onClick = onAction) {
                Icon(actionIcon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun EmptyState(message: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Default.Inbox, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.surfaceVariant)
        Text(message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
