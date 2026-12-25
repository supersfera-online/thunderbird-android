package net.thunderbird.feature.mcp.http

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import net.thunderbird.feature.mcp.FakeMcpMailGateway
import net.thunderbird.feature.mcp.protocol.McpJsonRpcHandler
import net.thunderbird.feature.mcp.protocol.McpTokenProvider

class McpHttpHandlerTest {
    private val handler = McpHttpHandler(
        rpcHandler = McpJsonRpcHandler(FakeMcpMailGateway()),
        tokenProvider = McpTokenProvider { "secret-token" },
    )

    @Test
    fun `rejects request without bearer token`() {
        val response = handler.handle(
            HttpRequest(
                method = "POST",
                path = "/mcp",
                headers = mapOf("content-type" to "application/json"),
                body = """{"jsonrpc":"2.0","id":1,"method":"ping"}""",
            ),
        )

        assertThat(response.status).isEqualTo(401)
    }

    @Test
    fun `rejects request with wrong bearer token`() {
        val response = handler.handle(
            HttpRequest(
                method = "POST",
                path = "/mcp",
                headers = mapOf("authorization" to "Bearer wrong"),
                body = """{"jsonrpc":"2.0","id":1,"method":"ping"}""",
            ),
        )

        assertThat(response.status).isEqualTo(401)
    }

    @Test
    fun `accepts authorized ping`() {
        val response = handler.handle(
            HttpRequest(
                method = "POST",
                path = "/mcp",
                headers = mapOf("authorization" to "Bearer secret-token"),
                body = """{"jsonrpc":"2.0","id":1,"method":"ping"}""",
            ),
        )

        assertThat(response.status).isEqualTo(200)
    }

    @Test
    fun `rejects unexpected browser origin`() {
        val response = handler.handle(
            HttpRequest(
                method = "POST",
                path = "/mcp",
                headers = mapOf(
                    "authorization" to "Bearer secret-token",
                    "origin" to "https://evil.example",
                ),
                body = """{"jsonrpc":"2.0","id":1,"method":"ping"}""",
            ),
        )

        assertThat(response.status).isEqualTo(403)
    }
}
