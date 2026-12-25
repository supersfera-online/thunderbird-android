package net.thunderbird.feature.mcp.protocol

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import net.thunderbird.feature.mcp.McpConstants
import net.thunderbird.feature.mcp.mail.McpMailException
import net.thunderbird.feature.mcp.mail.McpMailGateway
import net.thunderbird.feature.mcp.mail.McpOutgoingMessage
import net.thunderbird.feature.mcp.protocol.JsonRpc.boolean
import net.thunderbird.feature.mcp.protocol.JsonRpc.int
import net.thunderbird.feature.mcp.protocol.JsonRpc.string

@Suppress("TooManyFunctions")
internal class McpTools(
    private val mailGateway: McpMailGateway,
) {
    fun list(): JsonArray = buildJsonArray {
        toolDefinitions().forEach { add(it) }
    }

    fun call(name: String, arguments: JsonObject): JsonObject {
        return try {
            val payload = dispatch(name, arguments)
            toolSuccess(payload)
        } catch (e: McpMailException) {
            toolError(e.message ?: "Mail operation failed")
        } catch (e: IllegalArgumentException) {
            toolError(e.message ?: "Invalid arguments")
        }
    }

    fun hasTool(name: String): Boolean = toolDefinitions().any { it.string("name") == name }

    private fun dispatch(name: String, arguments: JsonObject): JsonObject {
        return dispatchRead(name, arguments)
            ?: dispatchWrite(name, arguments)
            ?: throw IllegalArgumentException("Unknown tool: $name")
    }

    private fun dispatchRead(name: String, arguments: JsonObject): JsonObject? {
        return when (name) {
            "list_accounts" -> accountsPayload()
            "list_folders" -> foldersPayload(arguments)
            "list_messages" -> messagesPayload(listMessages(arguments))
            "search_messages" -> messagesPayload(searchMessages(arguments))
            "get_message" -> messageDetailPayload(arguments)
            else -> null
        }
    }

    private fun dispatchWrite(name: String, arguments: JsonObject): JsonObject? {
        return when (name) {
            "mark_read" -> markRead(arguments, read = true)
            "mark_unread" -> markRead(arguments, read = false)
            "move_message" -> moveMessage(arguments)
            "create_draft" -> buildJsonObject { put("draft_id", mailGateway.createDraft(arguments.toOutgoing())) }
            "send_message" -> buildJsonObject { put("message_id", mailGateway.sendMessage(arguments.toOutgoing())) }
            "reply_to_message" -> replyToMessage(arguments)
            else -> null
        }
    }

    private fun accountsPayload(): JsonObject = buildJsonObject {
        put(
            "accounts",
            JsonRpc.json.encodeToJsonElement(AccountList.serializer(), AccountList(mailGateway.listAccounts())),
        )
    }

    private fun foldersPayload(arguments: JsonObject): JsonObject {
        val accountId = arguments.requiredString("account_id")
        return buildJsonObject {
            put(
                "folders",
                JsonRpc.json.encodeToJsonElement(
                    FolderList.serializer(),
                    FolderList(mailGateway.listFolders(accountId)),
                ),
            )
        }
    }

    private fun listMessages(arguments: JsonObject) = mailGateway.listMessages(
        folderId = arguments.requiredString("folder_id"),
        accountId = arguments.string("account_id"),
        limit = arguments.limit(),
        unreadOnly = arguments.boolean("unread_only") ?: false,
    )

    private fun searchMessages(arguments: JsonObject) = mailGateway.searchMessages(
        query = arguments.requiredString("query"),
        accountId = arguments.string("account_id"),
        folderId = arguments.string("folder_id"),
        limit = arguments.limit(),
    )

    private fun messagesPayload(messages: List<net.thunderbird.feature.mcp.mail.McpMessageSummary>): JsonObject {
        return buildJsonObject {
            put(
                "messages",
                JsonRpc.json.encodeToJsonElement(MessageSummaryList.serializer(), MessageSummaryList(messages)),
            )
        }
    }

    private fun messageDetailPayload(arguments: JsonObject): JsonObject {
        val detail = mailGateway.getMessage(arguments.requiredString("message_id"))
        return JsonRpc.json.encodeToJsonElement(McpMessageDetailDto.serializer(), detail.toDto()) as JsonObject
    }

    private fun markRead(arguments: JsonObject, read: Boolean): JsonObject {
        mailGateway.setRead(arguments.requiredString("message_id"), read = read)
        return ok()
    }

    private fun moveMessage(arguments: JsonObject): JsonObject {
        mailGateway.moveMessage(
            messageId = arguments.requiredString("message_id"),
            destinationFolderId = arguments.requiredString("destination_folder_id"),
        )
        return ok()
    }

    private fun replyToMessage(arguments: JsonObject): JsonObject {
        val id = mailGateway.replyToMessage(
            messageId = arguments.requiredString("message_id"),
            body = arguments.requiredString("body"),
            replyAll = arguments.boolean("reply_all") ?: false,
        )
        return buildJsonObject { put("message_id", id) }
    }

    private fun JsonObject.toOutgoing(): McpOutgoingMessage {
        return McpOutgoingMessage(
            accountId = requiredString("account_id"),
            to = requiredString("to"),
            cc = string("cc"),
            subject = requiredString("subject"),
            body = requiredString("body"),
        )
    }

    private fun JsonObject.requiredString(name: String): String {
        return string(name)?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Missing required argument: $name")
    }

    private fun JsonObject.limit(): Int {
        val requested = int("limit") ?: McpConstants.DEFAULT_MESSAGE_LIMIT
        return requested.coerceIn(1, McpConstants.MAX_MESSAGE_LIMIT)
    }

    private fun ok(): JsonObject = buildJsonObject { put("ok", true) }

    private fun toolSuccess(payload: JsonObject): JsonObject {
        val text = JsonRpc.json.encodeToString(JsonObject.serializer(), payload)
        return buildJsonObject {
            putJsonArray("content") {
                add(
                    buildJsonObject {
                        put("type", "text")
                        put("text", text)
                    },
                )
            }
            put("structuredContent", payload)
            put("isError", false)
        }
    }

    private fun toolError(message: String): JsonObject {
        return buildJsonObject {
            putJsonArray("content") {
                add(
                    buildJsonObject {
                        put("type", "text")
                        put("text", message)
                    },
                )
            }
            put("isError", true)
        }
    }

    private fun toolDefinitions(): List<JsonObject> = readToolDefinitions() + writeToolDefinitions()

    private fun readToolDefinitions(): List<JsonObject> = listOf(
        tool("list_accounts", "List configured mail accounts.", emptySchema()),
        tool(
            "list_folders",
            "List folders for an account.",
            schema(
                required = listOf("account_id"),
                properties = mapOf("account_id" to stringProp("Account identifier from list_accounts")),
            ),
        ),
        tool(
            "list_messages",
            "List messages in a folder.",
            schema(
                required = listOf("folder_id"),
                properties = mapOf(
                    "folder_id" to stringProp("Folder identifier from list_folders"),
                    "account_id" to stringProp("Optional account identifier"),
                    "limit" to intProp("Maximum number of messages to return"),
                    "unread_only" to boolProp("When true, return only unread messages"),
                ),
            ),
        ),
        tool(
            "search_messages",
            "Search locally stored messages by subject, sender, recipients, or body.",
            schema(
                required = listOf("query"),
                properties = mapOf(
                    "query" to stringProp("Search text"),
                    "account_id" to stringProp("Optional account identifier"),
                    "folder_id" to stringProp("Optional folder identifier"),
                    "limit" to intProp("Maximum number of messages to return"),
                ),
            ),
        ),
        tool(
            "get_message",
            "Get message headers, plain text body, and attachment list.",
            schema(
                required = listOf("message_id"),
                properties = mapOf(
                    "message_id" to stringProp("Message identifier from list_messages or search_messages"),
                ),
            ),
        ),
    )

    private fun writeToolDefinitions(): List<JsonObject> = listOf(
        messageIdTool("mark_read", "Mark a message as read."),
        messageIdTool("mark_unread", "Mark a message as unread."),
        tool(
            "move_message",
            "Move a message to another folder in the same account.",
            schema(
                required = listOf("message_id", "destination_folder_id"),
                properties = mapOf(
                    "message_id" to stringProp("Message identifier"),
                    "destination_folder_id" to stringProp("Destination folder identifier"),
                ),
            ),
        ),
        tool("create_draft", "Create a draft in the account drafts folder.", outgoingSchema()),
        tool("send_message", "Send a message from the given account.", outgoingSchema()),
        tool(
            "reply_to_message",
            "Reply to a message. Does not delete the original.",
            schema(
                required = listOf("message_id", "body"),
                properties = mapOf(
                    "message_id" to stringProp("Message identifier"),
                    "body" to stringProp("Plain text reply body"),
                    "reply_all" to boolProp("When true, reply to all original recipients"),
                ),
            ),
        ),
    )

    private fun messageIdTool(name: String, description: String): JsonObject {
        return tool(
            name,
            description,
            schema(
                required = listOf("message_id"),
                properties = mapOf("message_id" to stringProp("Message identifier")),
            ),
        )
    }

    private fun outgoingSchema(): JsonObject = schema(
        required = listOf("account_id", "to", "subject", "body"),
        properties = mapOf(
            "account_id" to stringProp("Sending account identifier"),
            "to" to stringProp("Comma-separated To recipients"),
            "cc" to stringProp("Optional comma-separated Cc recipients"),
            "subject" to stringProp("Message subject"),
            "body" to stringProp("Plain text body"),
        ),
    )

    private fun tool(name: String, description: String, inputSchema: JsonObject): JsonObject {
        return buildJsonObject {
            put("name", name)
            put("description", description)
            put("inputSchema", inputSchema)
        }
    }

    private fun emptySchema(): JsonObject = schema(required = emptyList(), properties = emptyMap())

    private fun schema(required: List<String>, properties: Map<String, JsonObject>): JsonObject {
        return buildJsonObject {
            put("type", "object")
            putJsonObject("properties") {
                properties.forEach { (key, value) -> put(key, value) }
            }
            putJsonArray("required") {
                required.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) }
            }
            put("additionalProperties", false)
        }
    }

    private fun stringProp(description: String) = buildJsonObject {
        put("type", "string")
        put("description", description)
    }

    private fun intProp(description: String) = buildJsonObject {
        put("type", "integer")
        put("description", description)
    }

    private fun boolProp(description: String) = buildJsonObject {
        put("type", "boolean")
        put("description", description)
    }
}

@kotlinx.serialization.Serializable
private data class AccountList(val accounts: List<net.thunderbird.feature.mcp.mail.McpAccount>)

@kotlinx.serialization.Serializable
private data class FolderList(val folders: List<net.thunderbird.feature.mcp.mail.McpFolder>)

@kotlinx.serialization.Serializable
private data class MessageSummaryList(val messages: List<net.thunderbird.feature.mcp.mail.McpMessageSummary>)

@kotlinx.serialization.Serializable
private data class McpMessageDetailDto(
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
    val attachments: List<net.thunderbird.feature.mcp.mail.McpAttachment>,
)

private fun net.thunderbird.feature.mcp.mail.McpMessageDetail.toDto() = McpMessageDetailDto(
    id = id,
    accountId = accountId,
    folderId = folderId,
    uid = uid,
    subject = subject,
    from = from,
    to = to,
    cc = cc,
    date = date,
    unread = unread,
    bodyText = bodyText,
    attachments = attachments,
)
