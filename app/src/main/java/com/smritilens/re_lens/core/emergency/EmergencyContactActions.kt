package com.smritilens.re_lens.core.emergency

/**
 * Pure, framework-free normalization for the emergency caregiver dial action.
 *
 * Converts a raw phone number into a safe `tel:` URI string, or `null` when
 * nothing dialable remains. This is normalization/safety only — it is not a
 * phone-number validator, and it never initiates a call.
 */
object EmergencyContactActions {

    /**
     * Returns a `tel:` URI string for [phone], or `null` when no dialable
     * content remains.
     *
     * Leading/trailing whitespace and an optional `tel:` prefix are tolerated.
     * Spaces, dashes, parentheses and dots are stripped; a single leading `+`
     * is preserved; digits, `*` and `#` are preserved; every other character
     * is dropped. Deterministic and idempotent.
     */
    fun dialPhoneUri(phone: String?): String? {
        if (phone.isNullOrBlank()) return null
        val candidate = phone.trim().removePrefix("tel:")
        val dialable = candidate.filter { it.isDigit() || it == '*' || it == '#' }
        if (dialable.isEmpty()) return null
        val leadingPlus = if (candidate.startsWith("+")) "+" else ""
        return "tel:$leadingPlus$dialable"
    }
}
