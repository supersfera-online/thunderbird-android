package net.thunderbird.feature.mcp.http

import kotlinx.serialization.json.JsonObject
import net.thunderbird.feature.mcp.McpConstants
import net.thunderbird.feature.mcp.protocol.JsonRpc
import net.thunderbird.feature.mcp.protocol.McpAuth
import net.thunderbird.feature.mcp.protocol.McpJsonRpcHandler
import net.thunderbird.feature.mcp.protocol.McpRpcOutcome
import net.thunderbird.feature.mcp.protocol.McpTokenProvider

internal class McpHttpHandler(
    private val rpcHandler: McpJsonRpcHandler,
    private val tokenProvider: McpTokenProvider,
) {
    fun handle(request: HttpRequest): HttpResponse {
        return when {
            !isAllowedOrigin(request.header("origin")) -> HttpResponse.json(
                status = 403,
                reason = "Forbidden",
                body = JsonRpc.json.encodeToString(
                    JsonObject.serializer(),
                    JsonRpc.error(null, JsonRpc.INVALID_REQUEST, "Invalid Origin"),
                ),
            )

            !McpAuth.isAuthorized(request.header("authorization"), tokenProvider.token()) -> HttpResponse.json(
                status = 401,
                reason = "Unauthorized",
                body = JsonRpc.json.encodeToString(
                    JsonObject.serializer(),
                    JsonRpc.error(null, JsonRpc.INVALID_REQUEST, "Unauthorized"),
                ),
                extraHeaders = mapOf("WWW-Authenticate" to "Bearer"),
            )

            request.path != McpConstants.MCP_PATH && request.path != "${McpConstants.MCP_PATH}/" -> HttpResponse.json(
                status = 404,
                reason = "Not Found",
                body = """{"error":"Not found"}""",
            )

            else -> handleAuthorized(request)
        }
    }

    private fun handleAuthorized(request: HttpRequest): HttpResponse {
        return when (request.method.uppercase()) {
            "POST" -> handlePost(request)

            "GET" -> handleGet()

            "DELETE" -> HttpResponse.empty(
                status = 200,
                reason = "OK",
                extraHeaders = mapOf("MCP-Session-Id" to rpcHandler.sessionId),
            )

            "OPTIONS" -> HttpResponse.empty(
                status = 204,
                reason = "No Content",
                extraHeaders = mapOf(
                    "Allow" to "GET, POST, DELETE, OPTIONS",
                    "Access-Control-Allow-Headers" to
                        "Authorization, Content-Type, Accept, MCP-Protocol-Version, MCP-Session-Id",
                    "Access-Control-Allow-Methods" to "GET, POST, DELETE, OPTIONS",
                ),
            )

            else -> HttpResponse.empty(status = 405, reason = "Method Not Allowed")
        }
    }

    private fun handlePost(request: HttpRequest): HttpResponse {
        return when (val outcome = rpcHandler.handle(request.body)) {
            is McpRpcOutcome.Accepted -> HttpResponse.empty(
                status = 202,
                reason = "Accepted",
                extraHeaders = sessionHeaders(),
            )

            is McpRpcOutcome.Response -> HttpResponse.json(
                status = 200,
                reason = "OK",
                body = JsonRpc.json.encodeToString(JsonObject.serializer(), outcome.body),
                extraHeaders = sessionHeaders() + mapOf(
                    "MCP-Protocol-Version" to McpConstants.PROTOCOL_VERSION,
                ),
            )
        }
    }

    private fun handleGet(): HttpResponse {
        // Streamable HTTP requires GET. This server has no server-initiated messages,
        // so the SSE stream is opened and closed immediately.
        val body = ": connected\r\n\r\n"
        return HttpResponse(
            status = 200,
            reason = "OK",
            headers = sessionHeaders() + mapOf(
                "Content-Type" to "text/event-stream",
                "Cache-Control" to "no-cache",
            ),
            body = body,
        )
    }

    private fun sessionHeaders(): Map<String, String> {
        return mapOf("MCP-Session-Id" to rpcHandler.sessionId)
    }

    private fun isAllowedOrigin(origin: String?): Boolean {
        if (origin.isNullOrBlank()) return true
        val normalized = origin.lowercase()
        return normalized.startsWith("http://127.0.0.1") ||
            normalized.startsWith("http://localhost") ||
            normalized.startsWith("https://localhost") ||
            normalized.startsWith("http://[::1]")
    }
}
