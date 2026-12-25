package net.thunderbird.feature.mcp.protocol

import java.security.MessageDigest

/**
 * Validates the bearer token on every MCP request.
 *
 * The expected token is never logged. Comparison is constant-time.
 */
internal object McpAuth {
    fun isAuthorized(authorizationHeader: String?, expectedToken: String): Boolean {
        val provided = extractBearerToken(authorizationHeader)
        return expectedToken.isNotEmpty() &&
            provided != null &&
            constantTimeEquals(provided, expectedToken)
    }

    fun extractBearerToken(authorizationHeader: String?): String? {
        val header = authorizationHeader?.takeIf { it.isNotBlank() }
        val prefix = "Bearer "
        val token = header
            ?.takeIf { it.startsWith(prefix, ignoreCase = true) }
            ?.substring(prefix.length)
            ?.trim()
        return token?.takeIf { it.isNotEmpty() }
    }

    private fun constantTimeEquals(left: String, right: String): Boolean {
        val leftBytes = left.toByteArray(Charsets.UTF_8)
        val rightBytes = right.toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(leftBytes, rightBytes)
    }
}
