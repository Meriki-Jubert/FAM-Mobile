package com.example

import com.example.data.network.DashboardPayload
import com.example.data.network.UserRole
import com.example.data.preferences.ServerUrlNormalizer
import com.example.ui.navigation.FamsRoutes
import com.example.ui.navigation.RoleTabs
import com.example.ui.util.FormatUtils
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FamsA1UnitTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    @Test
    fun serverUrlNormalizer_acceptsAndNormalizesHttpsUrls() {
        assertEquals(
            "https://192.168.1.60:8443",
            ServerUrlNormalizer.normalizeAndValidate("  https://192.168.1.60:8443/  "),
        )
        assertEquals(
            "https://fams.local",
            ServerUrlNormalizer.normalizeAndValidate("HTTPS://fams.local///"),
        )
    }

    @Test
    fun serverUrlNormalizer_rejectsInvalidOrCleartextUrls() {
        assertNull(ServerUrlNormalizer.normalizeAndValidate("http://192.168.1.60:8443"))
        assertNull(ServerUrlNormalizer.normalizeAndValidate("192.168.1.60:8443"))
        assertNull(ServerUrlNormalizer.normalizeAndValidate(""))
        assertNull(ServerUrlNormalizer.normalizeAndValidate("https://"))
        assertNull(ServerUrlNormalizer.normalizeAndValidate("https://192.168.1.60:99999"))
        assertNull(ServerUrlNormalizer.normalizeAndValidate("https://user:pass@192.168.1.60:8443"))
        assertNull(ServerUrlNormalizer.normalizeAndValidate("https://192.168.1.60:8443?a=1"))
    }

    @Test
    fun roleTabs_matchExactFiveTabContract() {
        assertEquals(
            listOf(FamsRoutes.OVERVIEW, FamsRoutes.STUDY, FamsRoutes.USERS, FamsRoutes.AUDIT, FamsRoutes.ACCOUNT),
            RoleTabs.forRole(UserRole.ADMIN).map { it.route },
        )
        assertEquals(
            listOf(FamsRoutes.OVERVIEW, FamsRoutes.RESULTS, FamsRoutes.STUDY, FamsRoutes.HISTORY, FamsRoutes.ACCOUNT),
            RoleTabs.forRole(UserRole.PARENT).map { it.route },
        )
        assertEquals(
            listOf(FamsRoutes.OVERVIEW, FamsRoutes.RESULTS, FamsRoutes.GPA, FamsRoutes.STUDY, FamsRoutes.ACCOUNT),
            RoleTabs.forRole(UserRole.STUDENT).map { it.route },
        )
    }

    @Test
    fun dashboardParsing_ignoresUnknownFieldsForParentPayload() {
        val raw = """
            {
              "role": "parent",
              "extraServerField": 42,
              "user": {
                "id": "u1",
                "username": "parent1",
                "displayName": "Grace",
                "role": "parent",
                "isActive": true,
                "mustChangePassword": false,
                "futureField": "ignored"
              },
              "linkedStudents": [],
              "childCards": [
                {
                  "studentId": "s1",
                  "username": "student1",
                  "displayName": "Daniel",
                  "relationship": "Son",
                  "isActive": true,
                  "lastLoginAt": "2026-12-27T18:30:00Z",
                  "gpa": {
                    "hasVerifiedGpa": true,
                    "latestGpa": 3.65,
                    "maxGpa": 4.0,
                    "trend": "up",
                    "unverifiedResultCount": 1
                  },
                  "study": {
                    "weekHours": 8.5,
                    "weeklyTargetHours": 12.0,
                    "goalPercent": 70.8,
                    "weekLabel": "This week"
                  },
                  "streak": {
                    "currentStreak": 5,
                    "longestStreak": 11,
                    "freezeAvailableThisWeek": true,
                    "todayQualified": true
                  },
                  "weakCourses": [
                    { "courseCode": "MTH201", "courseName": "Linear Algebra", "grade": "D+", "reasons": ["low_grade"] }
                  ],
                  "liveStatus": {
                    "studentId": "s1",
                    "displayName": "Daniel",
                    "username": "student1",
                    "status": "studying",
                    "courseCode": "CSC301",
                    "courseName": "Databases",
                    "elapsedSeconds": 125,
                    "checkinPending": false,
                    "extraLiveField": true
                  }
                }
              ]
            }
        """.trimIndent()

        val payload = json.decodeFromString<DashboardPayload.Parent>(raw)
        assertEquals("Grace", payload.user.displayName)
        assertEquals(1, payload.childCards.size)
        val child = payload.childCards.first()
        assertEquals("studying", child.liveStatus.status)
        assertEquals(125, child.liveStatus.elapsedSeconds)
        assertTrue(child.gpa.hasVerifiedGpa)
        assertNotNull(child.gpa.latestGpa)
    }

    @Test
    fun formatUtils_formatsExpectedOutputs() {
        assertEquals("02:05", FormatUtils.formatElapsed(125))
        assertEquals("1:01:05", FormatUtils.formatElapsed(3665))
        assertEquals("3.65", FormatUtils.formatGpa(3.65))
        assertEquals("8.5", FormatUtils.formatHours(8.5))
        assertEquals("12", FormatUtils.formatHours(12.0))
        assertEquals("2.0 MB", FormatUtils.formatBytes(2L * 1024L * 1024L))
    }
}
