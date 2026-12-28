package com.example

import com.example.data.network.AiSendMessageResponse
import com.example.data.network.ApiFailure
import com.example.data.network.GpaEndpointResponse
import com.example.data.network.ResultDetailResponse
import com.example.data.network.ResultsListResponse
import com.example.ui.util.ApiErrorFormatter
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FamsA2UnitTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    @Test
    fun resultsParsing_ignoresUnknownKeysAndHandlesParentRedaction() {
        val raw = """
            {
              "results": [
                {
                  "id": "r1",
                  "studentId": "s1",
                  "studentUsername": "daniel",
                  "studentDisplayName": "Daniel",
                  "institution": "University of Buea",
                  "academicYear": "2025/2026",
                  "semester": "Semester 1",
                  "status": "verified",
                  "extractionStatus": "none",
                  "extractionSource": null,
                  "extractionSummary": null,
                  "gradeCount": 5,
                  "recomputedGpa": 3.52,
                  "futureField": "ignored"
                }
              ]
            }
        """.trimIndent()
        val parsed = json.decodeFromString<ResultsListResponse>(raw)
        assertEquals(1, parsed.results.size)
        assertEquals("University of Buea", parsed.results.first().institution)
        assertEquals("none", parsed.results.first().extractionStatus)
    }

    @Test
    fun resultDetailParsing_supportsGradesFlagsAndDocuments() {
        val raw = """
            {
              "result": {
                "id": "r1",
                "studentId": "s1",
                "institution": "UB",
                "academicYear": "2025/2026",
                "semester": "Semester 1",
                "status": "unverified",
                "grades": [
                  {
                    "id": "g1",
                    "resultId": "r1",
                    "courseCode": "CSC301",
                    "courseName": "Databases",
                    "creditValue": 4,
                    "caMark": 25,
                    "examMark": 52,
                    "mark": 77,
                    "grade": "B+",
                    "flags": [{ "code": "DUPLICATE_COURSE", "severity": "error", "message": "Duplicate course code." }]
                  }
                ],
                "documents": [],
                "flags": []
              },
              "aiFallbackEnabled": true,
              "aiHasPdfCapable": true
            }
        """.trimIndent()
        val parsed = json.decodeFromString<ResultDetailResponse>(raw)
        assertTrue(parsed.aiFallbackEnabled)
        assertEquals("DUPLICATE_COURSE", parsed.result.grades.first().flags.first().code)
    }

    @Test
    fun gpaParsing_handlesScaleReportsWeakCoursesAndResits() {
        val raw = """
            {
              "students": [{ "id": "s1", "username": "daniel", "displayName": "Daniel" }],
              "report": {
                "studentId": "s1",
                "verifiedResultCount": 2,
                "unverifiedResultCount": 1,
                "reports": [
                  {
                    "scale": { "name": "4.0 Scale", "scaleType": "letter", "letterGrades": ["A","B+","F"] },
                    "maxGpa": 4.0,
                    "cumulativeGpa": 3.45,
                    "totalGradePoints": 62.1,
                    "cumulativeCreditsAttempted": 18,
                    "cumulativeCreditsForGpa": 18,
                    "cumulativeCreditsEarned": 15,
                    "semesters": [
                      { "resultId": "r1", "semester": "Sem 1", "gpa": 3.4, "cumulativeGpa": 3.4 }
                    ],
                    "courseMarks": [
                      { "courseCode": "MTH201", "courseName": "Linear Algebra", "semesterLabel": "Sem 1", "percentMark": 42.0, "grade": "F", "isWeak": true }
                    ],
                    "weakCourses": [
                      { "courseCode": "MTH201", "courseName": "Linear Algebra", "grade": "F", "reasons": ["Failed"] }
                    ],
                    "resits": [
                      { "courseCode": "MTH201", "courseName": "Linear Algebra", "latestGrade": "F", "effectiveStatus": "pending" }
                    ],
                    "warnings": []
                  }
                ]
              }
            }
        """.trimIndent()
        val parsed = json.decodeFromString<GpaEndpointResponse>(raw)
        val report = requireNotNull(parsed.report)
        assertEquals(3.45, report.reports.first().cumulativeGpa ?: 0.0, 0.001)
        assertEquals("pending", report.reports.first().resits.first().effectiveStatus)
    }

    @Test
    fun aiMessageParsing_handlesLocalClarificationWithoutProvider() {
        val raw = """
            {
              "userMessage": { "id": "m1", "conversationId": "c1", "sender": "user", "content": "How is Sam?" },
              "assistantMessage": { "id": "m2", "conversationId": "c1", "sender": "assistant", "content": "Which child did you mean?", "isAiGenerated": false, "providerName": null },
              "usage": { "usedMessages": 2, "dailyLimit": 30, "remainingMessages": 28 },
              "provider": null,
              "needsClarification": true
            }
        """.trimIndent()
        val parsed = json.decodeFromString<AiSendMessageResponse>(raw)
        assertTrue(parsed.needsClarification)
        assertFalse(parsed.assistantMessage.isAiGenerated)
        assertEquals(28, parsed.usage?.remainingMessages)
    }

    @Test
    fun apiErrorFormatter_surfacesServerDuplicateAndLimitMessages() {
        assertEquals(
            "Course code CSC301 already exists on this result.",
            ApiErrorFormatter.format(ApiFailure.HttpError(409, "DUPLICATE_COURSE", "Course code CSC301 already exists on this result.")),
        )
        assertEquals(
            "Daily limit reached.",
            ApiErrorFormatter.format(ApiFailure.RateLimited(60, "Daily limit reached.")),
        )
    }
}
