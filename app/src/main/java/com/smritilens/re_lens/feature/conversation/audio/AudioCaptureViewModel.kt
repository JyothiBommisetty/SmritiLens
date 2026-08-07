package com.smritilens.re_lens.feature.conversation.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Drives the audio capture screen. Permission and the recorder's operational
 * status are folded into an [AudioCaptureState]; a monotonic elapsed-time
 * ticker backs the duration readout. The recorder status stream is the single
 * source of truth for transitions, so pause/resume/stop triggered from
 * anywhere (including audio-focus loss) stay in sync with the UI.
 */
@HiltViewModel
class AudioCaptureViewModel @Inject constructor(
    private val recorder: AudioRecorder,
    @param:ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow<AudioCaptureState>(AudioCaptureState.PermissionRequired)
    val uiState: StateFlow<AudioCaptureState> = _uiState.asStateFlow()

    private val _elapsedMillis = MutableStateFlow(0L)
    val elapsedMillis: StateFlow<Long> = _elapsedMillis.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var hasRecorded = false
    private var accumulatedMillis = 0L
    private var startedAtMillis = 0L
    private var ticking = false
    private var tickerJob: Job? = null

    init {
        refreshState()
        viewModelScope.launch {
            recorder.status.collect { status ->
                when (status) {
                    RecorderStatus.RECORDING -> if (!ticking) {
                        startedAtMillis = SystemClock.elapsedRealtime()
                        ticking = true
                        startTicker()
                    }

                    RecorderStatus.PAUSED, RecorderStatus.IDLE -> if (ticking) {
                        freezeElapsed()
                    }
                }
                refreshState()
            }
        }
    }

    /** Recomputes the UI state after the runtime-permission response. */
    fun onPermissionResult(granted: Boolean) {
        refreshState()
    }

    /** Starts a new recording session. No-op unless the recorder is idle. */
    fun startRecording() {
        if (recorder.status.value != RecorderStatus.IDLE) return
        if (!hasMicrophonePermission()) {
            refreshState()
            return
        }
        hasRecorded = true
        accumulatedMillis = 0L
        try {
            recorder.start()
        } catch (e: AudioCaptureException) {
            hasRecorded = false
            _errorMessage.value = e.message ?: "Could not start recording."
        }
    }

    /** Pauses the active recording. */
    fun pauseRecording() {
        runCatching { recorder.pause() }
            .onFailure { _errorMessage.value = it.message }
    }

    /** Resumes the paused recording. */
    fun resumeRecording() {
        runCatching { recorder.resume() }
            .onFailure { _errorMessage.value = it.message }
    }

    /** Ends the recording session and releases the microphone. */
    fun stopRecording() {
        recorder.stop()
    }

    /** Clears the last user-facing error message. */
    fun clearError() {
        _errorMessage.value = null
    }

    private fun refreshState() {
        _uiState.value = when {
            !hasMicrophonePermission() -> AudioCaptureState.PermissionRequired
            recorder.status.value == RecorderStatus.RECORDING -> AudioCaptureState.Recording
            recorder.status.value == RecorderStatus.PAUSED -> AudioCaptureState.Paused
            hasRecorded -> AudioCaptureState.Stopped
            else -> AudioCaptureState.Ready
        }
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = viewModelScope.launch {
            while (isActive) {
                updateElapsed()
                delay(TICK_INTERVAL_MILLIS)
            }
        }
    }

    private fun freezeElapsed() {
        accumulatedMillis += SystemClock.elapsedRealtime() - startedAtMillis
        ticking = false
        tickerJob?.cancel()
        tickerJob = null
        updateElapsed()
    }

    private fun updateElapsed() {
        _elapsedMillis.value = if (ticking) {
            accumulatedMillis + (SystemClock.elapsedRealtime() - startedAtMillis)
        } else {
            accumulatedMillis
        }
    }

    private fun hasMicrophonePermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    override fun onCleared() {
        if (recorder.status.value != RecorderStatus.IDLE) {
            recorder.stop()
        }
    }

    private companion object {
        const val TICK_INTERVAL_MILLIS = 100L
    }
}
