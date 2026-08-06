package com.smritilens.re_lens.feature.camera

import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@HiltViewModel
class CameraViewModel @Inject constructor(
    private val cameraController: CameraController,
    private val faceDetectionEngine: FaceDetectionEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow<CameraUiState>(CameraUiState.LoadingCamera)
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    private val _overlayState = MutableStateFlow(FaceOverlayState())
    val overlayState: StateFlow<FaceOverlayState> = _overlayState.asStateFlow()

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

    override fun onCleared() {
        analyzerScope.cancel()
        faceDetectionEngine.close()
        cameraController.unbind()
    }
}
