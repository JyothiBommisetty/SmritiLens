package com.smritilens.re_lens.feature.faceRegistration

data class CaptureProgress(
    val completedSteps: Int,
    val totalSteps: Int
) {
    val fraction: Float
        get() = if (totalSteps == 0) 0f else completedSteps.toFloat() / totalSteps.toFloat()
}
