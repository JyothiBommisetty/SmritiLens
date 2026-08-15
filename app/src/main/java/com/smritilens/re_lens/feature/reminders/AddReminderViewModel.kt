package com.smritilens.re_lens.feature.reminders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.core.model.RepeatRule
import com.smritilens.re_lens.core.reminder.ReminderCreateResult
import com.smritilens.re_lens.core.reminder.ReminderCreator
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Drives the "Add reminder" form. All validation and persistence lives in the
 * pure [ReminderCreator]; this ViewModel only forwards typed field edits and
 * maps the typed result onto [AddReminderUiState].
 *
 * The created reminder is picked up by the app-lived
 * [com.smritilens.re_lens.feature.reminderScheduling.ReminderSchedulingCoordinator]
 * from the repository flow, so no alarm-scheduling call is needed here.
 */
@HiltViewModel
class AddReminderViewModel @Inject constructor(
    private val reminderCreator: ReminderCreator
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddReminderUiState())
    val uiState: StateFlow<AddReminderUiState> = _uiState.asStateFlow()

    fun onTitleChange(value: String) {
        _uiState.update {
            it.copy(title = value, saved = false, errorMessage = null)
        }
    }

    fun onDescriptionChange(value: String) {
        _uiState.update {
            it.copy(description = value, saved = false, errorMessage = null)
        }
    }

    fun onDateChange(date: LocalDate) {
        _uiState.update {
            it.copy(date = date, saved = false, errorMessage = null)
        }
    }

    fun onTimeChange(time: LocalTime) {
        _uiState.update {
            it.copy(time = time, saved = false, errorMessage = null)
        }
    }

    fun onRepeatRuleChange(rule: RepeatRule) {
        _uiState.update {
            it.copy(repeatRule = rule, saved = false, errorMessage = null)
        }
    }

    /**
     * Validates and persists the reminder through [ReminderCreator]. Repeated
     * taps are ignored while a write is in flight or after a successful save.
     */
    fun onSubmit() {
        val state = _uiState.value
        if (state.isSaving || state.saved) return
        if (!state.isFormValid) {
            _uiState.update { it.copy(isSubmitted = true) }
            return
        }

        _uiState.update { it.copy(isSubmitted = true, isSaving = true, errorMessage = null) }

        viewModelScope.launch {
            when (
                val result = reminderCreator.create(
                    title = state.title,
                    description = state.description,
                    scheduledTime = state.date.atTime(state.time),
                    repeatRule = state.repeatRule,
                    now = LocalDateTime.now()
                )
            ) {
                is ReminderCreateResult.Created -> _uiState.update {
                    it.copy(
                        title = result.reminder.title,
                        isSaving = false,
                        saved = true,
                        errorMessage = null
                    )
                }

                is ReminderCreateResult.InvalidInput -> when (result.reason) {
                    ReminderCreateResult.InvalidReason.BLANK_TITLE -> _uiState.update {
                        it.copy(isSaving = false, isSubmitted = true, errorMessage = null)
                    }

                    ReminderCreateResult.InvalidReason.PAST_TIME -> _uiState.update {
                        it.copy(
                            isSaving = false,
                            isSubmitted = true,
                            errorMessage = PAST_TIME_MESSAGE
                        )
                    }
                }

                ReminderCreateResult.Failed -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = UNABLE_TO_SAVE_MESSAGE)
                }
            }
        }
    }

    private companion object {
        const val PAST_TIME_MESSAGE = "Choose a date and time in the future."
        const val UNABLE_TO_SAVE_MESSAGE = "Unable to save reminder."
    }
}
