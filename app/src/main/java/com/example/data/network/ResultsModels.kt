package com.example.data.network

import kotlinx.serialization.Serializable

@Serializable
data class ExtractionFlag(
    val code: String,
    val severity: String = "warning",
    val message: String,
    val field: String? = null,
)

@Serializable
data class ExtractedCourseRow(
    val courseCode: String? = null,
    val courseName: String? = null,
    val creditValue: Double? = null,
    val caMark: Double? = null,
    val examMark: Double? = null,
    val finalMark: Double? = null,
    val grade: String? = null,
    val flags: List<ExtractionFlag> = emptyList(),
)

@Serializable
data class PdfExtractionResult(
    val status: String = "failed",
    val source: String = "local_pdfjs",
    val message: String = "",
    val academicYear: String? = null,
    val semester: String? = null,
    val attemptedCredits: Double? = null,
    val creditsEarned: Double? = null,
    val printedGpa: Double? = null,
    val printedGpaText: String? = null,
    val recomputedGpa: Double? = null,
    val rows: List<ExtractedCourseRow> = emptyList(),
    val flags: List<ExtractionFlag> = emptyList(),
    val pageCount: Int = 0,
    val extractedCharCount: Int = 0,
    val extractedAt: String = "",
    val aiProviderName: String? = null,
    val aiProviderType: String? = null,
    val aiModel: String? = null,
    val usedFallback: Boolean? = null,
    val redactionCount: Int? = null,
)

@Serializable
data class AiFirstExtractionMetadata(
    val providerName: String? = null,
    val providerType: String? = null,
    val model: String? = null,
    val usedFallback: Boolean = false,
    val usedLocalBackup: Boolean = false,
    val requiresConsentForScanned: Boolean = false,
    val redactionCount: Int = 0,
    val note: String? = null,
)

@Serializable
data class StudentScaleAssignment(
    val studentId: String,
    val studentUsername: String = "",
    val studentDisplayName: String = "",
    val gradingScaleId: String? = null,
    val gradingScaleName: String? = null,
    val scaleType: String? = null,
    val maxScore: Double? = null,
    val letterGrades: List<String> = emptyList(),
    val gradePoints: Map<String, Double> = emptyMap(),
    val gradeEarnsCredit: Map<String, Boolean> = emptyMap(),
    val assignedAt: String? = null,
)

@Serializable
data class MyScaleResponse(
    val scale: StudentScaleAssignment? = null,
)

@Serializable
data class ExtractionCapabilitiesResponse(
    val aiFallbackEnabled: Boolean = false,
    val hasPdfCapable: Boolean = false,
    val providerCount: Int = 0,
)

@Serializable
data class ResultCurrentDocument(
    val id: String,
    val originalFilename: String,
    val fileSizeBytes: Long = 0L,
    val sha256Hash: String = "",
    val versionNumber: Int = 1,
    val uploadedAt: String = "",
    val uploadedByUsername: String? = null,
)

@Serializable
data class ResultDocument(
    val id: String,
    val resultId: String,
    val studentId: String,
    val uploadedBy: String? = null,
    val uploadedByUsername: String? = null,
    val originalFilename: String,
    val storedFilename: String = "",
    val mimeType: String = "application/pdf",
    val fileSizeBytes: Long = 0L,
    val sha256Hash: String = "",
    val versionNumber: Int = 1,
    val isActive: Boolean = true,
    val replacedAt: String? = null,
    val deletedAt: String? = null,
    val uploadedAt: String = "",
)

@Serializable
data class ResultGrade(
    val id: String,
    val resultId: String,
    val courseCode: String,
    val courseName: String,
    val creditValue: Double,
    val caMark: Double? = null,
    val examMark: Double? = null,
    val mark: Double? = null,
    val grade: String,
    val flags: List<ExtractionFlag> = emptyList(),
    val sortOrder: Int = 0,
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class AcademicResultSummary(
    val id: String,
    val studentId: String,
    val studentUsername: String = "",
    val studentDisplayName: String = "",
    val institution: String,
    val academicYear: String,
    val semester: String,
    val status: String = "unverified",
    val verifiedAt: String? = null,
    val verifiedByUsername: String? = null,
    val deletedAt: String? = null,
    val gradingScaleId: String? = null,
    val gradingScaleName: String? = null,
    val gradingScaleType: String? = null,
    val gradingScaleMaxScore: Double? = null,
    val gradingScaleLetterGrades: List<String> = emptyList(),
    val gradingScaleGradePoints: Map<String, Double> = emptyMap(),
    val attemptedCredits: Double? = null,
    val creditsEarned: Double? = null,
    val printedGpa: Double? = null,
    val printedGpaText: String? = null,
    val recomputedGpa: Double? = null,
    val gpaMismatchFlag: ExtractionFlag? = null,
    val extractionStatus: String = "none",
    val extractionSource: String? = null,
    val extractionSummary: PdfExtractionResult? = null,
    val gradeCount: Int = 0,
    val currentDocument: ResultCurrentDocument? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class AcademicResultDetail(
    val id: String,
    val studentId: String,
    val studentUsername: String = "",
    val studentDisplayName: String = "",
    val institution: String,
    val academicYear: String,
    val semester: String,
    val status: String = "unverified",
    val verifiedAt: String? = null,
    val verifiedByUsername: String? = null,
    val deletedAt: String? = null,
    val gradingScaleId: String? = null,
    val gradingScaleName: String? = null,
    val gradingScaleType: String? = null,
    val gradingScaleMaxScore: Double? = null,
    val gradingScaleLetterGrades: List<String> = emptyList(),
    val gradingScaleGradePoints: Map<String, Double> = emptyMap(),
    val attemptedCredits: Double? = null,
    val creditsEarned: Double? = null,
    val printedGpa: Double? = null,
    val printedGpaText: String? = null,
    val recomputedGpa: Double? = null,
    val gpaMismatchFlag: ExtractionFlag? = null,
    val extractionStatus: String = "none",
    val extractionSource: String? = null,
    val extractionSummary: PdfExtractionResult? = null,
    val gradeCount: Int = 0,
    val currentDocument: ResultCurrentDocument? = null,
    val grades: List<ResultGrade> = emptyList(),
    val documents: List<ResultDocument> = emptyList(),
    val flags: List<ExtractionFlag> = emptyList(),
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class ResultsListResponse(
    val results: List<AcademicResultSummary> = emptyList(),
)

@Serializable
data class ResultDetailResponse(
    val result: AcademicResultDetail,
    val aiFallbackEnabled: Boolean = false,
    val aiHasPdfCapable: Boolean = false,
    val aiExtraction: AiFirstExtractionMetadata? = null,
)

@Serializable
data class GradeMutationResponse(
    val result: AcademicResultDetail,
    val grade: ResultGrade? = null,
)

@Serializable
data class GradeInputRequest(
    val courseCode: String,
    val courseName: String,
    val creditValue: Double,
    val caMark: Double? = null,
    val examMark: Double? = null,
    val mark: Double? = null,
    val grade: String,
)

@Serializable
data class SummaryUpdateRequest(
    val academicYear: String? = null,
    val semester: String? = null,
    val attemptedCredits: Double? = null,
    val creditsEarned: Double? = null,
    val printedGpaText: String? = null,
)

@Serializable
data class AiExtractRequest(
    val confirmed: Boolean = true,
)

@Serializable
data class ResultCommentDTO(
    val id: String,
    val resultId: String,
    val studentId: String,
    val parentCommentId: String? = null,
    val authorUserId: String,
    val authorUsername: String,
    val authorDisplayName: String,
    val authorRole: String,
    val body: String,
    val createdAt: String,
)

@Serializable
data class CommentsListResponse(
    val comments: List<ResultCommentDTO> = emptyList(),
)

@Serializable
data class CommentMutationResponse(
    val comment: ResultCommentDTO,
)

@Serializable
data class CommentInputRequest(
    val body: String,
    val parentCommentId: String? = null,
)
