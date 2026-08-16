package com.smritilens.re_lens.feature.recognition

import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.core.ai.contracts.FaceRecognitionEngine
import com.smritilens.re_lens.core.common.OperationResult
import com.smritilens.re_lens.core.storage.FileStorageManager
import com.smritilens.re_lens.core.vision.FaceDetectionEngine
import com.smritilens.re_lens.core.vision.model.DetectedFace
import com.smritilens.re_lens.feature.camera.CameraController
import com.smritilens.re_lens.feature.camera.analyzer.FrameAnalyzer
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class RecognitionViewModel @Inject constructor(
    private val cameraController: CameraController,
    private val faceDetectionEngine: FaceDetectionEngine,
    private val faceRecognitionEngine: FaceRecognitionEngine,
    private val fileStorageManager: FileStorageManager
) : ViewModel() {

    private val _uiState = MutableStateFlow<RecognitionUiState>(RecognitionUiState.LoadingCamera)
    val uiState: StateFlow<RecognitionUiState> = _uiState.asStateFlow()

    private val _detectedFaces = MutableStateFlow<List<DetectedFace>>(emptyList())
    val detectedFaces: StateFlow<List<DetectedFace>> = _detectedFaces.asStateFlow()

    private val _isRecognizing = MutableStateFlow(false)
    val isRecognizing: StateFlow<Boolean> = _isRecognizing.asStateFlow()

    /** One-shot, user-facing message (cleared via [clearError]). */
    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val analyzerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val frameAnalyzer = FrameAnalyzer(
        scope = analyzerScope,
        engine = faceDetectionEngine,
        onFacesDetected = { faces -> _detectedFaces.value = faces },
        onError = { _ -> surfaceDetectionError() }
    )

    init {
        refreshState()
    }

    /** Recomputes the visible state from permission + camera availability. */
    fun refreshState() {
        _uiState.value = when {
            !cameraController.isPermissionGranted() -> RecognitionUiState.PermissionRequired
            !cameraController.isCameraAvailable() -> RecognitionUiState.CameraUnavailable
            else -> RecognitionUiState.LoadingCamera
        }
    }

    fun onPermissionResult(granted: Boolean) {
        _uiState.value = when {
            !granted -> RecognitionUiState.PermissionRequired
            !cameraController.isCameraAvailable() -> RecognitionUiState.CameraUnavailable
            else -> RecognitionUiState.LoadingCamera
        }
    }

    fun bindPreview(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        _uiState.value = RecognitionUiState.LoadingCamera
        cameraController.bindPreview(
            lifecycleOwner = lifecycleOwner,
            previewView = previewView,
            analyzer = frameAnalyzer,
            onBound = { _uiState.value = RecognitionUiState.CameraPreview },
            onError = { _uiState.value = RecognitionUiState.CameraUnavailable }
        )
    }

    /**
     * Captures one still and runs the full recognition pipeline off the main
     * thread. Results (known/unknown) are mapped into [RecognitionUiState]
     * with only display-safe fields — embeddings never reach the UI.
     */
    fun recognize() {
        if (_isRecognizing.value) return
        if (_uiState.value != RecognitionUiState.CameraPreview) return

        _isRecognizing.value = true
        _uiState.value = RecognitionUiState.Recognizing

        val directory = fileStorageManager.recognitionDirectory()
        if (!directory.exists() && !directory.mkdirs()) {
            _isRecognizing.value = false
            _uiState.value = RecognitionUiState.Failed("Could not prepare storage for the capture.")
            return
        }
        val destination = fileStorageManager.createRecognitionImage()
        cameraController.captureImage(
            destination = destination,
            onSuccess = { file -> runRecognition(file) },
            onError = { error ->
                _isRecognizing.value = false
                fileStorageManager.delete(destination)
                _uiState.value = RecognitionUiState.Failed(error.message ?: "Capture failed.")
            }
        )
    }

    private fun runRecognition(file: File) {
        viewModelScope.launch {
            // The camera has just written a plaintext JPEG; secure it at rest
            // before the recognition pipeline reads it. Fail-closed: an
            // unencrypted snapshot is never kept.
            if (!fileStorageManager.secureImage(file)) {
                fileStorageManager.delete(file)
                _isRecognizing.value = false
                _uiState.value = RecognitionUiState.Failed("Could not secure the capture.")
                return@launch
            }
            val result = faceRecognitionEngine.recognize(file.absolutePath)
            _isRecognizing.value = false
            val persistedAsUnknown = result is OperationResult.Success &&
                result.data.unknownPeople.isNotEmpty()
            if (!persistedAsUnknown) {
                fileStorageManager.delete(file)
            }
            when (result) {
                is OperationResult.Success -> {
                    val personId = bestRecognizedPersonId(result.data.recognizedPeople)
                    val recognized = result.data.recognizedPeople.maxByOrNull { it.confidenceScore }
                    if (personId != null && recognized != null) {
                        _uiState.value = RecognitionUiState.Recognized(
                            personId = personId,
                            personName = recognized.name,
                            relationship = recognized.relationship,
                            confidencePercent = recognized.confidenceScore.toPercent(),
                            matchedAngle = recognized.captureAngle?.name ?: "—"
                        )
                    } else {
                        val unknown = result.data.unknownPeople.maxByOrNull { it.confidenceScore }
                        _uiState.value = RecognitionUiState.NotRecognized(
                            confidencePercent = (unknown?.confidenceScore ?: 0f).toPercent(),
                            reason = "No enrolled person scored at or above the recognition threshold."
                        )
                    }
                }
                is OperationResult.Error -> _uiState.value = RecognitionUiState.Failed(result.message)
                OperationResult.Loading -> _uiState.value = RecognitionUiState.CameraPreview
            }
        }
    }

    /** Returns to the live preview so a new capture can be made. */
    fun retry() {
        _uiState.value = RecognitionUiState.CameraPreview
    }

    /** Clears the last user-facing frame-analysis message. */
    fun clearError() {
        _errorMessage.value = null
    }

    /**
     * Surfaces a frame-analysis failure. Throttled to the transition back to a
     * clear state so a broken feed announces the problem once instead of
     * spamming a snackbar on every frame.
     */
    private fun surfaceDetectionError() {
        if (_errorMessage.value == null) {
            _errorMessage.value = FACE_DETECTION_MESSAGE
        }
    }

    private companion object {
        const val FACE_DETECTION_MESSAGE = "Face detection is temporarily unavailable."
    }

    private fun Float.toPercent(): Int = (this * 100).roundToInt().coerceIn(0, 100)

    override fun onCleared() {
        analyzerScope.cancel()
        faceDetectionEngine.close()
        cameraController.unbind()
    }
}
