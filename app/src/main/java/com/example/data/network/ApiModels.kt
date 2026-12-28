package com.example.data.network

import kotlinx.serialization.Serializable

enum class UserRole(val wireValue: String) {
    ADMIN("admin"),
    PARENT("parent"),
    STUDENT("student");

    companion object {
        fun fromWire(value: String?): UserRole? =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) }
    }
}

@Serializable
data class ApiErrorResponse(
    val error: String? = null,
    val code: String? = null,
    val retryAfterSeconds: Int? = null,
)

@Serializable
data class HealthResponse(
    val status: String = "error",
    val service: String? = null,
    val database: String? = null,
    val timestamp: String? = null,
) {
    val isHealthy: Boolean
        get() = status.equals("ok", ignoreCase = true) && database.equals("connected", ignoreCase = true)
}

@Serializable
data class User(
    val id: String,
    val username: String,
    val displayName: String,
    val role: String,
    val isActive: Boolean = true,
    val mustChangePassword: Boolean = false,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val lastLoginAt: String? = null,
) {
    val userRole: UserRole?
        get() = UserRole.fromWire(role)
}

@Serializable
data class LoginRequest(
    val username: String,
    val password: String,
)

@Serializable
data class AuthSessionResponse(
    val user: User,
    val sessionExpiresAt: String? = null,
)

@Serializable
data class LogoutResponse(
    val ok: Boolean = true,
)

@Serializable
data class ChangePasswordRequest(
    val currentPassword: String,
    val newPassword: String,
)

@Serializable
data class ChangePasswordResponse(
    val user: User,
)

@Serializable
data class AdminStats(
    val totalUsers: Int = 0,
    val activeUsers: Int = 0,
    val disabledUsers: Int = 0,
    val admins: Int = 0,
    val parents: Int = 0,
    val students: Int = 0,
    val familyLinks: Int = 0,
    val activeSessions: Int = 0,
)

@Serializable
data class BackupStatus(
    val available: Boolean = false,
    val status: String = "none",
    val lastSuccessAt: String? = null,
    val lastAttemptAt: String? = null,
    val lastArchiveName: String? = null,
    val lastArchiveSizeBytes: Long? = null,
    val archiveCount: Int = 0,
    val retentionLimit: Int = 14,
    val lastError: String? = null,
)

@Serializable
data class LinkedParent(
    val id: String,
    val username: String,
    val displayName: String,
    val relationship: String? = null,
)

@Serializable
data class LinkedStudent(
    val id: String,
    val username: String,
    val displayName: String,
    val isActive: Boolean = true,
    val lastLoginAt: String? = null,
    val relationship: String? = null,
)

@Serializable
data class ChildGpa(
    val hasVerifiedGpa: Boolean = false,
    val latestGpa: Double? = null,
    val maxGpa: Double? = null,
    val scaleName: String? = null,
    val gpaPct: Double? = null,
    val latestSemesterLabel: String? = null,
    val previousSemesterLabel: String? = null,
    val trend: String = "none",
    val deltaGpa: Double? = null,
    val deltaPct: Double? = null,
    val unverifiedResultCount: Int = 0,
)

@Serializable
data class ChildStudy(
    val weekHours: Double = 0.0,
    val weeklyTargetHours: Double = 0.0,
    val goalPercent: Double = 0.0,
    val weekLabel: String = "",
)

@Serializable
data class ChildStreak(
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val freezeAvailableThisWeek: Boolean = false,
    val todayQualified: Boolean = false,
)

@Serializable
data class WeakCourse(
    val courseCode: String,
    val courseName: String,
    val grade: String,
    val reasons: List<String> = emptyList(),
)

@Serializable
data class StudentLiveStatus(
    val studentId: String = "",
    val displayName: String = "",
    val username: String = "",
    val status: String = "idle",
    val courseCode: String? = null,
    val courseName: String? = null,
    val elapsedSeconds: Int = 0,
    val checkinPending: Boolean = false,
    val pauseReason: String? = null,
    val startedAt: String? = null,
)

@Serializable
data class ChildCard(
    val studentId: String,
    val username: String,
    val displayName: String,
    val relationship: String? = null,
    val isActive: Boolean = true,
    val lastLoginAt: String? = null,
    val gpa: ChildGpa = ChildGpa(),
    val study: ChildStudy = ChildStudy(),
    val streak: ChildStreak = ChildStreak(),
    val weakCourses: List<WeakCourse> = emptyList(),
    val liveStatus: StudentLiveStatus = StudentLiveStatus(),
)

sealed class DashboardPayload {
    abstract val user: User

    @Serializable
    data class Admin(
        val role: String = "admin",
        override val user: User,
        val stats: AdminStats = AdminStats(),
        val backupStatus: BackupStatus = BackupStatus(),
    ) : DashboardPayload()

    @Serializable
    data class Student(
        val role: String = "student",
        override val user: User,
        val linkedParents: List<LinkedParent> = emptyList(),
    ) : DashboardPayload()

    @Serializable
    data class Parent(
        val role: String = "parent",
        override val user: User,
        val linkedStudents: List<LinkedStudent> = emptyList(),
        val childCards: List<ChildCard> = emptyList(),
    ) : DashboardPayload()
}
