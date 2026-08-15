package com.smritilens.re_lens.core.storage

import java.util.Locale

/**
 * Deterministic byte-to-string formatting for the Storage screen.
 *
 * Pure JVM and locale-safe ([Locale.ROOT] everywhere) so every output is
 * reproducible and testable. Rules:
 *
 *  - 0 bytes and negative inputs → `"0 B"`
 *  - `B` is an integer; `KB`, `MB`, `GB` carry exactly one decimal place.
 */
object StorageBytesFormatter {

    private val UNITS = arrayOf("B", "KB", "MB", "GB")

    fun format(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        var value = bytes.toDouble()
        var unitIndex = 0
        while (value >= 1024.0 && unitIndex < UNITS.lastIndex) {
            value /= 1024.0
            unitIndex++
        }
        val unit = UNITS[unitIndex]
        return if (unitIndex == 0) {
            "${bytes} B"
        } else {
            String.format(Locale.ROOT, "%.1f $unit", value)
        }
    }
}
