package com.smritilens.re_lens.feature.camera

import com.smritilens.re_lens.core.vision.model.BoundingBox
import com.smritilens.re_lens.core.vision.model.DetectedFace
import com.smritilens.re_lens.core.vision.model.FaceLandmarkPoint
import com.smritilens.re_lens.core.vision.model.FaceLandmarks
import com.smritilens.re_lens.core.vision.model.HeadPose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests for [FaceCaptureValidator]. Faces are built with fully
 * populated landmarks, so each test varies exactly one dimension at a time.
 */
class FaceCaptureValidatorTest {

    private val validator = FaceCaptureValidator()

    private fun face(
        box: BoundingBox = BoundingBox(left = 0.35f, top = 0.3f, right = 0.65f, bottom = 0.6f),
        pose: HeadPose = HeadPose(0f, 0f, 0f),
        landmarks: FaceLandmarks = FaceLandmarks(
            leftEye = FaceLandmarkPoint(0.45f, 0.42f),
            rightEye = FaceLandmarkPoint(0.55f, 0.42f),
            noseBase = FaceLandmarkPoint(0.5f, 0.5f)
        ),
        trackingId: Int? = null
    ): DetectedFace = DetectedFace(
        boundingBox = box,
        headPose = pose,
        landmarks = landmarks,
        trackingId = trackingId
    )

    private fun assertInvalid(reason: CaptureRejectionReason, faces: List<DetectedFace>) {
        val result = validator.validate(faces)
        assertTrue(result is CaptureValidationResult.Invalid)
        assertEquals(reason, (result as CaptureValidationResult.Invalid).reason)
    }

    @Test
    fun noFaces_returnsNoFace() {
        assertInvalid(CaptureRejectionReason.NO_FACE, emptyList())
    }

    @Test
    fun twoFaces_returnsMultipleFaces() {
        assertInvalid(CaptureRejectionReason.MULTIPLE_FACES, listOf(face(), face()))
    }

    @Test
    fun smallFaceArea_returnsFaceTooSmall() {
        val small = face(box = BoundingBox(0.4f, 0.4f, 0.5f, 0.5f))
        assertInvalid(CaptureRejectionReason.FACE_TOO_SMALL, listOf(small))
    }

    @Test
    fun faceAreaExactlyAtMinimum_isAccepted() {
        val boundary = face(box = BoundingBox(0.4f, 0.4f, 0.6f, 0.6f))
        assertTrue(validator.validate(listOf(boundary)) is CaptureValidationResult.Valid)
    }

    @Test
    fun excessiveYaw_returnsExcessiveHeadRotation() {
        val turned = face(pose = HeadPose(40f, 0f, 0f))
        assertInvalid(CaptureRejectionReason.EXCESSIVE_HEAD_ROTATION, listOf(turned))
    }

    @Test
    fun excessiveNegativePitch_returnsExcessiveHeadRotation() {
        val tilted = face(pose = HeadPose(0f, -40f, 0f))
        assertInvalid(CaptureRejectionReason.EXCESSIVE_HEAD_ROTATION, listOf(tilted))
    }

    @Test
    fun excessiveRoll_returnsExcessiveHeadRotation() {
        val rolled = face(pose = HeadPose(0f, 0f, 40f))
        assertInvalid(CaptureRejectionReason.EXCESSIVE_HEAD_ROTATION, listOf(rolled))
    }

    @Test
    fun rotationExactlyAtMaximum_isAccepted() {
        val boundary = face(pose = HeadPose(32f, -32f, 32f))
        assertTrue(validator.validate(listOf(boundary)) is CaptureValidationResult.Valid)
    }

    @Test
    fun missingLeftEye_returnsPoorQuality() {
        val landmarks = FaceLandmarks(
            rightEye = FaceLandmarkPoint(0.55f, 0.42f),
            noseBase = FaceLandmarkPoint(0.5f, 0.5f)
        )
        assertInvalid(CaptureRejectionReason.POOR_QUALITY, listOf(face(landmarks = landmarks)))
    }

    @Test
    fun missingRightEye_returnsPoorQuality() {
        val landmarks = FaceLandmarks(
            leftEye = FaceLandmarkPoint(0.45f, 0.42f),
            noseBase = FaceLandmarkPoint(0.5f, 0.5f)
        )
        assertInvalid(CaptureRejectionReason.POOR_QUALITY, listOf(face(landmarks = landmarks)))
    }

    @Test
    fun missingNoseBase_returnsPoorQuality() {
        val landmarks = FaceLandmarks(
            leftEye = FaceLandmarkPoint(0.45f, 0.42f),
            rightEye = FaceLandmarkPoint(0.55f, 0.42f)
        )
        assertInvalid(CaptureRejectionReason.POOR_QUALITY, listOf(face(landmarks = landmarks)))
    }

    @Test
    fun missingAllLandmarks_isAcceptedWhenNotRequired() {
        val lenient = FaceCaptureValidator(
            FaceCaptureValidator.Config(requireCoreLandmarks = false)
        )
        val landmarkless = face(landmarks = FaceLandmarks())
        val result = lenient.validate(listOf(landmarkless))
        assertTrue(result is CaptureValidationResult.Valid)
    }

    @Test
    fun validFace_returnsTheFace() {
        val expected = face(trackingId = 7)
        val result = validator.validate(listOf(expected))
        assertTrue(result is CaptureValidationResult.Valid)
        assertEquals(expected, (result as CaptureValidationResult.Valid).face)
    }
}
