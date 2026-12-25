package net.thunderbird.feature.mcp.protocol

internal fun interface McpTokenProvider {
    fun token(): String
}
