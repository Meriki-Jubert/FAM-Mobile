package com.example.focus

import com.example.data.network.FocusSessionDTO
import java.time.Instant

/**
 * Pure server-time display helpers for the Focus timer.
 * Server remains the single source of truth; the phone only smoothly interpolates
 * between server refreshes using a monotonic elapsedRealtime anchor.
 */
object FocusClockUtils {
    const val MAX_SESSION_SECONDS = 3 * 60 * 60

    fun parseIsoMs(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        return try {
            Instant.parse(iso).toEpochMilli()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Computes live elapsed seconds anchored to the server's reported liveElapsedSeconds
     * and the monotonic clock delta since that server response arrived.
     */
    fun computeLiveElapsedSeconds(
        session: FocusSessionDTO,
        syncedAtMonotonicMs: Long,
        nowMonotonicMs: Long,
    ): Int {
        val base = session.liveElapsedSeconds.coerceIn(0, MAX_SESSION_SECONDS)
        if (session.status != "running") return base
        val deltaSec = ((nowMonotonicMs - syncedAtMonotonicMs) / 1000L).toInt().coerceAtLeast(0)
        return (base + deltaSec).coerceIn(0, MAX_SESSION_SECONDS)
    }

    /**
     * Estimates seconds remaining until a server ISO timestamp using serverNow offset.
     */
    fun secondsUntilServerTimestamp(
        targetIso: String?,
        serverOffsetMs: Long,
        nowWallMs: Long,
    ): Int? {
        val targetMs = parseIsoMs(targetIso) ?: return null
        val estimatedServerNowMs = nowWallMs + serverOffsetMs
        return ((targetMs - estimatedServerNowMs) / 1000L).toInt().coerceAtLeast(0)
    }

    /**
     * Formats unread count badge for the top bar bell (> 99 displays "99+").
     */
    fun formatUnreadBadge(count: Int): String? = when {
        count <= 0 -> null
        count > 99 -> "99+"
        else -> count.toString()
    }

    /**
     * Deduplicates notification IDs while keeping a bounded set (most recent 200).
     */
    fun mergeSeenIds(existing: Set<String>, newIds: Collection<String>, maxSize: Int = 200): Set<String> {
        if (newIds.isEmpty()) return existing
        val combined = LinkedHashSet<String>(existing.size + newIds.size)
        combined.addAll(newIds)
        combined.addAll(existing)
        return combined.take(maxSize).toSet()
    }
}
