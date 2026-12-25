package net.thunderbird.feature.mcp

internal object McpConstants {
    const val PROTOCOL_VERSION = "2025-11-25"
    const val SERVER_NAME = "thunderbird-android"
    const val SERVER_VERSION = "1.0.0"
    const val DEFAULT_PORT = 8765
    const val MCP_PATH = "/mcp"
    const val JSONRPC_VERSION = "2.0"
    const val MIN_PORT = 1024
    const val MAX_PORT = 65535
    const val DEFAULT_MESSAGE_LIMIT = 20
    const val MAX_MESSAGE_LIMIT = 100

    val SUPPORTED_PROTOCOL_VERSIONS = setOf(
        "2025-11-25",
        "2025-06-18",
        "2025-03-26",
        "2024-11-05",
    )
}
