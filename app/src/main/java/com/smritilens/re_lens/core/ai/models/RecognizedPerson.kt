package com.smritilens.re_lens.core.ai.models

import com.smritilens.re_lens.core.model.CaptureAngle

data class RecognizedPerson(
    val personId: String,
    val name: String,
    val relationship: String,
    val confidenceScore: Float,
    val captureAngle: CaptureAngle?
)
