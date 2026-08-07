package com.smritilens.re_lens.core.vision.model

/**
 * Immutable result of detecting a single face in a frame.
 *
 * @property trackingId ML Kit face ID, unique per face while it stays in the
 *   same detection session (the camera stream). Null when the detector did not
 *   assign an ID.
 */
data class DetectedFace(
    val boundingBox: BoundingBox,
    val landmarks: FaceLandmarks,
    val headPose: HeadPose,
    val trackingId: Int? = null
)
