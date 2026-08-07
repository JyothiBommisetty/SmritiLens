package com.smritilens.re_lens.feature.camera.analyzer

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.smritilens.re_lens.core.vision.FaceDetectionEngine
import com.smritilens.re_lens.core.vision.model.DetectedFace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * CameraX [ImageAnalysis.Analyzer] that forwards each frame to a
 * [FaceDetectionEngine] on a background [CoroutineScope].
 *
 * - Only the latest frame is processed: the analysis use case uses
 *   `STRATEGY_KEEP_ONLY_LATEST` and an internal [Mutex] serializes detection so
 *   frames arriving while one is processing are simply skipped.
 * - The [ImageProxy] is always closed (even on cancellation or failure), so
 *   buffers are recycled and no frames leak.
 * - The main thread is never blocked: the analyzer body only dispatches a
 *   coroutine; detection runs on the injected scope and on ML Kit's own threads.
 */
class FrameAnalyzer(
    private val scope: CoroutineScope,
    private val engine: FaceDetectionEngine,
    private val onFacesDetected: (List<DetectedFace>) -> Unit,
    private val onError: (Throwable) -> Unit
) : ImageAnalysis.Analyzer {

    private val mutex = Mutex()

    override fun analyze(imageProxy: ImageProxy) {
        if (!scope.isActive) {
            imageProxy.close()
            return
        }
        scope.launch {
            try {
                mutex.withLock {
                    val faces = engine.detect(imageProxy)
                    onFacesDetected(faces)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError(e)
            } finally {
                imageProxy.close()
            }
        }
    }
}
