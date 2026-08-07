package com.smritilens.re_lens.feature.conversation.audio

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import com.smritilens.re_lens.core.audio.AudioConfiguration
import com.smritilens.re_lens.core.audio.PCMChunk
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max

/**
 * [AudioRecord]-backed [AudioRecorder].
 *
 * The blocking read loop runs on [Dispatchers.IO] so the main thread is never
 * starved. PCM frames are read into one reused [ShortArray] and copied per
 * emitted chunk. The microphone is always released via [stop], and the
 * [status] collapses back to [RecorderStatus.IDLE] on every exit path
 * (explicit stop, read failure, audio-focus loss).
 */
@Singleton
class AudioRecorderImpl @Inject constructor(
    @param:ApplicationContext private val context: Context
) : AudioRecorder {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _audioStream = MutableSharedFlow<PCMChunk>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    override val audioStream: Flow<PCMChunk> = _audioStream.asSharedFlow()

    private val _status = MutableStateFlow(RecorderStatus.IDLE)
    override val status: StateFlow<RecorderStatus> = _status.asStateFlow()

    private val audioManager: AudioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var audioRecord: AudioRecord? = null
    private var focusRequest: AudioFocusRequest? = null
    private var readJob: Job? = null

    override fun start() {
        if (_status.value != RecorderStatus.IDLE) {
            throw AudioCaptureException(
                AudioCaptureException.Type.INVALID_STATE,
                "Recorder must be idle to start."
            )
        }
        if (!hasMicrophonePermission()) {
            throw AudioCaptureException(
                AudioCaptureException.Type.PERMISSION_NOT_GRANTED,
                "Microphone permission is required to record."
            )
        }

        val record = buildAudioRecord()
        val focus = acquireAudioFocus()
        try {
            record.startRecording()
        } catch (e: Exception) {
            record.release()
            abandonAudioFocus(focus)
            throw AudioCaptureException(
                AudioCaptureException.Type.INITIALIZATION_FAILURE,
                "The microphone could not be started.",
                e
            )
        }

        audioRecord = record
        focusRequest = focus
        _status.value = RecorderStatus.RECORDING
        startReadLoop(record)
    }

    override fun pause() {
        if (_status.value != RecorderStatus.RECORDING) {
            throw AudioCaptureException(
                AudioCaptureException.Type.INVALID_STATE,
                "Only a recording session can be paused."
            )
        }
        try {
            audioRecord?.stop()
        } catch (_: IllegalStateException) {
            // Best-effort pause; the session is torn down on stop().
        }
        _status.value = RecorderStatus.PAUSED
    }

    override fun resume() {
        if (_status.value != RecorderStatus.PAUSED) {
            throw AudioCaptureException(
                AudioCaptureException.Type.INVALID_STATE,
                "Only a paused session can be resumed."
            )
        }
        try {
            audioRecord?.startRecording()
        } catch (_: IllegalStateException) {
            // Best-effort resume; the session is torn down on stop().
        }
        _status.value = RecorderStatus.RECORDING
    }

    override fun stop() {
        if (_status.value == RecorderStatus.IDLE) return
        readJob?.cancel()
        readJob = null
        releaseRecord()
        abandonAudioFocus()
        _status.value = RecorderStatus.IDLE
    }

    /**
     * Builds an initialized [AudioRecord]. The caller ([start]) verifies
     * [android.Manifest.permission.RECORD_AUDIO] before this runs, so the
     * lint permission check is intentionally suppressed here.
     */
    @SuppressLint("MissingPermission")
    private fun buildAudioRecord(): AudioRecord {
        val minBufferBytes = AudioRecord.getMinBufferSize(
            AudioConfiguration.SAMPLE_RATE_HZ,
            AudioConfiguration.CHANNEL_IN,
            AudioConfiguration.ENCODING
        )
        if (minBufferBytes <= 0) {
            throw AudioCaptureException(
                AudioCaptureException.Type.INITIALIZATION_FAILURE,
                "The device cannot record at 16 kHz mono PCM 16-bit."
            )
        }
        val bufferBytes = max(minBufferBytes, AudioConfiguration.CHUNK_SIZE_FRAMES * AudioConfiguration.BYTES_PER_FRAME)
        val record = try {
            AudioRecord.Builder()
                .setAudioSource(MediaRecorder.AudioSource.MIC)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(AudioConfiguration.SAMPLE_RATE_HZ)
                        .setChannelMask(AudioConfiguration.CHANNEL_IN)
                        .setEncoding(AudioConfiguration.ENCODING)
                        .build()
                )
                .setBufferSizeInBytes(bufferBytes)
                .build()
        } catch (e: Exception) {
            throw AudioCaptureException(
                AudioCaptureException.Type.INITIALIZATION_FAILURE,
                "Could not create the AudioRecord.",
                e
            )
        }
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            throw AudioCaptureException(
                AudioCaptureException.Type.INITIALIZATION_FAILURE,
                "The AudioRecord failed to initialize."
            )
        }
        return record
    }

    private fun acquireAudioFocus(): AudioFocusRequest {
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setOnAudioFocusChangeListener(onAudioFocusChangeListener)
            .build()
        if (audioManager.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            throw AudioCaptureException(
                AudioCaptureException.Type.AUDIO_FOCUS_DENIED,
                "The device denied the audio-focus request."
            )
        }
        return request
    }

    private fun abandonAudioFocus(request: AudioFocusRequest? = focusRequest) {
        if (request != null) {
            runCatching { audioManager.abandonAudioFocusRequest(request) }
            focusRequest = null
        }
    }

    private fun releaseRecord() {
        val record = audioRecord
        audioRecord = null
        if (record != null) {
            runCatching {
                if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    record.stop()
                }
            }
            record.release()
        }
    }

    private fun startReadLoop(record: AudioRecord) {
        readJob = scope.launch(Dispatchers.IO) {
            val buffer = ShortArray(AudioConfiguration.CHUNK_SIZE_FRAMES)
            while (isActive) {
                val read = record.read(buffer, 0, buffer.size, AudioRecord.READ_BLOCKING)
                if (read < 0) {
                    _status.value = RecorderStatus.IDLE
                    releaseRecord()
                    abandonAudioFocus()
                    break
                }
                if (read == 0) continue
                _audioStream.tryEmit(
                    PCMChunk(
                        timestamp = System.currentTimeMillis(),
                        sampleRate = AudioConfiguration.SAMPLE_RATE_HZ,
                        samples = buffer.copyOf(read)
                    )
                )
            }
        }
    }

    private fun hasMicrophonePermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    private val onAudioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> if (_status.value != RecorderStatus.IDLE) stop()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT ->
                if (_status.value == RecorderStatus.RECORDING) pause()
            AudioManager.AUDIOFOCUS_GAIN ->
                if (_status.value == RecorderStatus.PAUSED) resume()
        }
    }
}
