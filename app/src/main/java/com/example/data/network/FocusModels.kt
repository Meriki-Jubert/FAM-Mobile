package com.example.data.network

import kotlinx.serialization.Serializable

/**
 * Focus API models strictly matching src/types.ts in the FAMS server.
 */
@Serializable
data class FocusCourseOption(
    val courseCode: String,
    val courseName: String,
    val creditValue: Double = 0.0,
    val source: String = "result",
    val semesterLabel: String = "",
    val grade: String? = null,
    val mark: Double? = null,
    val percentMark: Double? = null,
    val earnsCredit: Boolean? = null,
    val excluded: Boolean = false,
)

@Serializable
data class FocusGoals(
    val dailyTargetMinutes: Int = 60,
    val weeklyTargetMinutes: Int = 420,
    val updatedAt: String? = null,
)

@Serializable
data class FocusSessionDTO(
    val id: String,
    val studentId: String = "",
    val courseCode: String,
    val courseName: String,
    val creditValue: Double = 0.0,
    val source: String = "result",
    val status: String = "completed",
    val startedAt: String = "",
    val lastResumedAt: String? = null,
    val accumulatedSeconds: Int = 0,
    val durationSeconds: Int = 0,
    val liveElapsedSeconds: Int = 0,
    val checkinPending: Boolean = false,
    val checkinPromptedAt: String? = null,
    val checkinDeadlineAt: String? = null,
    val nextCheckinAt: String? = null,
    val capAt: String? = null,
    val pauseReason: String? = null,
    val endedAt: String? = null,
    val endReason: String? = null,
)

@Serializable
data class CourseFocusAggregation(
    val courseCode: String,
    val courseName: String,
    val todaySeconds: Int = 0,
    val weekSeconds: Int = 0,
    val monthSeconds: Int = 0,
    val sessionCount: Int = 0,
)

@Serializable
data class FocusPeriodTotals(
    val todaySeconds: Int = 0,
    val weekSeconds: Int = 0,
    val monthSeconds: Int = 0,
    val dayLabel: String = "",
    val weekLabel: String = "",
    val monthLabel: String = "",
    val courses: List<CourseFocusAggregation> = emptyList(),
)

@Serializable
data class CourseStudySuggestion(
    val courseCode: String,
    val courseName: String,
    val creditValue: Double = 0.0,
    val grade: String? = null,
    val factor: Double = 0.5,
    val rawSuggestedHours: Double = 0.0,
    val suggestedHours: Double = 0.0,
    val trimmedHours: Double = 0.0,
    val currentWeekHours: Double = 0.0,
    val isWeak: Boolean = false,
    val excluded: Boolean = false,
    val reason: String = "",
)

@Serializable
data class FocusSuggestionSummary(
    val rawTotalHours: Double = 0.0,
    val totalSuggestedHours: Double = 0.0,
    val targetWeeklyHours: Double = 0.0,
    val maxWeeklyHours: Double = 21.0,
    val wasCapped: Boolean = false,
    val belowTarget: Boolean = false,
    val excludedCount: Int = 0,
)

@Serializable
data class FocusLastNotice(
    val code: String = "",
    val message: String = "",
    val at: String = "",
)

@Serializable
data class StudentFocusReport(
    val studentId: String = "",
    val timezone: String = "Africa/Douala",
    val serverNow: String = "",
    val goals: FocusGoals = FocusGoals(),
    val activeSession: FocusSessionDTO? = null,
    val lastNotice: FocusLastNotice? = null,
    val courses: List<FocusCourseOption> = emptyList(),
    val report: FocusPeriodTotals = FocusPeriodTotals(),
    val suggestions: List<CourseStudySuggestion> = emptyList(),
    val suggestionSummary: FocusSuggestionSummary = FocusSuggestionSummary(),
    val recentSessions: List<FocusSessionDTO> = emptyList(),
    val deletedSessionCount: Int = 0,
)

@Serializable
data class FocusEndpointResponse(
    val students: List<LinkedStudent> = emptyList(),
    val liveStatuses: List<StudentLiveStatus> = emptyList(),
    val data: StudentFocusReport? = null,
)

@Serializable
data class AddFocusCourseRequest(
    val courseCode: String,
    val courseName: String,
    val creditValue: Double = 0.0,
    val semesterLabel: String? = null,
)

@Serializable
data class AddFocusCourseResponse(
    val course: FocusCourseOption,
)

@Serializable
data class ExcludeFocusCourseRequest(
    val excluded: Boolean,
)

@Serializable
data class ExcludeFocusCourseResponse(
    val courseCode: String = "",
    val excluded: Boolean = false,
)

@Serializable
data class UpdateFocusGoalsRequest(
    val dailyTargetMinutes: Int,
    val weeklyTargetMinutes: Int,
)

@Serializable
data class UpdateFocusGoalsResponse(
    val goals: FocusGoals,
)

@Serializable
data class StartFocusSessionRequest(
    val courseCode: String,
    val courseName: String,
    val creditValue: Double = 0.0,
    val source: String = "result",
)

@Serializable
data class FocusSessionResponse(
    val session: FocusSessionDTO,
    val autoEvent: String? = null,
    val autoStopped: Boolean = false,
    val timedOut: Boolean = false,
)

@Serializable
data class DeleteFocusSessionResponse(
    val ok: Boolean = true,
)
