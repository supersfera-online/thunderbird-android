package net.thunderbird.feature.mcp

import net.thunderbird.feature.mcp.mail.McpAccount
import net.thunderbird.feature.mcp.mail.McpFolder
import net.thunderbird.feature.mcp.mail.McpMailGateway
import net.thunderbird.feature.mcp.mail.McpMessageDetail
import net.thunderbird.feature.mcp.mail.McpMessageSummary
import net.thunderbird.feature.mcp.mail.McpOutgoingMessage

internal class FakeMcpMailGateway : McpMailGateway {
    val accounts = mutableListOf(
        McpAccount(id = "account-1", name = "Personal", email = "user@example.com"),
    )
    val folders = mutableListOf(
        McpFolder(
            id = "folder-1",
            accountId = "account-1",
            name = "INBOX",
            type = "INBOX",
            unreadCount = 1,
            messageCount = 1,
        ),
    )
    val messages = mutableListOf(
        McpMessageSummary(
            id = "msg-1",
            accountId = "account-1",
            folderId = "folder-1",
            uid = "1",
            subject = "Hello",
            from = "Alice <alice@example.com>",
            date = 1L,
            unread = true,
            preview = "Hi",
        ),
    )

    override fun listAccounts(): List<McpAccount> = accounts.toList()

    override fun listFolders(accountId: String): List<McpFolder> = folders.filter { it.accountId == accountId }

    override fun listMessages(
        folderId: String,
        accountId: String?,
        limit: Int,
        unreadOnly: Boolean,
    ): List<McpMessageSummary> {
        return messages
            .filter { it.folderId == folderId }
            .filter { accountId == null || it.accountId == accountId }
            .filter { !unreadOnly || it.unread }
            .take(limit)
    }

    override fun searchMessages(
        query: String,
        accountId: String?,
        folderId: String?,
        limit: Int,
    ): List<McpMessageSummary> {
        return messages
            .filter { it.subject.contains(query, ignoreCase = true) }
            .take(limit)
    }

    override fun getMessage(messageId: String): McpMessageDetail {
        val summary = messages.first { it.id == messageId }
        return McpMessageDetail(
            id = summary.id,
            accountId = summary.accountId,
            folderId = summary.folderId,
            uid = summary.uid,
            subject = summary.subject,
            from = summary.from,
            to = "user@example.com",
            cc = "",
            date = summary.date,
            unread = summary.unread,
            bodyText = "Body",
            attachments = emptyList(),
        )
    }

    override fun setRead(messageId: String, read: Boolean) = Unit

    override fun moveMessage(messageId: String, destinationFolderId: String) = Unit

    override fun createDraft(message: McpOutgoingMessage): String = "draft-1"

    override fun sendMessage(message: McpOutgoingMessage): String = "sent-1"

    override fun replyToMessage(messageId: String, body: String, replyAll: Boolean): String = "reply-1"
}
