package com.smritilens.re_lens.feature.caregiverSetup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.core.caregiver.CaregiverContactManager
import com.smritilens.re_lens.core.caregiver.CaregiverContactSaveResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class CaregiverSetupViewModel @Inject constructor(
    private val contactManager: CaregiverContactManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(CaregiverSetupUiState())
    val uiState: StateFlow<CaregiverSetupUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                val contact = contactManager.load()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        name = contact?.name.orEmpty(),
                        phone = contact?.phone.orEmpty()
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = UNABLE_TO_LOAD_MESSAGE)
                }
            }
        }
    }

    fun onNameChange(value: String) {
        _uiState.update { it.copy(name = value, isSaved = false, errorMessage = null) }
    }

    fun onPhoneChange(value: String) {
        _uiState.update { it.copy(phone = value, isSaved = false, errorMessage = null) }
    }

    fun onSubmit() {
        val state = _uiState.value
        if (state.isSaving) return

        if (!state.isFormValid) {
            _uiState.update { it.copy(isSubmitted = true) }
            return
        }

        _uiState.update { it.copy(isSaving = true, isSubmitted = true) }

        viewModelScope.launch {
            when (val result = contactManager.save(state.name, state.phone)) {
                is CaregiverContactSaveResult.Saved -> _uiState.update {
                    it.copy(
                        isSaving = false,
                        isSaved = true,
                        name = result.contact.name,
                        phone = result.contact.phone.orEmpty(),
                        errorMessage = null
                    )
                }

                CaregiverContactSaveResult.InvalidInput -> _uiState.update {
                    it.copy(isSaving = false, isSubmitted = true)
                }

                CaregiverContactSaveResult.Failed -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = UNABLE_TO_SAVE_MESSAGE)
                }
            }
        }
    }

    private companion object {
        const val UNABLE_TO_LOAD_MESSAGE = "Unable to load caregiver contact."
        const val UNABLE_TO_SAVE_MESSAGE = "Unable to save caregiver contact."
    }
}
