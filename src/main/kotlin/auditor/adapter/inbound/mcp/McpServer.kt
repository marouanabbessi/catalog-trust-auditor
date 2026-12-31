package auditor.adapter.inbound.mcp

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.InputStream
import java.io.PrintStream

class McpServer(
    private val tools: CatalogTools,
    private val serverName: String = "catalog-trust-auditor",
    private val serverVersion: String = "0.1.0",
) {
    private val json = Json { encodeDefaults = true }
    private val supportedProtocolVersions = listOf(
        "2025-11-25",
        "2025-06-18",
        "2025-03-26",
        "2024-11-05",
        "2024-10-07",
    )
    private val latestProtocolVersion = supportedProtocolVersions.first()

    fun run(input: InputStream, out: PrintStream, err: PrintStream): Int {
        val reader = input.bufferedReader(Charsets.UTF_8)
        while (true) {
            val line = reader.readLine() ?: break
            if (line.isBlank()) continue
            val response = try {
                handle(line, err)
            } catch (error: Exception) {
                err.println("mcp: ${error.message}")
                errorResponse(null, -32603, "Internal error")
            }
            if (response != null) {
                out.println(json.encodeToString(JsonElement.serializer(), response))
                out.flush()
            }
        }
        return 0
    }

    fun handle(line: String, err: PrintStream = System.err): JsonObject? {
        val element = try {
            json.parseToJsonElement(line)
        } catch (error: Exception) {
            return errorResponse(null, -32700, "Parse error")
        }
        val request = element as? JsonObject ?: return errorResponse(null, -32600, "Invalid Request")
        val id = request["id"]
        val method = (request["method"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        if (method == null) {
            return if (id == null) null else errorResponse(id, -32600, "Invalid Request")
        }
        if (id == null) return null
        return when (method) {
            "initialize" -> success(id, initializeResult(request["params"] as? JsonObject))
            "ping" -> success(id, buildJsonObject {})
            "tools/list" -> success(id, buildJsonObject { put("tools", tools.definitions()) })
            "tools/call" -> callTool(id, request["params"] as? JsonObject, err)
            else -> errorResponse(id, -32601, "Method not found: $method")
        }
    }

    private fun initializeResult(params: JsonObject?): JsonObject {
        val requested = (params?.get("protocolVersion") as? JsonPrimitive)?.takeIf { it.isString }?.content
        val version = if (requested != null && requested in supportedProtocolVersions) {
            requested
        } else {
            latestProtocolVersion
        }
        return buildJsonObject {
            put("protocolVersion", version)
            putJsonObject("capabilities") {
                putJsonObject("tools") { put("listChanged", false) }
            }
            putJsonObject("serverInfo") {
                put("name", serverName)
                put("version", serverVersion)
            }
            put(
                "instructions",
                "Read-only tools over a product catalog: search products, inspect a product, validate a GTIN, " +
                    "check channel readiness, explain attribute evidence, check fitment and summarise the audit. " +
                    "Every answer comes from the catalog and the four deterministic gates; missing evidence returns " +
                    "a rule and a reason, never a guess.",
            )
        }
    }

    private fun callTool(id: JsonElement, params: JsonObject?, err: PrintStream): JsonObject {
        val name = (params?.get("name") as? JsonPrimitive)?.takeIf { it.isString }?.content
            ?: return errorResponse(id, -32602, "Missing tool name")
        val arguments = params["arguments"] as? JsonObject ?: buildJsonObject {}
        return try {
            val result = tools.call(name, arguments)
            success(
                id,
                buildJsonObject {
                    putJsonArray("content") {
                        add(
                            buildJsonObject {
                                put("type", "text")
                                put("text", json.encodeToString(JsonElement.serializer(), result))
                            },
                        )
                    }
                    put("structuredContent", result)
                    put("isError", false)
                },
            )
        } catch (error: UnknownToolException) {
            errorResponse(id, -32602, error.message ?: "Unknown tool")
        } catch (error: ToolException) {
            success(id, toolError(error.message ?: "Tool failed"))
        } catch (error: Exception) {
            err.println("mcp: tool $name failed: ${error.message}")
            success(id, toolError("Tool failed: ${error.message ?: "unexpected error"}"))
        }
    }

    private fun toolError(message: String): JsonObject = buildJsonObject {
        putJsonArray("content") {
            add(
                buildJsonObject {
                    put("type", "text")
                    put("text", message)
                },
            )
        }
        put("isError", true)
    }

    private fun success(id: JsonElement, result: JsonObject): JsonObject = buildJsonObject {
        put("jsonrpc", "2.0")
        put("id", id)
        put("result", result)
    }

    private fun errorResponse(id: JsonElement?, code: Int, message: String): JsonObject = buildJsonObject {
        put("jsonrpc", "2.0")
        put("id", id ?: JsonNull)
        putJsonObject("error") {
            put("code", code)
            put("message", message)
        }
    }
}
