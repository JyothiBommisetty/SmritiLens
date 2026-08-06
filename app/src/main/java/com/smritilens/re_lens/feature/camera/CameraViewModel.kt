package com.smritilens.re_lens.feature.camera

import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@HiltViewModel
class CameraViewModel @Inject constructor(
    private val cameraController: CameraController
) : ViewModel() {

    private val _uiState = MutableStateFlow<CameraUiState>(CameraUiState.LoadingCamera)
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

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
     * into [previewView]. The controller owns all CameraX interactions; this
     * ViewModel only relays the transition outcomes.
     */
    fun bindPreview(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        _uiState.value = CameraUiState.LoadingCamera
        cameraController.bindPreview(
            lifecycleOwner = lifecycleOwner,
            previewView = previewView,
            onBound = { _uiState.value = CameraUiState.CameraPreview },
            onError = { _uiState.value = CameraUiState.CameraUnavailable }
        )
    }

    override fun onCleared() {
        cameraController.unbind()
    }
}
