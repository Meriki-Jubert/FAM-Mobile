package com.example.data.network

import kotlinx.serialization.Serializable

@Serializable
data class AiUsageStatus(
    val dateKey: String = "",
    val usedMessages: Int = 0,
    val dailyLimit: Int = 30,
    val remainingMessages: Int = 30,
    val pdfReadsToday: Int = 0,
)

@Serializable
data class AiAvailabilityProvider(
    val name: String = "",
    val providerType: String = "",
    val model: String = "",
    val supportsVision: Boolean = false,
)

@Serializable
data class AiAvailabilitySummary(
    val available: Boolean = false,
    val hasVision: Boolean = false,
    val hasPdfCapable: Boolean = false,
    val providerCount: Int = 0,
    val providers: List<AiAvailabilityProvider> = emptyList(),
)

@Serializable
data class ParentAliasLegendItem(
    val label: String,
    val studentId: String,
    val displayName: String,
    val firstName: String? = null,
)

@Serializable
data class AiStatusResponse(
    val availability: AiAvailabilitySummary = AiAvailabilitySummary(),
    val usage: AiUsageStatus = AiUsageStatus(),
    val noticeAcknowledged: Boolean = false,
    val childLegend: List<ParentAliasLegendItem> = emptyList(),
)

@Serializable
data class AiAcknowledgeNoticeResponse(
    val noticeAcknowledged: Boolean = true,
    val acknowledgedAt: String? = null,
)

@Serializable
data class AiConversationDTO(
    val id: String,
    val title: String,
    val role: String,
    val tutorMode: String? = null,
    val messageCount: Int = 0,
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class AiMessageDTO(
    val id: String,
    val conversationId: String,
    val sender: String,
    val content: String,
    val tutorMode: String? = null,
    val hasImage: Boolean = false,
    val noteIds: List<String> = emptyList(),
    val providerName: String? = null,
    val providerType: String? = null,
    val model: String? = null,
    val usedFallback: Boolean = false,
    val isAiGenerated: Boolean = true,
    val createdAt: String = "",
)

@Serializable
data class AiConversationsListResponse(
    val conversations: List<AiConversationDTO> = emptyList(),
)

@Serializable
data class AiCreateConversationRequest(
    val title: String? = null,
    val tutorMode: String? = null,
)

@Serializable
data class AiConversationResponse(
    val conversation: AiConversationDTO,
)

@Serializable
data class AiConversationDetailResponse(
    val conversation: AiConversationDTO,
    val messages: List<AiMessageDTO> = emptyList(),
)

@Serializable
data class AiSendMessageRequest(
    val message: String,
    val studentId: String? = null,
)

@Serializable
data class AiProviderMeta(
    val name: String = "",
    val type: String = "",
    val model: String = "",
    val usedFallback: Boolean = false,
)

@Serializable
data class AiSendMessageResponse(
    val userMessage: AiMessageDTO,
    val assistantMessage: AiMessageDTO,
    val usage: AiUsageStatus? = null,
    val provider: AiProviderMeta? = null,
    val needsClarification: Boolean = false,
    val childLegend: List<ParentAliasLegendItem> = emptyList(),
)
