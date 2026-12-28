package com.example

import com.example.data.network.FocusEndpointResponse
import com.example.data.network.FocusSessionDTO
import com.example.data.network.NotificationsListResponse
import com.example.focus.FocusClockUtils
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FamsA3UnitTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    @Test
    fun focusParsing_handlesRunningCheckinPendingSuggestionsAndUnknownKeys() {
        val raw = """
            {
              "students": [],
              "liveStatuses": [
                {
                  "studentId": "s1",
                  "displayName": "Alex",
                  "username": "alex1",
                  "status": "studying",
                  "courseCode": "CSC301",
                  "courseName": "Algorithms",
                  "elapsedSeconds": 2705,
                  "checkinPending": true,
                  "futureField": "ignored"
                }
              ],
              "data": {
                "studentId": "s1",
                "timezone": "Africa/Douala",
                "serverNow": "2026-12-28T12:00:00Z",
                "goals": { "dailyTargetMinutes": 90, "weeklyTargetMinutes": 600, "updatedAt": null },
                "activeSession": {
                  "id": "fs1",
                  "studentId": "s1",
                  "courseCode": "CSC301",
                  "courseName": "Algorithms",
                  "creditValue": 3,
                  "source": "result",
                  "status": "running",
                  "startedAt": "2026-12-28T11:15:00Z",
                  "lastResumedAt": "2026-12-28T11:15:00Z",
                  "accumulatedSeconds": 0,
                  "durationSeconds": 0,
                  "liveElapsedSeconds": 2705,
                  "checkinPending": true,
                  "checkinPromptedAt": "2026-12-28T12:00:00Z",
                  "checkinDeadlineAt": "2026-12-28T12:05:00Z",
                  "nextCheckinAt": "2026-12-28T12:00:00Z",
                  "capAt": "2026-12-28T14:15:00Z"
                },
                "lastNotice": {
                  "code": "auto_3h",
                  "message": "Stopped at 3h",
                  "at": "2026-12-27T18:00:00Z"
                },
                "courses": [
                  { "courseCode": "CSC301", "courseName": "Algorithms", "creditValue": 3, "source": "result", "excluded": false }
                ],
                "report": {
                  "todaySeconds": 2705,
                  "weekSeconds": 5400,
                  "monthSeconds": 10800,
                  "dayLabel": "Today",
                  "weekLabel": "This Week",
                  "monthLabel": "Dec 2026",
                  "courses": []
                },
                "suggestions": [
                  {
                    "courseCode": "CSC301",
                    "courseName": "Algorithms",
                    "creditValue": 3,
                    "grade": "F",
                    "factor": 1.0,
                    "rawSuggestedHours": 3.0,
                    "suggestedHours": 3.0,
                    "trimmedHours": 0.0,
                    "currentWeekHours": 1.5,
                    "isWeak": true,
                    "excluded": false,
                    "reason": "F, 3 credits × 1.0 = 3h"
                  }
                ],
                "suggestionSummary": {
                  "rawTotalHours": 3.0,
                  "totalSuggestedHours": 3.0,
                  "targetWeeklyHours": 10.0,
                  "maxWeeklyHours": 21.0,
                  "wasCapped": false,
                  "belowTarget": false,
                  "excludedCount": 0
                },
                "recentSessions": [],
                "deletedSessionCount": 1
              }
            }
        """.trimIndent()

        val parsed = json.decodeFromString<FocusEndpointResponse>(raw)
        val data = requireNotNull(parsed.data)
        assertTrue(data.activeSession?.checkinPending == true)
        assertEquals("CSC301", data.suggestions.first().courseCode)
        assertEquals("auto_3h", data.lastNotice?.code)
        assertEquals(1, data.deletedSessionCount)
        assertEquals(2705, parsed.liveStatuses.first().elapsedSeconds)
    }

    @Test
    fun notificationsParsingAndBadgeFormatting_capsAt99Plus() {
        val raw = """
            {
              "notifications": [
                {
                  "id": "n1",
                  "eventType": "comment_new",
                  "title": "New comment",
                  "message": "Parent commented on Sem 1",
                  "targetTab": "results",
                  "relatedStudentId": "s1",
                  "relatedResultId": "r1",
                  "isRead": false,
                  "createdAt": "2026-12-28T10:00:00Z"
                }
              ],
              "unreadCount": 104
            }
        """.trimIndent()

        val parsed = json.decodeFromString<NotificationsListResponse>(raw)
        assertEquals(1, parsed.notifications.size)
        assertFalse(parsed.notifications.first().isRead)
        assertEquals("99+", FocusClockUtils.formatUnreadBadge(parsed.unreadCount))
        assertEquals("12", FocusClockUtils.formatUnreadBadge(12))
        assertNull(FocusClockUtils.formatUnreadBadge(0))
    }

    @Test
    fun focusClockUtils_anchorsToServerElapsedAndCapsAtThreeHours() {
        val running = FocusSessionDTO(
            id = "fs1",
            courseCode = "MTH101",
            courseName = "Calculus",
            status = "running",
            liveElapsedSeconds = 10_790,
        )
        assertEquals(
            10_795,
            FocusClockUtils.computeLiveElapsedSeconds(running, syncedAtMonotonicMs = 1_000L, nowMonotonicMs = 6_000L),
        )
        assertEquals(
            FocusClockUtils.MAX_SESSION_SECONDS,
            FocusClockUtils.computeLiveElapsedSeconds(running, syncedAtMonotonicMs = 1_000L, nowMonotonicMs = 60_000L),
        )
        val paused = running.copy(status = "paused", liveElapsedSeconds = 500)
        assertEquals(
            500,
            FocusClockUtils.computeLiveElapsedSeconds(paused, syncedAtMonotonicMs = 1_000L, nowMonotonicMs = 60_000L),
        )
    }

    @Test
    fun mergeSeenIds_deduplicatesAndBoundsSetSize() {
        val existing = (1..200).map { "id_$it" }.toSet()
        val merged = FocusClockUtils.mergeSeenIds(existing, listOf("id_new_1", "id_new_2", "id_1"), maxSize = 200)
        assertEquals(200, merged.size)
        assertTrue("id_new_1" in merged)
        assertTrue("id_new_2" in merged)
    }
}
