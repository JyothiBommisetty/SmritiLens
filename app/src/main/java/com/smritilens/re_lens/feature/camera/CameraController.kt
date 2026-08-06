package com.smritilens.re_lens.feature.camera

import androidx.camera.core.ImageAnalysis
import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner
import java.io.File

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
     * into [PreviewView]. When [analyzer] is provided, an `ImageAnalysis` use
     * case is bound alongside the preview so frames flow to the analyzer
     * (e.g. [FrameAnalyzer]). Idempotent-safe for recompositions; call
     * [unbind] when the camera is no longer needed.
     *
     * @param onBound invoked on the main thread once the use cases are bound.
     * @param onError invoked on the main thread if binding fails.
     */
    fun bindPreview(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        analyzer: ImageAnalysis.Analyzer?,
        onBound: () -> Unit,
        onError: (Throwable) -> Unit
    )

    /**
     * Takes a single photo and writes the JPEG into [destination]. Must be
     * called after a successful [bindPreview] with an active [ImageCapture]
     * use case; otherwise [onError] is invoked. Callbacks arrive on the main
     * thread.
     */
    fun captureImage(
        destination: File,
        onSuccess: (File) -> Unit,
        onError: (Throwable) -> Unit
    )

    /** Releases the bound camera resources. Safe to call when not bound. */
    fun unbind()
}
