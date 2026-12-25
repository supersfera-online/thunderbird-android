package net.thunderbird.feature.mcp.service

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import net.thunderbird.feature.mcp.config.McpConfigStore
import net.thunderbird.feature.mcp.http.McpHttpServer
import net.thunderbird.feature.mcp.network.LanAddressProvider
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class McpServerController(
    private val context: Context,
) : KoinComponent {
    private val configStore: McpConfigStore by inject()
    private val httpServer: McpHttpServer by inject()

    fun restoreIfEnabled() {
        if (configStore.get().enabled) {
            startService()
        }
    }

    fun setEnabled(enabled: Boolean) {
        configStore.setEnabled(enabled)
        if (enabled) {
            startService()
        } else {
            stopService()
        }
    }

    fun applyPort(port: Int) {
        configStore.setPort(port)
        if (configStore.get().enabled) {
            stopServer()
            startService()
        }
    }

    fun startServer() {
        val config = configStore.get()
        if (!config.enabled) return
        httpServer.stop()
        httpServer.start(config.port)
    }

    fun stopServer() {
        httpServer.stop()
    }

    fun isRunning(): Boolean = httpServer.isRunning

    fun serverUrl(): String {
        val config = configStore.get()
        val host = LanAddressProvider.ipv4Address() ?: "127.0.0.1"
        return "http://$host:${config.port}/mcp"
    }

    private fun startService() {
        val intent = Intent(context, McpForegroundService::class.java)
        ContextCompat.startForegroundService(context, intent)
    }

    private fun stopService() {
        context.stopService(Intent(context, McpForegroundService::class.java))
        stopServer()
    }
}
