package com.smritilens.re_lens.core.ai.models

data class UnknownPerson(
    val unknownPersonId: String,
    val snapshotPath: String,
    val faceEmbedding: FloatArray,
    val confidenceScore: Float,
    val contextKeywords: List<String>
)
