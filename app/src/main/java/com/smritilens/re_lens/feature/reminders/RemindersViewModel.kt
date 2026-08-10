package com.smritilens.re_lens.feature.reminders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.domain.repository.ReminderRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class RemindersViewModel @Inject constructor(
    private val reminderRepository: ReminderRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<RemindersUiState>(RemindersUiState.Loading)
    val uiState: StateFlow<RemindersUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                reminderRepository.observeAll().collect { reminders ->
                    _uiState.value = if (reminders.isEmpty()) {
                        RemindersUiState.Empty
                    } else {
                        RemindersUiState.Ready(reminders.map(RemindersMapper::toItem))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = RemindersUiState.Error(UNABLE_TO_LOAD_MESSAGE)
            }
        }
    }

    private companion object {
        const val UNABLE_TO_LOAD_MESSAGE = "Unable to load reminders."
    }
}
