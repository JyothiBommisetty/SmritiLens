package com.smritilens.re_lens.feature.conversation.session

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.core.conversation.ConversationArtifact
import com.smritilens.re_lens.core.memory.builder.MemoryBuildMetadata
import com.smritilens.re_lens.core.memory.pipeline.ConversationMemoryPipeline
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
 * The controller's [ConversationController.artifacts] are collected for the
 * lifetime of this ViewModel: each completed conversation is pushed through the
 * [ConversationMemoryProcessor] into a persisted memory, with the outcome
 * surfaced as a one-shot snackbar message. The artifact flow is
 * `replay = 0`, so an artifact emitted after this collector is cancelled
 * cannot be recovered by this UI consumer, and an in-flight pipeline operation
 * is cancelled when the ViewModel is cleared — background durable processing is
 * future work.
 */
@HiltViewModel
class ConversationCaptureViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val controller: ConversationController,
    private val pipeline: ConversationMemoryPipeline,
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

    private val memoryProcessor = ConversationMemoryProcessor(pipeline)

    init {
        refreshState()
        viewModelScope.launch {
            controller.state.collect { refreshState() }
        }
        viewModelScope.launch {
            controller.artifacts.collect { artifact -> saveMemory(artifact) }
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

    /**
     * Persists [artifact] through the pipeline and surfaces the outcome as a
     * one-shot message. The in-flight pipeline call is cancelled with this
     * ViewModel's scope; [processingMemory] is always reset.
     */
    private suspend fun saveMemory(artifact: ConversationArtifact) {
        _processingMemory.value = true
        _memoryMessage.value = SAVING_MEMORY_MESSAGE
        try {
            _memoryMessage.value = if (personId == null) {
                memoryProcessor.process(artifact)
            } else {
                memoryProcessor.process(artifact, MemoryBuildMetadata(personId = personId))
            }
        } finally {
            _processingMemory.value = false
        }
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
