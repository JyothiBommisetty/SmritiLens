package com.smritilens.re_lens.feature.reminders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.data.local.entity.ReminderEntity
import com.smritilens.re_lens.domain.repository.ReminderRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class RemindersViewModel @Inject constructor(
    private val reminderRepository: ReminderRepository,
    private val reminderCompletionManager: ReminderCompletionManager,
    private val reminderDeletionManager: ReminderDeletionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow<RemindersUiState>(RemindersUiState.Loading)
    val uiState: StateFlow<RemindersUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                reminderRepository.observeAll().collect { reminders ->
                    _uiState.update { current -> current.withReminders(reminders) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = RemindersUiState.Error(UNABLE_TO_LOAD_MESSAGE)
            }
        }
    }

    /**
     * Marks [reminderId] as completed through [ReminderCompletionManager].
     *
     * Repeated taps are ignored while that reminder's completion write is in
     * flight, so a single reminder cannot be written twice. A failed write
     * keeps the list intact and surfaces only a fixed safe message.
     */
    fun complete(reminderId: String) {
        val current = _uiState.value
        if (current !is RemindersUiState.Ready) return
        if (reminderId in current.completingIds) return

        _uiState.update { state ->
            if (state is RemindersUiState.Ready) {
                state.copy(
                    completingIds = state.completingIds + reminderId,
                    completionError = null
                )
            } else {
                state
            }
        }

        viewModelScope.launch {
            try {
                when (reminderCompletionManager.complete(reminderId)) {
                    ReminderCompletionResult.Completed,
                    ReminderCompletionResult.NotFound,
                    ReminderCompletionResult.NotActive -> clearCompleting(reminderId)

                    ReminderCompletionResult.Failed -> _uiState.update { state ->
                        if (state is RemindersUiState.Ready) {
                            state.copy(
                                completingIds = state.completingIds - reminderId,
                                completionError = UNABLE_TO_COMPLETE_MESSAGE
                            )
                        } else {
                            state
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    private fun clearCompleting(reminderId: String) {
        _uiState.update { state ->
            if (state is RemindersUiState.Ready) {
                state.copy(completingIds = state.completingIds - reminderId)
            } else {
                state
            }
        }
    }

    /**
     * Deletes [reminderId] through [ReminderDeletionManager] after user
     * confirmation (managed by the screen).
     *
     * Repeated taps are ignored while that reminder's delete write is in
     * flight, so a single reminder cannot be deleted twice. A failed write
     * keeps the list intact and surfaces only a fixed safe message; a missing
     * reminder simply clears the busy state because the Room flow has already
     * removed it.
     */
    fun delete(reminderId: String) {
        val current = _uiState.value
        if (current !is RemindersUiState.Ready) return
        if (reminderId in current.deletingIds) return

        _uiState.update { state ->
            if (state is RemindersUiState.Ready) {
                state.copy(
                    deletingIds = state.deletingIds + reminderId,
                    deletionError = null
                )
            } else {
                state
            }
        }

        viewModelScope.launch {
            try {
                when (reminderDeletionManager.delete(reminderId)) {
                    ReminderDeletionResult.Deleted,
                    ReminderDeletionResult.NotFound -> clearDeleting(reminderId)

                    ReminderDeletionResult.Failed -> _uiState.update { state ->
                        if (state is RemindersUiState.Ready) {
                            state.copy(
                                deletingIds = state.deletingIds - reminderId,
                                deletionError = UNABLE_TO_DELETE_MESSAGE
                            )
                        } else {
                            state
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    private fun clearDeleting(reminderId: String) {
        _uiState.update { state ->
            if (state is RemindersUiState.Ready) {
                state.copy(deletingIds = state.deletingIds - reminderId)
            } else {
                state
            }
        }
    }

    private fun RemindersUiState.withReminders(reminders: List<ReminderEntity>): RemindersUiState =
        if (reminders.isEmpty()) {
            RemindersUiState.Empty
        } else {
            val current = this as? RemindersUiState.Ready
            RemindersUiState.Ready(
                reminders = reminders.map(RemindersMapper::toItem),
                completingIds = current?.completingIds.orEmpty(),
                completionError = current?.completionError,
                deletingIds = current?.deletingIds.orEmpty(),
                deletionError = current?.deletionError
            )
        }

    private companion object {
        const val UNABLE_TO_LOAD_MESSAGE = "Unable to load reminders."
        const val UNABLE_TO_COMPLETE_MESSAGE = "Unable to mark reminder as completed."
        const val UNABLE_TO_DELETE_MESSAGE = "Unable to delete reminder."
    }
}
