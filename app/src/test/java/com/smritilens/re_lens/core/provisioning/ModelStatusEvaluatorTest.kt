package com.smritilens.re_lens.core.provisioning

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelStatusEvaluatorTest {

    @Test
    fun absentModel_isMissing() {
        assertEquals(
            ModelStatus.MISSING,
            ModelStatusEvaluator.resolve(isConfigured = false, isInvalid = false, isLoaded = false)
        )
    }

    @Test
    fun presentButEmptyModel_isInvalid() {
        assertEquals(
            ModelStatus.INVALID,
            ModelStatusEvaluator.resolve(isConfigured = true, isInvalid = true, isLoaded = false)
        )
    }

    @Test
    fun presentUsableModel_isAvailable() {
        assertEquals(
            ModelStatus.AVAILABLE,
            ModelStatusEvaluator.resolve(isConfigured = true, isInvalid = false, isLoaded = false)
        )
    }

    @Test
    fun loadedModel_isReadyEvenWhenNotConfigured() {
        // Once the native runtime exists, the file-system check is irrelevant.
        assertEquals(
            ModelStatus.READY,
            ModelStatusEvaluator.resolve(isConfigured = false, isInvalid = false, isLoaded = true)
        )
    }

    @Test
    fun loadedModel_isReadyWhenInvalidFlagLingered() {
        assertEquals(
            ModelStatus.READY,
            ModelStatusEvaluator.resolve(isConfigured = true, isInvalid = true, isLoaded = true)
        )
    }

    @Test
    fun allFiveStatusesAreRepresented() {
        // LOADING is reserved for in-flight provisioning and is not produced by
        // resolve(), but every status must exist so the UI can render all of them.
        assertEquals(
            setOf(
                ModelStatus.MISSING,
                ModelStatus.INVALID,
                ModelStatus.AVAILABLE,
                ModelStatus.LOADING,
                ModelStatus.READY
            ),
            ModelStatus.values().toSet()
        )
        assertTrue(ModelStatus.values().size == 5)
    }
}
