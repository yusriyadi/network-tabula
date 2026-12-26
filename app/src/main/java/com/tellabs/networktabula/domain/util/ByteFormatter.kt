package com.tellabs.networktabula.domain.util

import java.util.Locale

/**
 * Decimal (SI, base 1000) byte formatter consistent with PRD FR-02.
 */
object ByteFormatter {
    private const val KB = 1_000L
    private const val MB = 1_000_000L
    private const val GB = 1_000_000_000L

    fun format(bytes: Long): String {
        val safeBytes = bytes.coerceAtLeast(0L)
        return when {
            safeBytes < KB -> "$safeBytes B"
            safeBytes < MB -> String.format(Locale.US, "%.1f KB", safeBytes.toDouble() / KB)
            safeBytes < GB -> String.format(Locale.US, "%.2f MB", safeBytes.toDouble() / MB)
            else -> String.format(Locale.US, "%.2f GB", safeBytes.toDouble() / GB)
        }
    }
}
