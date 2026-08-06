package com.smritilens.re_lens.feature.faceRegistration

enum class FaceCaptureStep(
    val displayName: String,
    val instruction: String
) {
    FRONT(
        displayName = "Front",
        instruction = "Look directly at the camera and keep your face centered."
    ),
    LEFT(
        displayName = "Left",
        instruction = "Turn your face slightly left."
    ),
    RIGHT(
        displayName = "Right",
        instruction = "Turn your face slightly right."
    ),
    UP(
        displayName = "Up",
        instruction = "Tilt your head slightly up."
    ),
    DOWN(
        displayName = "Down",
        instruction = "Tilt your head slightly down."
    );

    companion object {
        val ALL: List<FaceCaptureStep> = listOf(FRONT, LEFT, RIGHT, UP, DOWN)
    }
}
