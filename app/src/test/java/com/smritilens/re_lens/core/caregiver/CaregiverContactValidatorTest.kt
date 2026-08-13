package com.smritilens.re_lens.core.caregiver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests for [CaregiverContactValidator]. Input is validated and
 * normalized without any Android or clock dependency, so assertions are
 * deterministic.
 */
class CaregiverContactValidatorTest {

    @Test
    fun blankName_isNameErrorAndInvalid() {
        val result = CaregiverContactValidator.validate("", "555-1212")

        assertTrue(result.nameError)
        assertNull(result.normalizedName)
        assertFalse(result.isValid)
    }

    @Test
    fun whitespaceOnlyName_isNameError() {
        val result = CaregiverContactValidator.validate("   ", "555-1212")

        assertTrue(result.nameError)
        assertNull(result.normalizedName)
    }

    @Test
    fun validName_hasNoNameError() {
        val result = CaregiverContactValidator.validate("Maya", "555-1212")

        assertFalse(result.nameError)
        assertEquals("Maya", result.normalizedName)
    }

    @Test
    fun name_isTrimmed() {
        val result = CaregiverContactValidator.validate("  Maya  ", "555-1212")

        assertEquals("Maya", result.normalizedName)
    }

    @Test
    fun name_internalWhitespaceRunsAreCollapsed() {
        val result = CaregiverContactValidator.validate("Maya   Devi  Rao", "555-1212")

        assertEquals("Maya Devi Rao", result.normalizedName)
    }

    @Test
    fun blankPhone_isOptional() {
        val result = CaregiverContactValidator.validate("Maya", "")

        assertFalse(result.phoneError)
        assertNull(result.normalizedPhone)
        assertTrue(result.isValid)
    }

    @Test
    fun whitespaceOnlyPhone_isOptional() {
        val result = CaregiverContactValidator.validate("Maya", "   ")

        assertFalse(result.phoneError)
        assertNull(result.normalizedPhone)
    }

    @Test
    fun nameOnly_phoneOptional_keepsName() {
        val result = CaregiverContactValidator.validate("Maya", "  ")

        assertEquals("Maya", result.normalizedName)
        assertNull(result.normalizedPhone)
        assertTrue(result.isValid)
    }

    @Test
    fun internationalPlusPhone_isAcceptedAndNormalized() {
        val result = CaregiverContactValidator.validate("Maya", "+91 98765 43210")

        assertFalse(result.phoneError)
        assertEquals("+919876543210", result.normalizedPhone)
    }

    @Test
    fun usFormats_areAcceptedAndNormalized() {
        val plusParens = CaregiverContactValidator.validate("Maya", "+1 (555) 555-0123")
        assertEquals("+15555550123", plusParens.normalizedPhone)

        val parens = CaregiverContactValidator.validate("Maya", "(555) 123-4567")
        assertEquals("5551234567", parens.normalizedPhone)

        val dashes = CaregiverContactValidator.validate("Maya", "555-1212")
        assertEquals("5551212", dashes.normalizedPhone)
    }

    @Test
    fun phone_isTrimmedBeforeNormalization() {
        val result = CaregiverContactValidator.validate("Maya", "  555-1212  ")

        assertEquals("5551212", result.normalizedPhone)
    }

    @Test
    fun clearlyInvalidPhone_isRejected() {
        listOf("abc", "!!!", "+-()", "---", "not a number").forEach { phone ->
            val result = CaregiverContactValidator.validate("Maya", phone)

            assertTrue("expected phoneError for '$phone'", result.phoneError)
            assertNull(result.normalizedPhone)
            assertFalse(result.isValid)
        }
    }

    @Test
    fun invalidPhone_stillReportsValidName() {
        val result = CaregiverContactValidator.validate("Maya", "abc")

        assertFalse(result.nameError)
        assertEquals("Maya", result.normalizedName)
        assertTrue(result.phoneError)
    }
}
