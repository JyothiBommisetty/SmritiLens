package com.smritilens.re_lens.feature.camera

import android.content.Context
import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.core.model.CaptureAngle
import com.smritilens.re_lens.data.local.entity.FaceCaptureEntity
import com.smritilens.re_lens.domain.repository.FaceCaptureRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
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
    @param:ApplicationContext private val context: Context,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    val personId: String? = savedStateHandle[KEY_PERSON_ID]
    private val captureAngle: CaptureAngle? = restoredCaptureAngle(savedStateHandle)

    private val _uiState = MutableStateFlow<CameraUiState>(CameraUiState.LoadingCamera)
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    private val _overlayState = MutableStateFlow(FaceOverlayState())
    val overlayState: StateFlow<FaceOverlayState> = _overlayState.asStateFlow()

    private val _isCapturing = MutableStateFlow(false)
    val isCapturing: StateFlow<Boolean> = _isCapturing.asStateFlow()

    private val analyzerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val frameAnalyzer = FrameAnalyzer(
        scope = analyzerScope,
        engine = faceDetectionEngine,
        onFacesDetected = { faces ->
            _overlayState.update { it.copy(detectedFaces = faces) }
        },
        onError = { }
    )

    init {
        refreshState()
    }

    /** Recomputes the visible state from permission + camera availability. */
    fun refreshState() {
        _uiState.value = when {
            !cameraController.isPermissionGranted() -> CameraUiState.PermissionRequired
            !cameraController.isCameraAvailable() -> CameraUiState.CameraUnavailable
            else -> CameraUiState.LoadingCamera
        }
    }

    /** Called after the user responds to the runtime permission prompt. */
    fun onPermissionResult(granted: Boolean) {
        _uiState.value = when {
            !granted -> CameraUiState.PermissionRequired
            !cameraController.isCameraAvailable() -> CameraUiState.CameraUnavailable
            else -> CameraUiState.LoadingCamera
        }
    }

    /**
     * Requests the controller to bind a preview for [lifecycleOwner] rendered
     * into [previewView], with [frameAnalyzer] attached so every frame is
     * handed to the face detection pipeline. The controller owns all CameraX
     * interactions; this ViewModel only relays the transition outcomes.
     */
    fun bindPreview(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        _uiState.value = CameraUiState.LoadingCamera
        cameraController.bindPreview(
            lifecycleOwner = lifecycleOwner,
            previewView = previewView,
            analyzer = frameAnalyzer,
            onBound = { _uiState.value = CameraUiState.CameraPreview },
            onError = { _uiState.value = CameraUiState.CameraUnavailable }
        )
    }

    /**
     * Captures a single photo to the app's private storage and persists a
     * [FaceCaptureEntity] describing it. [onCaptured] is invoked once the
     * capture has been saved so the navigation layer can leave the screen.
     * [onError] is invoked if capture or persistence fails.
     */
    fun capturePhoto(onCaptured: () -> Unit, onError: (Throwable) -> Unit) {
        if (_isCapturing.value) return
        _isCapturing.value = true
        val angle = captureAngle
        val pid = personId
        if (pid.isNullOrBlank() || angle == null) {
            _isCapturing.value = false
            onError(IllegalStateException("A person and capture angle are required to save a photo."))
            return
        }
        val directory = File(context.filesDir, CAPTURE_DIRECTORY + File.separator + pid)
        if (!directory.exists() && !directory.mkdirs()) {
            _isCapturing.value = false
            onError(IllegalStateException("Could not create the capture directory."))
            return
        }
        val fileName = "${angle.name}_${System.currentTimeMillis()}.jpg"
        val destination = File(directory, fileName)
        cameraController.captureImage(
            destination = destination,
            onSuccess = { file -> persistCapture(pid, angle, file, onCaptured, onError) },
            onError = { error ->
                _isCapturing.value = false
                onError(error)
            }
        )
    }

    private fun persistCapture(
        personId: String,
        angle: CaptureAngle,
        file: File,
        onCaptured: () -> Unit,
        onError: (Throwable) -> Unit
    ) {
        viewModelScope.launch {
            runCatching {
                faceCaptureRepository.insert(
                    FaceCaptureEntity(
                        captureId = UUID.randomUUID().toString(),
                        personId = personId,
                        captureAngle = angle,
                        imagePath = file.absolutePath,
                        createdAt = LocalDateTime.now()
                    )
                )
            }.onSuccess {
                _isCapturing.value = false
                onCaptured()
            }.onFailure { error ->
                _isCapturing.value = false
                onError(error)
            }
        }
    }

    override fun onCleared() {
        analyzerScope.cancel()
        faceDetectionEngine.close()
        cameraController.unbind()
    }

    private companion object {
        const val KEY_PERSON_ID = "personId"
        const val KEY_CAPTURE_ANGLE = "captureAngle"
        const val CAPTURE_DIRECTORY = "face_captures"

        private fun restoredCaptureAngle(savedStateHandle: SavedStateHandle): CaptureAngle? {
            val name: String? = savedStateHandle[KEY_CAPTURE_ANGLE]
            return if (name == null) null else CaptureAngle.valueOf(name)
        }
    }
}
