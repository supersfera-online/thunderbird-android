package net.thunderbird.feature.mcp.http

internal data class HttpRequest(
    val method: String,
    val path: String,
    val headers: Map<String, String>,
    val body: String,
) {
    fun header(name: String): String? = headers[name.lowercase()]
}

internal data class HttpResponse(
    val status: Int,
    val reason: String,
    val headers: Map<String, String> = emptyMap(),
    val body: String = "",
) {
    fun toBytes(): ByteArray {
        val builder = StringBuilder()
        builder.append("HTTP/1.1 ").append(status).append(' ').append(reason).append("\r\n")
        val allHeaders = headers.toMutableMap()
        if (body.isNotEmpty() && allHeaders.keys.none { it.equals("Content-Length", ignoreCase = true) }) {
            allHeaders["Content-Length"] = body.toByteArray(Charsets.UTF_8).size.toString()
        }
        if (allHeaders.keys.none { it.equals("Connection", ignoreCase = true) }) {
            allHeaders["Connection"] = "close"
        }
        allHeaders.forEach { (name, value) ->
            builder.append(name).append(": ").append(value).append("\r\n")
        }
        builder.append("\r\n")
        builder.append(body)
        return builder.toString().toByteArray(Charsets.UTF_8)
    }

    companion object {
        fun json(
            status: Int,
            reason: String,
            body: String,
            extraHeaders: Map<String, String> = emptyMap(),
        ): HttpResponse {
            return HttpResponse(
                status = status,
                reason = reason,
                headers = extraHeaders + mapOf("Content-Type" to "application/json"),
                body = body,
            )
        }

        fun empty(status: Int, reason: String, extraHeaders: Map<String, String> = emptyMap()): HttpResponse {
            return HttpResponse(status = status, reason = reason, headers = extraHeaders)
        }
    }
}
