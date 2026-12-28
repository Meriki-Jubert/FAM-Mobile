package com.example.data.network

import kotlinx.serialization.Serializable

/**
 * Notification API models strictly matching src/types.ts in the FAMS server.
 */
@Serializable
data class NotificationDTO(
    val id: String,
    val eventType: String = "",
    val title: String = "",
    val message: String = "",
    val targetTab: String? = null,
    val relatedStudentId: String? = null,
    val relatedResultId: String? = null,
    val isRead: Boolean = false,
    val readAt: String? = null,
    val createdAt: String = "",
)

@Serializable
data class NotificationsListResponse(
    val notifications: List<NotificationDTO> = emptyList(),
    val unreadCount: Int = 0,
)

@Serializable
data class MarkAllReadResponse(
    val ok: Boolean = true,
    val updated: Int = 0,
)

@Serializable
data class SimpleOkResponse(
    val ok: Boolean = true,
)
