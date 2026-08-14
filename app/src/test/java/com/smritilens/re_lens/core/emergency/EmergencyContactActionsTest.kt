package com.smritilens.re_lens.core.emergency

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Pure-JVM tests for [EmergencyContactActions]. No Android types, no
 * mocking framework.
 */
class EmergencyContactActionsTest {

    @Test
    fun validPhone_returnsTelUri() {
        assertEquals("tel:5551234567", EmergencyContactActions.dialPhoneUri("5551234567"))
    }

    @Test
    fun punctuationIsStripped() {
        assertEquals(
            "tel:+15551234567",
            EmergencyContactActions.dialPhoneUri("+1 (555) 123-4567")
        )
        assertEquals("tel:5551234567", EmergencyContactActions.dialPhoneUri("555.123.4567"))
    }

    @Test
    fun leadingPlusIsPreserved() {
        assertEquals("tel:+442079460958", EmergencyContactActions.dialPhoneUri("+44 20 7946 0958"))
    }

    @Test
    fun null_returnsNull() {
        assertNull(EmergencyContactActions.dialPhoneUri(null))
    }

    @Test
    fun blank_returnsNull() {
        assertNull(EmergencyContactActions.dialPhoneUri(""))
        assertNull(EmergencyContactActions.dialPhoneUri("   "))
    }

    @Test
    fun nonDialableOnly_returnsNull() {
        assertNull(EmergencyContactActions.dialPhoneUri("() -."))
        assertNull(EmergencyContactActions.dialPhoneUri("abc"))
        assertNull(EmergencyContactActions.dialPhoneUri("+"))
    }

    @Test
    fun starAndHashArePreserved() {
        assertEquals("tel:123*45#6", EmergencyContactActions.dialPhoneUri("123*45#6"))
    }

    @Test
    fun idempotentNormalization() {
        val once = EmergencyContactActions.dialPhoneUri("+1 (555) 123-4567")
        val twice = EmergencyContactActions.dialPhoneUri(once)
        assertEquals("tel:+15551234567", once)
        assertEquals(once, twice)
    }
}
