package net.thunderbird.feature.mcp.http

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream

internal object HttpRequestParser {
    private const val MAX_HEADER_BYTES = 16 * 1024
    private const val MAX_BODY_BYTES = 1024 * 1024

    fun parse(input: InputStream): HttpRequest? {
        val buffered = if (input is BufferedInputStream) input else BufferedInputStream(input)
        val headerBytes = readUntilHeaderEnd(buffered)
        return headerBytes?.let { parseHeaders(buffered, it) }
    }

    private fun parseHeaders(buffered: BufferedInputStream, headerBytes: ByteArray): HttpRequest? {
        val lines = headerBytes.toString(Charsets.ISO_8859_1).split("\r\n")
        val requestLine = lines.firstOrNull()?.split(' ').orEmpty()
        val headers = parseHeaderLines(lines.drop(1))
        val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
        val valid = requestLine.size >= 2 && contentLength in 0..MAX_BODY_BYTES
        return if (!valid) {
            null
        } else {
            HttpRequest(
                method = requestLine[0],
                path = requestLine[1].substringBefore('?'),
                headers = headers,
                body = readBody(buffered, contentLength),
            )
        }
    }

    private fun parseHeaderLines(lines: List<String>): Map<String, String> {
        val headers = mutableMapOf<String, String>()
        for (line in lines) {
            val separator = line.indexOf(':')
            if (line.isNotEmpty() && separator > 0) {
                val name = line.substring(0, separator).trim().lowercase()
                val value = line.substring(separator + 1).trim()
                headers[name] = value
            }
        }
        return headers
    }

    private fun readBody(buffered: BufferedInputStream, contentLength: Int): String {
        if (contentLength == 0) return ""
        val bodyBytes = ByteArray(contentLength)
        var read = 0
        while (read < contentLength) {
            val n = buffered.read(bodyBytes, read, contentLength - read)
            if (n < 0) break
            read += n
        }
        return bodyBytes.copyOf(read).toString(Charsets.UTF_8)
    }

    private fun readUntilHeaderEnd(input: InputStream): ByteArray? {
        val out = ByteArrayOutputStream()
        var match = 0
        val end = byteArrayOf('\r'.code.toByte(), '\n'.code.toByte(), '\r'.code.toByte(), '\n'.code.toByte())
        var result: ByteArray? = null
        while (result == null && out.size() < MAX_HEADER_BYTES) {
            val next = input.read()
            if (next < 0) {
                result = out.takeIf { it.size() > 0 }?.toByteArray() ?: ByteArray(0)
                if (result.isEmpty()) result = null
                break
            }
            out.write(next)
            match = nextMatch(match, next, end)
            if (match == end.size) {
                result = out.toByteArray()
            }
        }
        return result
    }

    private fun nextMatch(match: Int, next: Int, end: ByteArray): Int {
        return when {
            next.toByte() == end[match] -> match + 1
            next == '\r'.code -> 1
            else -> 0
        }
    }
}
