package com.smritilens.re_lens.feature.conversation.session

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.core.memory.builder.MemoryBuildMetadata
import com.smritilens.re_lens.feature.conversation.durability.ConversationArtifactDurabilityCoordinator
import com.smritilens.re_lens.feature.conversation.durability.ConversationMemoryStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Drives the conversation capture screen. Permission plus the session's
 * [ConversationState] fold into a [ConversationCaptureState]; the controller's
 * live transcript, elapsed duration and error message pass straight through.
 *
 * The controller's state is the single source of truth for transitions, so
 * pause/resume/stop triggered from anywhere (including a recognition failure)
 * stay in sync with the UI.
 *
 * Memory persistence is **decoupled from this ViewModel's lifetime**: the
 * controller submits every finalized [com.smritilens.re_lens.core.conversation.ConversationArtifact]
 * to the app-lived [ConversationArtifactDurabilityCoordinator], which stages it
 * durably before processing. This screen only *observes* the coordinator's
 * status side channel and renders the existing `"Saving memory..."` /
 * `"Memory saved"` / stage-safe failure snackbars; clearing this ViewModel can
 * never cancel or discard an accepted artifact.
 */
@HiltViewModel
class ConversationCaptureViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val controller: ConversationController,
    private val durability: ConversationArtifactDurabilityCoordinator,
    @param:ApplicationContext private val context: Context
) : ViewModel() {

    private val personId: String? = savedStateHandle[KEY_PERSON_ID]

    private val _uiState = MutableStateFlow<ConversationCaptureState>(
        ConversationCaptureState.PermissionRequired
    )
    val uiState: StateFlow<ConversationCaptureState> = _uiState.asStateFlow()

    private val _memoryMessage = MutableStateFlow<String?>(null)
    val memoryMessage: StateFlow<String?> = _memoryMessage.asStateFlow()

    private val _processingMemory = MutableStateFlow(false)
    val processingMemory: StateFlow<Boolean> = _processingMemory.asStateFlow()

    val elapsedMillis: StateFlow<Long> = controller.elapsedMillis

    val liveTranscript: StateFlow<String> = controller.liveTranscript

    val errorMessage: StateFlow<String?> = controller.errorMessage

    init {
        controller.setPendingMemoryMetadata(MemoryBuildMetadata(personId = personId))
        refreshState()
        viewModelScope.launch {
            controller.state.collect { refreshState() }
        }
        viewModelScope.launch {
            durability.status.collect { status ->
                when (status) {
                    ConversationMemoryStatus.Idle ->
                        _processingMemory.value = false

                    ConversationMemoryStatus.Processing -> {
                        _processingMemory.value = true
                        _memoryMessage.value = SAVING_MEMORY_MESSAGE
                    }

                    is ConversationMemoryStatus.Saved -> {
                        _processingMemory.value = false
                        _memoryMessage.value = status.message
                    }

                    is ConversationMemoryStatus.Failed -> {
                        _processingMemory.value = false
                        _memoryMessage.value = status.message
                    }
                }
            }
        }
    }

    /** Recomputes the UI state after the runtime-permission response. */
    fun onPermissionResult(granted: Boolean) {
        refreshState()
    }

    /** Starts a new conversation session. */
    fun startSession() {
        if (!hasMicrophonePermission()) {
            refreshState()
            return
        }
        controller.start()
    }

    /** Pauses the active session. */
    fun pauseSession() {
        controller.pause()
    }

    /** Resumes the paused session. */
    fun resumeSession() {
        controller.resume()
    }

    /** Ends the session and releases the microphone. */
    fun stopSession() {
        controller.stop()
    }

    /** Clears the last user-facing error message. */
    fun clearError() {
        controller.clearError()
    }

    /** Clears the last user-facing memory-processing message. */
    fun clearMemoryMessage() {
        _memoryMessage.value = null
    }

    private fun refreshState() {
        _uiState.value = when {
            !hasMicrophonePermission() -> ConversationCaptureState.PermissionRequired
            controller.state.value == ConversationState.RECORDING -> ConversationCaptureState.Recording
            controller.state.value == ConversationState.PAUSED -> ConversationCaptureState.Paused
            controller.state.value == ConversationState.STOPPED -> ConversationCaptureState.Stopped
            else -> ConversationCaptureState.Ready
        }
    }

    private fun hasMicrophonePermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    override fun onCleared() {
        controller.stop()
    }

    private companion object {
        const val SAVING_MEMORY_MESSAGE = "Saving memory..."
        const val KEY_PERSON_ID = "personId"
    }
}
