package com.smritilens.re_lens.feature.camera.model

/**
 * Immutable result of detecting a single face in a frame.
 */
data class DetectedFace(
    val boundingBox: BoundingBox,
    val landmarks: FaceLandmarks,
    val headPose: HeadPose
)
