package com.smritilens.re_lens.feature.emergency

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.domain.repository.PairConfigRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class EmergencyViewModel @Inject constructor(
    private val pairConfigRepository: PairConfigRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<EmergencyUiState>(EmergencyUiState.Loading)
    val uiState: StateFlow<EmergencyUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                pairConfigRepository.observeLatest().collect { config ->
                    _uiState.value = EmergencyUiState.Ready(
                        contact = EmergencyContactMapper.toContact(config)
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = EmergencyUiState.Error(UNAVAILABLE_MESSAGE)
            }
        }
    }

    private companion object {
        const val UNAVAILABLE_MESSAGE = "Emergency information is unavailable."
    }
}
