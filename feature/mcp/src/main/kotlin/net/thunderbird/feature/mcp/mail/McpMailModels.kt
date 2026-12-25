package net.thunderbird.feature.mcp.mail

import kotlinx.serialization.Serializable

@Serializable
data class McpAccount(
    val id: String,
    val name: String?,
    val email: String,
)

@Serializable
data class McpFolder(
    val id: String,
    val accountId: String,
    val name: String,
    val type: String,
    val unreadCount: Int,
    val messageCount: Int,
)

@Serializable
data class McpMessageSummary(
    val id: String,
    val accountId: String,
    val folderId: String,
    val uid: String,
    val subject: String,
    val from: String,
    val date: Long?,
    val unread: Boolean,
    val preview: String,
)

@Serializable
data class McpAttachment(
    val name: String?,
    val mimeType: String?,
    val size: Long,
)

@Serializable
data class McpMessageDetail(
    val id: String,
    val accountId: String,
    val folderId: String,
    val uid: String,
    val subject: String,
    val from: String,
    val to: String,
    val cc: String,
    val date: Long?,
    val unread: Boolean,
    val bodyText: String,
    val attachments: List<McpAttachment>,
)

data class McpOutgoingMessage(
    val accountId: String,
    val to: String,
    val cc: String? = null,
    val subject: String,
    val body: String,
)
