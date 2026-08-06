package com.smritilens.re_lens.feature.camera.model

/**
 * Immutable set of detected face landmarks, normalized to the 0..1 range
 * relative to the upright (rotation-corrected) input frame. A landmark the
 * detector could not locate is [null].
 */
data class FaceLandmarks(
    val leftEye: FaceLandmarkPoint? = null,
    val rightEye: FaceLandmarkPoint? = null,
    val noseBase: FaceLandmarkPoint? = null,
    val mouthBottom: FaceLandmarkPoint? = null,
    val mouthLeft: FaceLandmarkPoint? = null,
    val mouthRight: FaceLandmarkPoint? = null,
    val leftCheek: FaceLandmarkPoint? = null,
    val rightCheek: FaceLandmarkPoint? = null,
    val leftEar: FaceLandmarkPoint? = null,
    val rightEar: FaceLandmarkPoint? = null
)

/** Immutable point in the normalized 0..1 coordinate space. */
data class FaceLandmarkPoint(
    val x: Float,
    val y: Float
)
