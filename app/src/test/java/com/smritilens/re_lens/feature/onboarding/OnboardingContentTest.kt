package com.smritilens.re_lens.feature.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests for the static [OnboardingUiState.Content] model that backs
 * the Onboarding screen.
 */
class OnboardingContentTest {

    @Test
    fun defaultContent_hasTheThreeCoreFeaturesInOrder() {
        val content = OnboardingUiState.Content.default()

        assertEquals(
            listOf("Who Is This?", "Remember moments", "Get help fast"),
            content.items.map { it.title }
        )
    }

    @Test
    fun defaultContent_hasNoBlankFields() {
        val content = OnboardingUiState.Content.default()

        assertFalse(content.introTitle.isBlank())
        assertFalse(content.introBody.isBlank())
        assertFalse(content.privacyNote.isBlank())
        content.items.forEach { item ->
            assertFalse(item.title.isBlank())
            assertFalse(item.description.isBlank())
        }
    }

    @Test
    fun defaultContent_privacyNoteIsLocalOnly() {
        val content = OnboardingUiState.Content.default()

        assertTrue(content.privacyNote.contains("this device"))
        assertTrue(content.privacyNote.contains("no account", ignoreCase = true))
        assertTrue(content.privacyNote.contains("no internet", ignoreCase = true))
    }

    @Test
    fun defaultContent_describesOnlyExistingCapabilities() {
        val content = OnboardingUiState.Content.default()
        val capabilityKeywords = listOf(
            "who they are",
            "memory",
            "caregiver",
            "emergency",
            "recognize",
            "conversation"
        )

        content.items.forEach { item ->
            val description = item.description.lowercase()
            assertTrue(
                "Unexpected onboarding claim: ${item.description}",
                capabilityKeywords.any { description.contains(it) }
            )
        }
    }
}
