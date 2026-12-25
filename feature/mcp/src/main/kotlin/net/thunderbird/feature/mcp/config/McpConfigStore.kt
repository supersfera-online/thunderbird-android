package net.thunderbird.feature.mcp.config

import android.content.Context
import android.content.SharedPreferences
import java.security.SecureRandom
import net.thunderbird.feature.mcp.McpConstants

internal data class McpConfig(
    val enabled: Boolean,
    val port: Int,
    val token: String,
)

internal class McpConfigStore(
    context: Context,
) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun get(): McpConfig {
        val token = prefs.getString(KEY_TOKEN, null) ?: generateToken().also { saveToken(it) }
        val port = prefs.getInt(KEY_PORT, McpConstants.DEFAULT_PORT)
            .coerceIn(McpConstants.MIN_PORT, McpConstants.MAX_PORT)
        return McpConfig(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            port = port,
            token = token,
        )
    }

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun setPort(port: Int) {
        val sanitized = port.coerceIn(McpConstants.MIN_PORT, McpConstants.MAX_PORT)
        prefs.edit().putInt(KEY_PORT, sanitized).apply()
    }

    fun regenerateToken(): String {
        val token = generateToken()
        saveToken(token)
        return token
    }

    private fun saveToken(token: String) {
        prefs.edit().putString(KEY_TOKEN, token).apply()
    }

    private fun generateToken(): String {
        val bytes = ByteArray(TOKEN_BYTES)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString(separator = "") { byte -> "%02x".format(byte) }
    }

    private companion object {
        const val PREFS_NAME = "mcp_server"
        const val KEY_ENABLED = "enabled"
        const val KEY_PORT = "port"
        const val KEY_TOKEN = "token"
        const val TOKEN_BYTES = 32
    }
}
