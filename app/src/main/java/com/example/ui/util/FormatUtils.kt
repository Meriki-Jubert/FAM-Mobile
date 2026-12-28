package com.example.ui.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

object FormatUtils {
    private val doualaZone: ZoneId = ZoneId.of("Africa/Douala")
    private val dateTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d, yyyy · HH:mm", Locale.US)

    fun formatIsoTimestamp(iso: String?): String {
        if (iso.isNullOrBlank()) return "—"
        return try {
            val instant = Instant.parse(iso)
            dateTimeFormatter.format(instant.atZone(doualaZone))
        } catch (_: Exception) {
            iso.take(16).replace('T', ' ')
        }
    }

    fun formatBytes(bytes: Long?): String {
        if (bytes == null || bytes < 0) return "—"
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }

    fun formatHours(hours: Double): String {
        val rounded = (hours * 10.0).roundToInt() / 10.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", rounded)
        }
    }

    fun formatGpa(value: Double?): String =
        if (value == null) "—" else String.format(Locale.US, "%.2f", value)

    fun formatElapsed(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val h = safe / 3600
        val m = (safe % 3600) / 60
        val s = safe % 60
        return if (h > 0) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%02d:%02d", m, s)
        }
    }
}
