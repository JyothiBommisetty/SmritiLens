package com.smritilens.re_lens.feature.recognition

import com.smritilens.re_lens.core.ai.models.RecognizedPerson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BestRecognizedPersonIdTest {

    @Test
    fun `single recognized person returns its personId`() {
        val person = recognizedPerson(personId = "person-1", confidence = 0.9f)

        assertEquals("person-1", bestRecognizedPersonId(listOf(person)))
    }

    @Test
    fun `multiple recognized people returns highest-confidence personId`() {
        val lowConfidence = recognizedPerson(personId = "person-1", confidence = 0.6f)
        val highConfidence = recognizedPerson(personId = "person-2", confidence = 0.95f)

        assertEquals("person-2", bestRecognizedPersonId(listOf(lowConfidence, highConfidence)))
    }

    @Test
    fun `empty recognized list returns null`() {
        assertNull(bestRecognizedPersonId(emptyList()))
    }

    @Test
    fun `unknown result does not fabricate a personId`() {
        assertNull(bestRecognizedPersonId(emptyList()))
    }

    private fun recognizedPerson(personId: String, confidence: Float): RecognizedPerson =
        RecognizedPerson(
            personId = personId,
            name = "Person",
            relationship = "Friend",
            confidenceScore = confidence,
            captureAngle = null
        )
}
