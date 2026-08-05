package com.smritilens.re_lens.core.ai.models

data class RecognitionResult(
    val snapshotPath: String,
    val recognizedPeople: List<RecognizedPerson>,
    val unknownPeople: List<UnknownPerson>
)
