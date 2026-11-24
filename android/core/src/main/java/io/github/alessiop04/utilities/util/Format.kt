package io.github.alessiop04.utilities.util

import java.util.Locale

object Format {
    private val italian = Locale.ITALY

    /** "640 kB", "12,3 MB", "1,25 GB" (unità decimali, come le mostra Android). */
    fun bytes(bytes: Long): String {
        if (bytes < 0) return "?"
        if (bytes < 1_000) return "$bytes B"
        if (bytes < 1_000_000) return "${(bytes + 500) / 1_000} kB"
        if (bytes < 1_000_000_000) {
            val mb = bytes / 1e6
            return if (mb < 100) String.format(italian, "%.1f MB", mb) else String.format(italian, "%.0f MB", mb)
        }
        return String.format(italian, "%.2f GB", bytes / 1e9)
    }

    /** "3:07", "1:02:03". */
    fun duration(seconds: Long): String {
        if (seconds < 0) return ""
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) String.format(italian, "%d:%02d:%02d", h, m, s) else String.format(italian, "%d:%02d", m, s)
    }

    /** Percentuale intera da una frazione 0..1. */
    fun percent(fraction: Float): String = "${(fraction.coerceIn(0f, 1f) * 100).toInt()}%"
}
