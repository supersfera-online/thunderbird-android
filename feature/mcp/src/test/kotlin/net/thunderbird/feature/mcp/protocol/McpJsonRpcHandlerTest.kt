package net.thunderbird.feature.mcp.protocol

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import net.thunderbird.feature.mcp.FakeMcpMailGateway
import net.thunderbird.feature.mcp.McpConstants

class McpJsonRpcHandlerTest {
    private val handler = McpJsonRpcHandler(FakeMcpMailGateway())

    @Test
    fun `initialize returns protocol version and tools capability`() {
        val outcome = handler.handle(
            """{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-11-25"}}""",
        )

        val body = (outcome as McpRpcOutcome.Response).body
        val result = body["result"]!!.jsonObject
        assertThat(result["protocolVersion"]!!.jsonPrimitive.content).isEqualTo(McpConstants.PROTOCOL_VERSION)
        assertThat(result["capabilities"]!!.jsonObject["tools"]).isNotNull()
        assertThat(result["serverInfo"]!!.jsonObject["name"]!!.jsonPrimitive.content)
            .isEqualTo(McpConstants.SERVER_NAME)
    }

    @Test
    fun `tools list includes required mail tools and omits delete`() {
        val outcome = handler.handle("""{"jsonrpc":"2.0","id":2,"method":"tools/list"}""")

        val tools = (outcome as McpRpcOutcome.Response).body["result"]!!.jsonObject["tools"] as JsonArray
        val names = tools.map { it.jsonObject["name"]!!.jsonPrimitive.content }
        assertThat(names.contains("list_accounts")).isTrue()
        assertThat(names.contains("list_folders")).isTrue()
        assertThat(names.contains("list_messages")).isTrue()
        assertThat(names.contains("search_messages")).isTrue()
        assertThat(names.contains("get_message")).isTrue()
        assertThat(names.contains("mark_read")).isTrue()
        assertThat(names.contains("mark_unread")).isTrue()
        assertThat(names.contains("move_message")).isTrue()
        assertThat(names.contains("create_draft")).isTrue()
        assertThat(names.contains("send_message")).isTrue()
        assertThat(names.contains("reply_to_message")).isTrue()
        assertThat(names.contains("delete_message")).isFalse()
    }

    @Test
    fun `tools call list_accounts returns accounts`() {
        val outcome = handler.handle(
            """{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"list_accounts","arguments":{}}}""",
        )

        val result = (outcome as McpRpcOutcome.Response).body["result"]!!.jsonObject
        assertThat(result["isError"]!!.jsonPrimitive.boolean).isFalse()
        val text = result["content"]!!.jsonArray.first().jsonObject["text"]!!.jsonPrimitive.content
        assertThat(text.contains("account-1")).isTrue()
    }

    @Test
    fun `unknown method returns method not found`() {
        val outcome = handler.handle("""{"jsonrpc":"2.0","id":4,"method":"nope"}""")

        val error = (outcome as McpRpcOutcome.Response).body["error"]!!.jsonObject
        assertThat(error["code"]!!.jsonPrimitive.content).isEqualTo(JsonRpc.METHOD_NOT_FOUND.toString())
    }

    @Test
    fun `invalid json returns parse error`() {
        val outcome = handler.handle("{")

        val error = (outcome as McpRpcOutcome.Response).body["error"]!!.jsonObject
        assertThat(error["code"]!!.jsonPrimitive.content).isEqualTo(JsonRpc.PARSE_ERROR.toString())
    }

    @Test
    fun `notification is accepted without a response body`() {
        val outcome = handler.handle("""{"jsonrpc":"2.0","method":"notifications/initialized"}""")

        assertThat(outcome is McpRpcOutcome.Accepted).isTrue()
    }

    @Test
    fun `unknown tool returns invalid params`() {
        val outcome = handler.handle(
            """{"jsonrpc":"2.0","id":5,"method":"tools/call","params":{"name":"delete_message","arguments":{}}}""",
        )

        val error = (outcome as McpRpcOutcome.Response).body["error"]!!.jsonObject
        assertThat(error["code"]!!.jsonPrimitive.content).isEqualTo(JsonRpc.INVALID_PARAMS.toString())
    }
}
