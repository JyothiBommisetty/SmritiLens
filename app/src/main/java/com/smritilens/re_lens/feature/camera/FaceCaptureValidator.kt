package com.smritilens.re_lens.feature.camera

import com.smritilens.re_lens.feature.camera.model.DetectedFace
import kotlin.math.abs

/**
 * Pure rule checks applied to the faces visible in the live preview at the
 * moment the shutter is tapped. The result decides whether a capture should be
 * persisted, or rejected with a user-facing reason.
 *
 * The validator never touches the network, storage or the camera — it only
 * reads an immutable [DetectedFace] list and returns a decision.
 */
class FaceCaptureValidator(
    private val config: Config = Config()
) {

    fun validate(faces: List<DetectedFace>): CaptureValidationResult {
        if (faces.isEmpty()) {
            return CaptureValidationResult.Invalid(CaptureRejectionReason.NO_FACE)
        }
        if (faces.size > 1) {
            return CaptureValidationResult.Invalid(CaptureRejectionReason.MULTIPLE_FACES)
        }

        val face = faces.first()
        val box = face.boundingBox
        if (box.width * box.height < config.minFaceAreaInFrame) {
            return CaptureValidationResult.Invalid(CaptureRejectionReason.FACE_TOO_SMALL)
        }

        val pose = face.headPose
        if (abs(pose.yawDegrees) > config.maxHeadRotationDegrees ||
            abs(pose.pitchDegrees) > config.maxHeadRotationDegrees ||
            abs(pose.rollDegrees) > config.maxHeadRotationDegrees
        ) {
            return CaptureValidationResult.Invalid(CaptureRejectionReason.EXCESSIVE_HEAD_ROTATION)
        }

        val landmarks = face.landmarks
        if (config.requireCoreLandmarks &&
            (landmarks.leftEye == null || landmarks.rightEye == null || landmarks.noseBase == null)
        ) {
            return CaptureValidationResult.Invalid(CaptureRejectionReason.POOR_QUALITY)
        }

        return CaptureValidationResult.Valid(face)
    }

    data class Config(
        /** Minimum face box area as a fraction of the frame, e.g. 0.04 = 4%. */
        val minFaceAreaInFrame: Float = 0.04f,
        /** Maximum tolerated absolute head rotation in degrees for any axis. */
        val maxHeadRotationDegrees: Float = 32f,
        /** Requires both eyes + nose landmarks as a simple image-quality proxy. */
        val requireCoreLandmarks: Boolean = true
    )
}

/** Decision produced by [FaceCaptureValidator] for one shutter press. */
sealed interface CaptureValidationResult {
    data class Valid(val face: DetectedFace) : CaptureValidationResult

    data class Invalid(val reason: CaptureRejectionReason) : CaptureValidationResult
}

/** Reason a capture was rejected, with a user-facing message. */
enum class CaptureRejectionReason(val userMessage: String) {
    NO_FACE("No face detected. Keep your face in the frame and hold still."),
    MULTIPLE_FACES("Multiple faces detected. Only one person should be in view."),
    FACE_TOO_SMALL("Face is too small. Move closer to the camera."),
    EXCESSIVE_HEAD_ROTATION(
        "Head is tilted or turned too far. Face the camera directly and keep your head level."
    ),
    POOR_QUALITY("Image quality is too low. Improve lighting and avoid motion blur.")
}
