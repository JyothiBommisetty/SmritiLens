package com.smritilens.re_lens.feature.camera

import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.core.ai.contracts.FaceEmbeddingEngine
import com.smritilens.re_lens.core.common.OperationResult
import com.smritilens.re_lens.core.model.CaptureAngle
import com.smritilens.re_lens.core.storage.FileStorageManager
import com.smritilens.re_lens.core.vision.FaceDetectionEngine
import com.smritilens.re_lens.core.vision.model.DetectedFace
import com.smritilens.re_lens.feature.camera.analyzer.FrameAnalyzer
import com.smritilens.re_lens.data.local.entity.FaceCaptureEntity
import com.smritilens.re_lens.data.local.entity.FaceEmbeddingEntity
import com.smritilens.re_lens.domain.repository.FaceCaptureRepository
import com.smritilens.re_lens.domain.repository.FaceEmbeddingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class CameraViewModel @Inject constructor(
    private val cameraController: CameraController,
    private val faceDetectionEngine: FaceDetectionEngine,
    private val faceCaptureRepository: FaceCaptureRepository,
    private val faceEmbeddingRepository: FaceEmbeddingRepository,
    private val faceEmbeddingEngine: FaceEmbeddingEngine,
    private val fileStorageManager: FileStorageManager,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    val personId: String? = savedStateHandle[KEY_PERSON_ID]
    private val captureAngle: CaptureAngle? = restoredCaptureAngle(savedStateHandle)

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    private val _isCapturing = MutableStateFlow(false)
    val isCapturing: StateFlow<Boolean> = _isCapturing.asStateFlow()

    /** One-shot, user-facing capture/rejection message (cleared via [clearError]). */
    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val validator = FaceCaptureValidator()

    private val analyzerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val frameAnalyzer = FrameAnalyzer(
        scope = analyzerScope,
        engine = faceDetectionEngine,
        onFacesDetected = { faces -> onFacesDetected(faces) },
        onError = { _ -> surfaceDetectionError() }
    )

    init {
        refreshState()
    }

    /** Recomputes the visible state from permission + camera availability. */
    fun refreshState() {
        _uiState.value = _uiState.value.copy(
            cameraStatus = when {
                !cameraController.isPermissionGranted() -> CameraUiState.CameraStatus.PERMISSION_REQUIRED
                !cameraController.isCameraAvailable() -> CameraUiState.CameraStatus.UNAVAILABLE
                else -> CameraUiState.CameraStatus.LOADING
            }
        )
    }

    /** Called after the user responds to the runtime permission prompt. */
    fun onPermissionResult(granted: Boolean) {
        _uiState.value = _uiState.value.copy(
            cameraStatus = when {
                !granted -> CameraUiState.CameraStatus.PERMISSION_REQUIRED
                !cameraController.isCameraAvailable() -> CameraUiState.CameraStatus.UNAVAILABLE
                else -> CameraUiState.CameraStatus.LOADING
            }
        )
    }

    /**
     * Requests the controller to bind a preview for [lifecycleOwner] rendered
     * into [previewView], with [frameAnalyzer] attached so every frame is
     * handed to the face detection pipeline. The controller owns all CameraX
     * interactions; this ViewModel only relays the transition outcomes.
     */
    fun bindPreview(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        _uiState.value = _uiState.value.copy(cameraStatus = CameraUiState.CameraStatus.LOADING)
        cameraController.bindPreview(
            lifecycleOwner = lifecycleOwner,
            previewView = previewView,
            analyzer = frameAnalyzer,
            onBound = {
                _uiState.value = _uiState.value.copy(
                    cameraStatus = CameraUiState.CameraStatus.PREVIEW
                )
            },
            onError = {
                _uiState.value = _uiState.value.copy(
                    cameraStatus = CameraUiState.CameraStatus.UNAVAILABLE
                )
            }
        )
    }

    /** Publishes the latest detection results into the UI state. */
    private fun onFacesDetected(faces: List<DetectedFace>) {
        _uiState.update {
            it.copy(
                detectedFaces = faces,
                isFaceDetected = faces.isNotEmpty(),
                faceCount = faces.size
            )
        }
    }

    /**
     * Validates the current frame, rejects duplicates and — for an acceptable
     * capture — persists a [FaceCaptureEntity] and a [FaceEmbeddingEntity] for
     * the on-screen person + angle. [onCaptured] is invoked once both are saved
     * so the navigation layer can leave the screen. Rejections and generation
     * failures are surfaced through [errorMessage] (never a crash).
     */
    fun capturePhoto(onCaptured: () -> Unit, onError: (Throwable) -> Unit) {
        if (_isCapturing.value) return
        val angle = captureAngle
        val pid = personId
        if (pid.isNullOrBlank() || angle == null) {
            _isCapturing.value = false
            onError(IllegalStateException("A person and capture angle are required to save a photo."))
            return
        }

        val validation = validator.validate(_uiState.value.detectedFaces)
        if (validation is CaptureValidationResult.Invalid) {
            _errorMessage.value = validation.reason.userMessage
            return
        }

        _isCapturing.value = true
        viewModelScope.launch {
            try {
                if (faceEmbeddingRepository.getByPersonAndAngle(pid, angle) != null) {
                    _isCapturing.value = false
                    _errorMessage.value = DUPLICATE_ANGLE_MESSAGE
                    return@launch
                }
            } catch (e: Exception) {
                _isCapturing.value = false
                onError(e)
                return@launch
            }

            val destination = try {
                fileStorageManager.createCaptureImage(pid, angle)
            } catch (e: Exception) {
                _isCapturing.value = false
                _errorMessage.value = "Could not create the capture directory."
                return@launch
            }
            cameraController.captureImage(
                destination = destination,
                onSuccess = { file -> persistEmbeddedCapture(pid, angle, file, onCaptured, onError) },
                onError = { error ->
                    _isCapturing.value = false
                    onError(error)
                }
            )
        }
    }

    /**
     * Generates the embedding off the main thread before persisting anything,
     * so a failed generation never leaves a capture without its embedding (no
     * orphan rows). Persists the capture first and the embedding second, then
     * navigates away once both are committed.
     */
    private fun persistEmbeddedCapture(
        personId: String,
        angle: CaptureAngle,
        file: File,
        onCaptured: () -> Unit,
        onError: (Throwable) -> Unit
    ) {
        viewModelScope.launch {
            // The camera has just written a plaintext JPEG; secure it at rest
            // before anything reads or persists it. Fail-closed: an unencrypted
            // image is never kept or referenced.
            if (!fileStorageManager.secureImage(file)) {
                fileStorageManager.delete(file)
                _isCapturing.value = false
                _errorMessage.value = UNABLE_TO_SAVE_MESSAGE
                return@launch
            }
            when (val result = faceEmbeddingEngine.generateEmbedding(file.absolutePath)) {
                is OperationResult.Success -> {
                    try {
                        val now = LocalDateTime.now()
                        faceCaptureRepository.insert(
                            FaceCaptureEntity(
                                captureId = UUID.randomUUID().toString(),
                                personId = personId,
                                captureAngle = angle,
                                imagePath = file.absolutePath,
                                createdAt = now
                            )
                        )
                        faceEmbeddingRepository.insert(
                            FaceEmbeddingEntity(
                                embeddingId = UUID.randomUUID().toString(),
                                personId = personId,
                                embedding = result.data.embedding,
                                captureAngle = angle,
                                createdAt = now
                            )
                        )
                        _isCapturing.value = false
                        onCaptured()
                    } catch (e: Exception) {
                        fileStorageManager.delete(file)
                        _isCapturing.value = false
                        onError(e)
                    }
                }
                is OperationResult.Error -> {
                    fileStorageManager.delete(file)
                    _isCapturing.value = false
                    _errorMessage.value = result.message
                }
                OperationResult.Loading -> {
                    _isCapturing.value = false
                }
            }
        }
    }

    /** Clears the last user-facing capture message. */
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

    /** Surfaces a capture/persist failure with a fixed, patient-safe message. */
    fun onCaptureFailure() {
        _errorMessage.value = UNABLE_TO_SAVE_MESSAGE
    }

    override fun onCleared() {
        analyzerScope.cancel()
        faceDetectionEngine.close()
        cameraController.unbind()
    }

    private companion object {
        const val KEY_PERSON_ID = "personId"
        const val KEY_CAPTURE_ANGLE = "captureAngle"
        const val DUPLICATE_ANGLE_MESSAGE = "This angle has already been captured for this person."
        const val FACE_DETECTION_MESSAGE = "Face detection is temporarily unavailable."
        const val UNABLE_TO_SAVE_MESSAGE = "Unable to save the capture. Please try again."

        private fun restoredCaptureAngle(savedStateHandle: SavedStateHandle): CaptureAngle? {
            val name: String? = savedStateHandle[KEY_CAPTURE_ANGLE]
            return if (name == null) null else CaptureAngle.valueOf(name)
        }
    }
}
