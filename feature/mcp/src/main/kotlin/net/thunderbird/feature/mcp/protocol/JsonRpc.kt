package net.thunderbird.feature.mcp.protocol

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

internal object JsonRpc {
    const val PARSE_ERROR = -32700
    const val INVALID_REQUEST = -32600
    const val METHOD_NOT_FOUND = -32601
    const val INVALID_PARAMS = -32602
    const val INTERNAL_ERROR = -32603

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun parseObject(body: String): JsonObject? {
        return try {
            json.parseToJsonElement(body).jsonObject
        } catch (_: Exception) {
            null
        }
    }

    fun success(id: JsonElement?, result: JsonElement): JsonObject {
        return buildJsonObject {
            put("jsonrpc", "2.0")
            put("id", id ?: JsonNull)
            put("result", result)
        }
    }

    fun error(id: JsonElement?, code: Int, message: String, data: JsonElement? = null): JsonObject {
        return buildJsonObject {
            put("jsonrpc", "2.0")
            put("id", id ?: JsonNull)
            put(
                "error",
                buildJsonObject {
                    put("code", code)
                    put("message", message)
                    if (data != null) {
                        put("data", data)
                    }
                },
            )
        }
    }

    fun JsonObject.string(name: String): String? {
        return this[name]?.jsonPrimitive?.contentOrNull
    }

    fun JsonObject.int(name: String): Int? {
        return this[name]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
    }

    fun JsonObject.boolean(name: String): Boolean? {
        val primitive = this[name] as? JsonPrimitive ?: return null
        return primitive.contentOrNull?.toBooleanStrictOrNull()
    }

    fun JsonObject.obj(name: String): JsonObject? {
        return this[name] as? JsonObject
    }
}
