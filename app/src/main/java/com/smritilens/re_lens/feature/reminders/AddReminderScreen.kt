package com.smritilens.re_lens.feature.reminders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.smritilens.re_lens.core.model.RepeatRule
import com.smritilens.re_lens.core.ui.components.AppScaffold
import com.smritilens.re_lens.core.ui.components.PrimaryButton
import com.smritilens.re_lens.core.ui.components.SecondaryButton
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.ui.theme.cardBody
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")

private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a")

private val RepeatRule.displayName: String
    get() = when (this) {
        RepeatRule.ONCE -> "Once"
        RepeatRule.DAILY -> "Daily"
        RepeatRule.WEEKLY -> "Weekly"
        RepeatRule.MONTHLY -> "Monthly"
    }

@Composable
fun AddReminderScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: AddReminderViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }

    AppScaffold(title = "Add Reminder", onBack = onBack) {
        when {
            uiState.saved -> SavedContent(uiState = uiState, onSaved = onSaved)

            else -> AddReminderForm(
                uiState = uiState,
                onTitleChange = viewModel::onTitleChange,
                onDescriptionChange = viewModel::onDescriptionChange,
                onDateClick = { showDatePicker = true },
                onTimeClick = { showTimePicker = true },
                onRepeatRuleChange = viewModel::onRepeatRuleChange,
                onSubmit = viewModel::onSubmit,
                onBack = onBack
            )
        }
    }

    if (showDatePicker) {
        AddReminderDatePicker(
            initialDate = uiState.date,
            onDateSelected = viewModel::onDateChange,
            onDismiss = { showDatePicker = false }
        )
    }

    if (showTimePicker) {
        AddReminderTimePicker(
            initialTime = uiState.time,
            onTimeSelected = viewModel::onTimeChange,
            onDismiss = { showTimePicker = false }
        )
    }
}

@Composable
private fun AddReminderForm(
    uiState: AddReminderUiState,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onDateClick: () -> Unit,
    onTimeClick: () -> Unit,
    onRepeatRuleChange: (RepeatRule) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.MD),
        verticalArrangement = Arrangement.spacedBy(Spacing.LG)
    ) {
        Text(
            text = "SmritiLens shows a notification at the chosen time. Reminders are stored only on this device.",
            style = MaterialTheme.typography.cardBody(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = uiState.title,
            onValueChange = onTitleChange,
            label = { Text(text = "Reminder") },
            isError = uiState.titleError,
            supportingText = {
                if (uiState.titleError) Text(text = "Reminder is required.")
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = uiState.description,
            onValueChange = onDescriptionChange,
            label = { Text(text = "Notes (optional)") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.MD)
        ) {
            OutlinedButton(
                onClick = onDateClick,
                modifier = Modifier.weight(1f)
            ) {
                Text(text = "Date: ${uiState.date.format(dateFormatter)}")
            }
            OutlinedButton(
                onClick = onTimeClick,
                modifier = Modifier.weight(1f)
            ) {
                Text(text = "Time: ${uiState.time.format(timeFormatter)}")
            }
        }
        RepeatRuleSelector(
            selected = uiState.repeatRule,
            onRepeatRuleChange = onRepeatRuleChange
        )
        uiState.errorMessage?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.cardBody(),
                color = MaterialTheme.colorScheme.error
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.MD)
        ) {
            SecondaryButton(
                text = "Cancel",
                onClick = onBack,
                enabled = !uiState.isSaving,
                modifier = Modifier.weight(1f)
            )
            PrimaryButton(
                text = if (uiState.isSaving) "Saving…" else "Save",
                onClick = onSubmit,
                enabled = !uiState.isSaving,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepeatRuleSelector(
    selected: RepeatRule,
    onRepeatRuleChange: (RepeatRule) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.SM)) {
        Text(
            text = "Repeat",
            style = MaterialTheme.typography.cardBody(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.SM),
            verticalArrangement = Arrangement.spacedBy(Spacing.SM)
        ) {
            RepeatRule.entries.forEach { rule ->
                FilterChip(
                    selected = rule == selected,
                    onClick = { onRepeatRuleChange(rule) },
                    label = { Text(text = rule.displayName) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddReminderDatePicker(
    initialDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialDate
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let { millis ->
                        onDateSelected(
                            Instant.ofEpochMilli(millis)
                                .atZone(ZoneId.systemDefault())
                                .toLocalDate()
                        )
                    }
                    onDismiss()
                }
            ) {
                Text(text = "OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Cancel")
            }
        }
    ) {
        DatePicker(state = state)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddReminderTimePicker(
    initialTime: LocalTime,
    onTimeSelected: (LocalTime) -> Unit,
    onDismiss: () -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = initialTime.hour,
        initialMinute = initialTime.minute,
        is24Hour = false
    )
    TimePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    onTimeSelected(LocalTime.of(state.hour, state.minute))
                    onDismiss()
                }
            ) {
                Text(text = "OK")
            }
        },
        title = {
            Text(
                text = "Time",
                style = MaterialTheme.typography.titleMedium
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Cancel")
            }
        }
    ) {
        TimePicker(state = state)
    }
}

@Composable
private fun SavedContent(
    uiState: AddReminderUiState,
    onSaved: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.MD),
        verticalArrangement = Arrangement.spacedBy(Spacing.LG)
    ) {
        Text(
            text = "Reminder saved.",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = buildString {
                append(uiState.title)
                append("\n")
                append(uiState.date.format(dateFormatter))
                append(" at ")
                append(uiState.time.format(timeFormatter))
                append(" · ")
                append(uiState.repeatRule.displayName)
            },
            style = MaterialTheme.typography.cardBody(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(Spacing.SM))
        PrimaryButton(
            text = "Done",
            onClick = onSaved,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
