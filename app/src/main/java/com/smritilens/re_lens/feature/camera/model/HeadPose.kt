package com.smritilens.re_lens.feature.camera.model

/**
 * Immutable head orientation, in degrees.
 *
 * Pitch (up/down), yaw (left/right) and roll (tilt) map to the ML Kit
 * `getHeadEulerAngleX/Y/Z` values respectively.
 */
data class HeadPose(
    val yawDegrees: Float,
    val pitchDegrees: Float,
    val rollDegrees: Float
)
