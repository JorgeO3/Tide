package com.example.tide.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.tide.data.entity.ReminderType
import com.example.tide.ui.viewmodel.TemplateFormEvent
import com.example.tide.ui.viewmodel.TemplateFormViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplateFormScreen(
    navController: NavController,
    templateId: String? = null,
    vm: TemplateFormViewModel = viewModel()
) {
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(templateId) {
        vm.initialize(templateId)
    }

    LaunchedEffect(vm) {
        vm.events.collect { event ->
            when (event) {
                is TemplateFormEvent.Message -> snackbarHostState.showSnackbar(event.value)
                is TemplateFormEvent.Saved -> navController.popBackStack()
            }
        }
    }

    Scaffold(
        modifier = Modifier.clickable(
            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            indication = null
        ) { focusManager.clearFocus() },
        topBar = {
            FormTopBar(
                title = if (state.isEditMode) "Edit Blueprint" else "New Blueprint",
                subtitle = if (state.isEditMode) "Refine your reminder pattern" else "Define a reusable reminder pattern",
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
            contentPadding = PaddingValues(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // GENERAL INFORMATION
            item {
                FormSection(title = "Identification") {
                    OutlinedTextField(
                        value = state.name,
                        onValueChange = vm::updateName,
                        label = { Text("How should we call this blueprint?") },
                        placeholder = { Text("e.g. Daily Medication") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // REMINDER BLUEPRINT
            item {
                FormSection(title = "Reminder Content") {
                    OutlinedTextField(
                        value = state.title,
                        onValueChange = vm::updateTitle,
                        label = { Text("Default reminder title") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = state.notes,
                        onValueChange = vm::updateNotes,
                        label = { Text("Default notes (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // CATEGORIZATION
            item {
                FormSection(title = "Categorization") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Default Type", style = MaterialTheme.typography.bodyLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = state.type == ReminderType.ONE_SHOT,
                                onClick = { vm.updateType(ReminderType.ONE_SHOT) },
                                label = { Text("One-shot") }
                            )
                            FilterChip(
                                selected = state.type == ReminderType.RECURRING,
                                onClick = { vm.updateType(ReminderType.RECURRING) },
                                label = { Text("Routine") }
                            )
                        }
                    }
                    
                    OutlinedTextField(
                        value = state.category,
                        onValueChange = vm::updateCategory,
                        label = { Text("Category") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        trailingIcon = { Icon(Icons.AutoMirrored.Filled.Label, null) }
                    )
                }
            }

            // ACTION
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
                        Text(if (state.isEditMode) "Save Changes" else "Create Blueprint", style = MaterialTheme.typography.titleMedium)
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