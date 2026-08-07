package com.smritilens.re_lens.core.vision

import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import com.smritilens.re_lens.core.vision.model.BoundingBox
import com.smritilens.re_lens.core.vision.model.DetectedFace
import com.smritilens.re_lens.core.vision.model.FaceLandmarkPoint
import com.smritilens.re_lens.core.vision.model.FaceLandmarks
import com.smritilens.re_lens.core.vision.model.HeadPose
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * On-device [FaceDetectionEngine] backed by ML Kit.
 *
 * Configured for real-time detection: `PERFORMANCE_MODE_FAST` keeps latency low
 * while `LANDMARK_MODE_ALL` reports the facial landmarks the capture validator
 * relies on. Multiple faces are supported (ML Kit returns one [Face] per
 * detected face). Detection runs on ML Kit's own background threads; the
 * caller's coroutine suspends until the `Task` completes, so the main thread is
 * never blocked.
 */
class MLKitFaceDetectionEngine @Inject constructor() : FaceDetectionEngine {

    private val detector: FaceDetector = FaceDetectorOptions.Builder()
        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
        .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
        .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
        .build()
        .let { FaceDetection.getClient(it) }

    @ExperimentalGetImage
    override suspend fun detect(imageProxy: ImageProxy): List<DetectedFace> {
        val mediaImage = imageProxy.image ?: return emptyList()
        val rotation = imageProxy.imageInfo.rotationDegrees
        val inputImage = InputImage.fromMediaImage(mediaImage, rotation)

        val uprightWidth = if (rotation % 180 == 0) {
            imageProxy.width.toFloat()
        } else {
            imageProxy.height.toFloat()
        }
        val uprightHeight = if (rotation % 180 == 0) {
            imageProxy.height.toFloat()
        } else {
            imageProxy.width.toFloat()
        }

        return suspendCancellableCoroutine { continuation ->
            val task = detector.process(inputImage)
            task.addOnCompleteListener {
                if (!continuation.isActive) return@addOnCompleteListener
                when {
                    it.isSuccessful -> continuation.resume(
                        it.result.map { face -> face.toDetectedFace(uprightWidth, uprightHeight) }
                    )
                    it.isCanceled -> continuation.resume(emptyList())
                    else -> continuation.resumeWithException(
                        it.exception ?: IllegalStateException("Face detection failed")
                    )
                }
            }
            continuation.invokeOnCancellation { }
        }
    }

    override fun close() {
        detector.close()
    }

    private fun Face.toDetectedFace(frameWidth: Float, frameHeight: Float): DetectedFace {
        val box = boundingBox
        return DetectedFace(
            boundingBox = BoundingBox(
                left = box.left / frameWidth,
                top = box.top / frameHeight,
                right = box.right / frameWidth,
                bottom = box.bottom / frameHeight
            ),
            landmarks = FaceLandmarks(
                leftEye = landmarkPoint(FaceLandmark.LEFT_EYE, frameWidth, frameHeight),
                rightEye = landmarkPoint(FaceLandmark.RIGHT_EYE, frameWidth, frameHeight),
                noseBase = landmarkPoint(FaceLandmark.NOSE_BASE, frameWidth, frameHeight),
                mouthBottom = landmarkPoint(FaceLandmark.MOUTH_BOTTOM, frameWidth, frameHeight),
                mouthLeft = landmarkPoint(FaceLandmark.MOUTH_LEFT, frameWidth, frameHeight),
                mouthRight = landmarkPoint(FaceLandmark.MOUTH_RIGHT, frameWidth, frameHeight),
                leftCheek = landmarkPoint(FaceLandmark.LEFT_CHEEK, frameWidth, frameHeight),
                rightCheek = landmarkPoint(FaceLandmark.RIGHT_CHEEK, frameWidth, frameHeight),
                leftEar = landmarkPoint(FaceLandmark.LEFT_EAR, frameWidth, frameHeight),
                rightEar = landmarkPoint(FaceLandmark.RIGHT_EAR, frameWidth, frameHeight)
            ),
            headPose = HeadPose(
                yawDegrees = getHeadEulerAngleY(),
                pitchDegrees = getHeadEulerAngleX(),
                rollDegrees = getHeadEulerAngleZ()
            ),
            trackingId = trackingId
        )
    }

    private fun Face.landmarkPoint(
        landmark: Int,
        frameWidth: Float,
        frameHeight: Float
    ): FaceLandmarkPoint? {
        val position = getLandmark(landmark)?.position ?: return null
        return FaceLandmarkPoint(
            x = position.x / frameWidth,
            y = position.y / frameHeight
        )
    }
}
