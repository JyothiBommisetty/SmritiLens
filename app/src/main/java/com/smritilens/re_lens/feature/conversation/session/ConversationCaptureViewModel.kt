package com.smritilens.re_lens.feature.conversation.session

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
 */
@HiltViewModel
class ConversationCaptureViewModel @Inject constructor(
    private val controller: ConversationController,
    @param:ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow<ConversationCaptureState>(
        ConversationCaptureState.PermissionRequired
    )
    val uiState: StateFlow<ConversationCaptureState> = _uiState.asStateFlow()

    val elapsedMillis: StateFlow<Long> = controller.elapsedMillis

    val liveTranscript: StateFlow<String> = controller.liveTranscript

    val errorMessage: StateFlow<String?> = controller.errorMessage

    init {
        refreshState()
        viewModelScope.launch {
            controller.state.collect { refreshState() }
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
}
