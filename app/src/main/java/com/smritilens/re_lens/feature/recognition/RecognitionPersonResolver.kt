package com.smritilens.re_lens.feature.recognition

import com.smritilens.re_lens.core.ai.models.RecognizedPerson

/**
 * Returns the personId of the highest-confidence recognized person, or null
 * when nothing was recognized. Unknown results therefore never fabricate a
 * personId.
 */
internal fun bestRecognizedPersonId(recognizedPeople: List<RecognizedPerson>): String? =
    recognizedPeople.maxByOrNull { it.confidenceScore }?.personId
