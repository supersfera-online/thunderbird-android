package net.thunderbird.feature.mcp.protocol

import java.util.UUID
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import net.thunderbird.feature.mcp.McpConstants
import net.thunderbird.feature.mcp.mail.McpMailGateway
import net.thunderbird.feature.mcp.protocol.JsonRpc.obj
import net.thunderbird.feature.mcp.protocol.JsonRpc.string

internal class McpJsonRpcHandler(
    mailGateway: McpMailGateway,
) {
    private val tools = McpTools(mailGateway)

    @Volatile
    var sessionId: String = UUID.randomUUID().toString()
        private set

    fun handle(body: String): McpRpcOutcome {
        val message = JsonRpc.parseObject(body)
        return if (message == null) {
            McpRpcOutcome.Response(JsonRpc.error(null, JsonRpc.PARSE_ERROR, "Parse error"))
        } else {
            handleMessage(message)
        }
    }

    private fun handleMessage(message: JsonObject): McpRpcOutcome {
        val jsonrpc = message.string("jsonrpc")
        val method = message.string("method")
        val id = message["id"]
        val isNotification = id == null || id is kotlinx.serialization.json.JsonNull
        val invalid = jsonrpc != McpConstants.JSONRPC_VERSION || method.isNullOrBlank()
        return when {
            isNotification -> McpRpcOutcome.Accepted

            invalid -> McpRpcOutcome.Response(JsonRpc.error(id, JsonRpc.INVALID_REQUEST, "Invalid Request"))

            else -> McpRpcOutcome.Response(
                dispatch(method.orEmpty(), id, message.obj("params") ?: JsonObject(emptyMap())),
            )
        }
    }

    private fun dispatch(method: String, id: JsonElement?, params: JsonObject): JsonObject {
        return when (method) {
            "initialize" -> JsonRpc.success(id, initializeResult(params))

            "ping" -> JsonRpc.success(id, JsonObject(emptyMap()))

            "tools/list" -> JsonRpc.success(
                id,
                buildJsonObject { put("tools", tools.list()) },
            )

            "tools/call" -> callTool(id, params)

            else -> JsonRpc.error(id, JsonRpc.METHOD_NOT_FOUND, "Method not found: $method")
        }
    }

    private fun initializeResult(params: JsonObject): JsonObject {
        val requested = params.string("protocolVersion")
        val version = if (requested != null && requested in McpConstants.SUPPORTED_PROTOCOL_VERSIONS) {
            requested
        } else {
            McpConstants.PROTOCOL_VERSION
        }
        sessionId = UUID.randomUUID().toString()
        return buildJsonObject {
            put("protocolVersion", version)
            putJsonObject("capabilities") {
                putJsonObject("tools") {
                    put("listChanged", false)
                }
            }
            putJsonObject("serverInfo") {
                put("name", McpConstants.SERVER_NAME)
                put("version", McpConstants.SERVER_VERSION)
            }
            put(
                "instructions",
                "Thunderbird for Android MCP server. Mail stays on this device. " +
                    "Authenticate with the bearer token from Settings.",
            )
        }
    }

    private fun callTool(id: JsonElement?, params: JsonObject): JsonObject {
        val name = params.string("name")
        return when {
            name.isNullOrBlank() -> JsonRpc.error(id, JsonRpc.INVALID_PARAMS, "Missing tool name")

            !tools.hasTool(name) -> JsonRpc.error(id, JsonRpc.INVALID_PARAMS, "Unknown tool: $name")

            else -> {
                val arguments = params.obj("arguments") ?: JsonObject(emptyMap())
                JsonRpc.success(id, tools.call(name, arguments))
            }
        }
    }
}

internal sealed interface McpRpcOutcome {
    data class Response(val body: JsonObject) : McpRpcOutcome
    data object Accepted : McpRpcOutcome
}
