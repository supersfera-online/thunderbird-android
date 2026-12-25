package net.thunderbird.feature.mcp.mail

/**
 * Mail operations exposed to MCP tools. Implementations must use the app's own
 * account, folder, and message controllers rather than talking to IMAP directly.
 */
interface McpMailGateway {
    fun listAccounts(): List<McpAccount>

    fun listFolders(accountId: String): List<McpFolder>

    fun listMessages(
        folderId: String,
        accountId: String?,
        limit: Int,
        unreadOnly: Boolean,
    ): List<McpMessageSummary>

    fun searchMessages(
        query: String,
        accountId: String?,
        folderId: String?,
        limit: Int,
    ): List<McpMessageSummary>

    fun getMessage(messageId: String): McpMessageDetail

    fun setRead(messageId: String, read: Boolean)

    fun moveMessage(messageId: String, destinationFolderId: String)

    fun createDraft(message: McpOutgoingMessage): String

    fun sendMessage(message: McpOutgoingMessage): String

    fun replyToMessage(messageId: String, body: String, replyAll: Boolean): String
}

class McpMailException(message: String) : RuntimeException(message)
