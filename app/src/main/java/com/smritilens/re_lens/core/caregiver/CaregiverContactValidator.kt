package com.smritilens.re_lens.core.caregiver

/**
 * Pure, deterministic validation and normalization for caregiver contact
 * input.
 *
 * Ground rules:
 * - The caregiver name is required. Leading/trailing whitespace is trimmed and
 *   runs of internal whitespace are collapsed to a single space.
 * - The phone is optional: blank input normalizes to `null`. Non-blank input
 *   is validated leniently for international numbers — a leading `+` is kept
 *   and every other non-digit character is stripped, so common formats such as
 *   `+91 98765 43210`, `+1 (555) 555-0123` and `555-1212` are accepted.
 * - Input that contains no digits at all (for example `abc`, `!!!` or `+-()`) is
 *   rejected as invalid rather than over-restricting legitimate formats.
 *
 * This object has no Android types and never reads the clock, so it is
 * JVM-testable.
 */
object CaregiverContactValidator {

    /**
     * Result of validating raw form input.
     *
     * @property normalizedName the trimmed, whitespace-collapsed name, or
     *   `null` when the name is blank.
     * @property normalizedPhone the normalized phone (leading `+` retained,
     *   other non-digits stripped), `null` when the phone was blank (optional)
     *   or invalid.
     */
    data class CaregiverContactValidation(
        val nameError: Boolean,
        val phoneError: Boolean,
        val normalizedName: String?,
        val normalizedPhone: String?
    ) {
        val isValid: Boolean
            get() = !nameError && !phoneError && normalizedName != null
    }

    fun validate(rawName: String, rawPhone: String): CaregiverContactValidation {
        val normalizedName = collapseWhitespace(rawName)

        val trimmedPhone = rawPhone.trim()
        val normalizedPhone: String?
        val phoneError: Boolean
        if (trimmedPhone.isEmpty()) {
            normalizedPhone = null
            phoneError = false
        } else {
            val candidate = normalizePhone(trimmedPhone)
            if (candidate == null) {
                normalizedPhone = null
                phoneError = true
            } else {
                normalizedPhone = candidate
                phoneError = false
            }
        }

        return CaregiverContactValidation(
            nameError = normalizedName.isEmpty(),
            phoneError = phoneError,
            normalizedName = normalizedName.takeIf { it.isNotEmpty() },
            normalizedPhone = normalizedPhone
        )
    }

    private fun collapseWhitespace(raw: String): String =
        raw.trim().split(WHITESPACE).joinToString(SEPARATOR) { it }

    private fun normalizePhone(raw: String): String? {
        val leadingPlus = raw.startsWith(PLUS)
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return null
        return if (leadingPlus) PLUS + digits else digits
    }

    private val WHITESPACE = Regex("\\s+")
    private const val PLUS = "+"
    private const val SEPARATOR = " "
}
