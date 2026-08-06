package com.smritilens.re_lens.feature.camera

import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner

/**
 * Abstraction over CameraX that the UI layer talks to.
 *
 * The ViewModel and screen must never touch CameraX APIs directly — all
 * provider lookups, use-case construction and lifecycle binding live behind
 * this interface (see [CameraControllerImpl]).
 */
interface CameraController {

    /** True when the CAMERA runtime permission has been granted. */
    fun isPermissionGranted(): Boolean

    /** True when the device exposes any camera hardware. */
    fun isCameraAvailable(): Boolean

    /**
     * Binds a preview use case to the given [LifecycleOwner] and renders it
     * into [PreviewView]. Idempotent-safe for recompositions; call [unbind]
     * when the camera is no longer needed.
     *
     * @param onBound invoked on the main thread once the preview is bound.
     * @param onError invoked on the main thread if binding fails.
     */
    fun bindPreview(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        onBound: () -> Unit,
        onError: (Throwable) -> Unit
    )

    /** Releases the bound camera resources. Safe to call when not bound. */
    fun unbind()
}
