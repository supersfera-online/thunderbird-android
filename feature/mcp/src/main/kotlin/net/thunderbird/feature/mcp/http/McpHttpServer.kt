package net.thunderbird.feature.mcp.http

import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import net.thunderbird.components.core.logging.Logger

internal class McpHttpServer(
    private val handler: McpHttpHandler,
    private val logger: Logger,
) {
    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private var workers: ExecutorService? = null

    val isRunning: Boolean
        get() = running.get()

    @Synchronized
    fun start(port: Int) {
        if (running.get()) return
        val socket = ServerSocket()
        socket.reuseAddress = true
        socket.bind(InetSocketAddress(InetAddress.getByName("0.0.0.0"), port))
        serverSocket = socket
        workers = Executors.newCachedThreadPool()
        running.set(true)
        acceptThread = Thread({ acceptLoop(socket) }, "mcp-http-accept").apply {
            isDaemon = true
            start()
        }
        logger.info(TAG) { "MCP HTTP server started" }
    }

    @Synchronized
    fun stop() {
        if (!running.getAndSet(false)) return
        try {
            serverSocket?.close()
        } catch (_: Exception) {
            // Socket already closed.
        }
        workers?.shutdownNow()
        acceptThread = null
        serverSocket = null
        workers = null
        logger.info(TAG) { "MCP HTTP server stopped" }
    }

    private fun acceptLoop(socket: ServerSocket) {
        while (running.get()) {
            val client = try {
                socket.accept()
            } catch (_: Exception) {
                break
            }
            workers?.execute { handleClient(client) }
        }
    }

    private fun handleClient(client: Socket) {
        client.soTimeout = SOCKET_TIMEOUT_MS
        try {
            client.use { socket ->
                val request = HttpRequestParser.parse(socket.getInputStream())
                val response = if (request == null) {
                    HttpResponse.empty(400, "Bad Request")
                } else {
                    handler.handle(request)
                }
                socket.getOutputStream().write(response.toBytes())
                socket.getOutputStream().flush()
            }
        } catch (_: Exception) {
            logger.debug(TAG) { "MCP client connection closed" }
        }
    }

    private companion object {
        const val TAG = "McpHttpServer"
        const val SOCKET_TIMEOUT_MS = 30_000
    }
}
