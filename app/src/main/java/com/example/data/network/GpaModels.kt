package com.example.data.network

import kotlinx.serialization.Serializable

@Serializable
data class DiscrepancyWarning(
    val code: String,
    val resultId: String = "",
    val semesterLabel: String = "",
    val message: String,
)

@Serializable
data class EvaluatedCourseAttempt(
    val resultId: String = "",
    val institution: String = "",
    val academicYear: String = "",
    val semester: String = "",
    val semesterLabel: String = "",
    val courseCode: String,
    val courseName: String,
    val creditValue: Double = 0.0,
    val caMark: Double? = null,
    val examMark: Double? = null,
    val mark: Double? = null,
    val maxScore: Double? = null,
    val percentMark: Double? = null,
    val grade: String,
    val gradePoint: Double? = null,
    val qualityPoints: Double? = null,
    val earnsCredit: Boolean = false,
    val isWeak: Boolean = false,
    val weakReasons: List<String> = emptyList(),
    val orderKey: String = "",
)

@Serializable
data class SemesterGpaSummary(
    val resultId: String,
    val institution: String = "",
    val academicYear: String = "",
    val semester: String = "",
    val label: String = "",
    val gpa: Double? = null,
    val cumulativeGpa: Double? = null,
    val totalGradePoints: Double = 0.0,
    val creditsAttempted: Double = 0.0,
    val creditsForGpa: Double = 0.0,
    val creditsEarned: Double = 0.0,
    val printedGpa: Double? = null,
    val printedGpaText: String? = null,
    val printedCreditsEarned: Double? = null,
    val warnings: List<DiscrepancyWarning> = emptyList(),
    val courses: List<EvaluatedCourseAttempt> = emptyList(),
)

@Serializable
data class WeakCourseItem(
    val courseCode: String,
    val courseName: String,
    val semesterLabel: String = "",
    val creditValue: Double = 0.0,
    val caMark: Double? = null,
    val examMark: Double? = null,
    val mark: Double? = null,
    val maxScore: Double? = null,
    val percentMark: Double? = null,
    val grade: String,
    val gradePoint: Double? = null,
    val earnsCredit: Boolean = false,
    val reasons: List<String> = emptyList(),
)

@Serializable
data class ResitItem(
    val courseCode: String,
    val courseName: String,
    val creditValue: Double = 0.0,
    val lastSemesterLabel: String = "",
    val latestGrade: String,
    val latestMark: Double? = null,
    val latestCaMark: Double? = null,
    val latestExamMark: Double? = null,
    val attemptCount: Int = 1,
    val earnsCreditNow: Boolean = false,
    val effectiveStatus: String = "pending",
    val savedStatus: String? = null,
    val autoPassed: Boolean = false,
    val note: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class TargetGpaRequest(
    val currentCredits: Double,
    val currentGradePoints: Double,
    val targetGpa: Double,
    val nextSemesterCredits: Double,
    val maxGpa: Double,
)

@Serializable
data class TargetGpaResult(
    val possible: Boolean = false,
    val alreadyAchieved: Boolean = false,
    val neededGpa: Double? = null,
    val neededQualityPoints: Double? = null,
    val maxGpa: Double = 4.0,
    val message: String = "",
)

@Serializable
data class TargetGpaResponse(
    val target: TargetGpaResult,
)

@Serializable
data class ResitUpdateRequest(
    val status: String,
    val note: String? = null,
)

@Serializable
data class SavedResitRecord(
    val courseCode: String,
    val status: String,
    val note: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class ResitUpdateResponse(
    val resit: SavedResitRecord,
)

@Serializable
data class CourseMarkChartPoint(
    val courseCode: String,
    val courseName: String,
    val semesterLabel: String = "",
    val mark: Double? = null,
    val percentMark: Double? = null,
    val maxScore: Double? = null,
    val caMark: Double? = null,
    val examMark: Double? = null,
    val grade: String = "",
    val earnsCredit: Boolean = false,
    val isWeak: Boolean = false,
)

@Serializable
data class GpaScaleConfig(
    val id: String? = null,
    val name: String = "",
    val scaleType: String = "letter",
    val maxScore: Double? = null,
    val letterGrades: List<String> = emptyList(),
    val gradePoints: Map<String, Double> = emptyMap(),
    val gradeEarnsCredit: Map<String, Boolean> = emptyMap(),
)

@Serializable
data class ScaleGpaReport(
    val scale: GpaScaleConfig = GpaScaleConfig(),
    val maxGpa: Double? = null,
    val retakePolicy: String = "all_attempts",
    val weakCourseThreshold: Double = 50.0,
    val cumulativeGpa: Double? = null,
    val totalGradePoints: Double = 0.0,
    val cumulativeCreditsAttempted: Double = 0.0,
    val cumulativeCreditsForGpa: Double = 0.0,
    val cumulativeCreditsEarned: Double = 0.0,
    val unmappedCourses: List<String> = emptyList(),
    val semesters: List<SemesterGpaSummary> = emptyList(),
    val courseMarks: List<CourseMarkChartPoint> = emptyList(),
    val weakCourses: List<WeakCourseItem> = emptyList(),
    val resits: List<ResitItem> = emptyList(),
    val warnings: List<DiscrepancyWarning> = emptyList(),
)

@Serializable
data class StudentGpaReport(
    val studentId: String,
    val retakePolicy: String = "all_attempts",
    val defaultWeakCourseThreshold: Double = 50.0,
    val weakCourseThreshold: Double = 50.0,
    val verifiedResultCount: Int = 0,
    val unverifiedResultCount: Int = 0,
    val reports: List<ScaleGpaReport> = emptyList(),
)

@Serializable
data class GpaEndpointResponse(
    val students: List<LinkedStudent> = emptyList(),
    val report: StudentGpaReport? = null,
)
