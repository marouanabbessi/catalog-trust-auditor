package auditor.adapter

import auditor.adapter.inbound.cli.Cli
import auditor.adapter.inbound.mcp.CatalogTools
import auditor.adapter.inbound.mcp.McpServer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class McpServerTest {
    private fun server(): McpServer = McpServer(
        CatalogTools.load(
            catalogPath = java.nio.file.Path.of("samples/catalog.csv"),
            channelsPath = java.nio.file.Path.of("samples/channels.json"),
            enrichmentPath = java.nio.file.Path.of("samples/enrichment.json"),
            fitmentPath = java.nio.file.Path.of("samples/fitment.json"),
            feedPath = java.nio.file.Path.of("samples/feed.json"),
            feedSchemaPath = java.nio.file.Path.of("samples/feed-schema.json"),
        ),
    )

    private fun request(id: Int, method: String, params: JsonObject? = null): JsonObject = buildJsonObject {
        put("jsonrpc", "2.0")
        put("id", id)
        put("method", method)
        if (params != null) put("params", params)
    }

    private fun call(server: McpServer, name: String, arguments: JsonObject = buildJsonObject {}): JsonObject {
        val response = server.handle(
            request(
                1,
                "tools/call",
                buildJsonObject {
                    put("name", name)
                    put("arguments", arguments)
                },
            ).toString(),
        )
        assertNotNull(response)
        return response["result"]!!.jsonObject
    }

    private fun structured(result: JsonObject): JsonObject = result["structuredContent"]!!.jsonObject

    private fun toolError(result: JsonObject): String {
        assertTrue(result["isError"]!!.jsonPrimitive.boolean)
        return result["content"]!!.jsonArray.first().jsonObject["text"]!!.jsonPrimitive.content
    }

    @Test
    fun `initialize echoes a supported protocol version and advertises tools`() {
        val response = server().handle(
            request(
                1,
                "initialize",
                buildJsonObject {
                    put("protocolVersion", "2025-06-18")
                    put("capabilities", buildJsonObject {})
                    put("clientInfo", buildJsonObject { put("name", "test"); put("version", "1") })
                },
            ).toString(),
        )
        assertNotNull(response)
        val result = response["result"]!!.jsonObject
        assertEquals("2025-06-18", result["protocolVersion"]!!.jsonPrimitive.content)
        assertNotNull(result["capabilities"]!!.jsonObject["tools"])
        assertEquals("catalog-trust-auditor", result["serverInfo"]!!.jsonObject["name"]!!.jsonPrimitive.content)
    }

    @Test
    fun `initialize falls back to the latest version for an unknown request version`() {
        val response = server().handle(
            request(
                1,
                "initialize",
                buildJsonObject {
                    put("protocolVersion", "1999-01-01")
                    put("capabilities", buildJsonObject {})
                    put("clientInfo", buildJsonObject { put("name", "test"); put("version", "1") })
                },
            ).toString(),
        )
        assertEquals("2025-11-25", response!!["result"]!!.jsonObject["protocolVersion"]!!.jsonPrimitive.content)
    }

    @Test
    fun `tools list exposes the read-only catalog tools`() {
        val response = server().handle(request(2, "tools/list").toString())
        val tools = response!!["result"]!!.jsonObject["tools"]!!.jsonArray
        val names = tools.map { it.jsonObject["name"]!!.jsonPrimitive.content }
        assertEquals(
            listOf(
                "search_products",
                "get_product",
                "validate_gtin",
                "check_channel_readiness",
                "explain_attribute",
                "find_fitment",
                "audit_catalog",
            ),
            names,
        )
        tools.forEach { tool ->
            val annotations = tool.jsonObject["annotations"]!!.jsonObject
            assertTrue(annotations["readOnlyHint"]!!.jsonPrimitive.boolean)
            assertEquals("object", tool.jsonObject["inputSchema"]!!.jsonObject["type"]!!.jsonPrimitive.content)
        }
        val getProduct = tools.first { it.jsonObject["name"]!!.jsonPrimitive.content == "get_product" }.jsonObject
        assertEquals(
            listOf("id"),
            getProduct["inputSchema"]!!.jsonObject["required"]!!.jsonArray.map { it.jsonPrimitive.content },
        )
    }

    @Test
    fun `audit_catalog returns the sample summary`() {
        val result = structured(call(server(), "audit_catalog"))
        assertEquals(9, result["products"]!!.jsonPrimitive.int)
        assertEquals(27, result["results"]!!.jsonObject["total"]!!.jsonPrimitive.int)
        assertEquals(9, result["results"]!!.jsonObject["go"]!!.jsonPrimitive.int)
        assertEquals(18, result["results"]!!.jsonObject["noGo"]!!.jsonPrimitive.int)
        assertEquals(4, result["evidence"]!!.jsonObject["accepted"]!!.jsonPrimitive.int)
        assertEquals(5, result["evidence"]!!.jsonObject["rejected"]!!.jsonPrimitive.int)
        assertEquals(21, result["feed"]!!.jsonObject["valid"]!!.jsonPrimitive.int)
        assertEquals(6, result["feed"]!!.jsonObject["invalid"]!!.jsonPrimitive.int)
    }

    @Test
    fun `search_products filters by query, category and limit`() {
        val server = server()
        val all = structured(call(server, "search_products", buildJsonObject { put("query", "brake") }))
        assertEquals(9, all["total"]!!.jsonPrimitive.int)
        assertEquals(9, all["count"]!!.jsonPrimitive.int)
        val one = structured(call(server, "search_products", buildJsonObject { put("query", "BP-46") }))
        assertEquals(1, one["total"]!!.jsonPrimitive.int)
        assertEquals("BP-46", one["products"]!!.jsonArray.first().jsonObject["id"]!!.jsonPrimitive.content)
        val limited = structured(call(server, "search_products", buildJsonObject { put("limit", 2) }))
        assertEquals(9, limited["total"]!!.jsonPrimitive.int)
        assertEquals(2, limited["count"]!!.jsonPrimitive.int)
        val none = structured(call(server, "search_products", buildJsonObject { put("query", "no-such-product") }))
        assertEquals(0, none["total"]!!.jsonPrimitive.int)
    }

    @Test
    fun `get_product returns the product with channels, evidence, fitment and feed`() {
        val result = structured(call(server(), "get_product", buildJsonObject { put("id", "BP-42") }))
        assertEquals("BP-42", result["product"]!!.jsonObject["id"]!!.jsonPrimitive.content)
        assertEquals(3, result["channels"]!!.jsonArray.size)
        assertTrue(result["evidence"]!!.jsonArray.isNotEmpty())
        assertTrue(result["fitment"]!!.jsonObject["edges"]!!.jsonArray.isNotEmpty())
        assertTrue(result["feed"]!!.jsonArray.isNotEmpty())
    }

    @Test
    fun `get_product reports an unknown product as a tool error`() {
        val message = toolError(call(server(), "get_product", buildJsonObject { put("id", "NOPE") }))
        assertTrue(message.contains("Product not found: NOPE"))
    }

    @Test
    fun `validate_gtin checks the check digit, reserved and coupon ranges`() {
        val server = server()
        val valid = structured(call(server, "validate_gtin", buildJsonObject { put("gtin", "4006381333931") }))
        assertTrue(valid["valid"]!!.jsonPrimitive.boolean)
        assertEquals(13, valid["length"]!!.jsonPrimitive.int)
        assertFalse(valid["reserved"]!!.jsonPrimitive.boolean)
        assertFalse(valid["coupon"]!!.jsonPrimitive.boolean)
        val invalid = structured(call(server, "validate_gtin", buildJsonObject { put("gtin", "4006381333932") }))
        assertFalse(invalid["valid"]!!.jsonPrimitive.boolean)
        assertEquals("GTIN_CHECK_DIGIT", invalid["rule"]!!.jsonPrimitive.content)
        val reserved = structured(call(server, "validate_gtin", buildJsonObject { put("gtin", "2000000000008") }))
        assertTrue(reserved["reserved"]!!.jsonPrimitive.boolean)
        val coupon = structured(call(server, "validate_gtin", buildJsonObject { put("gtin", "0500000000005") }))
        assertTrue(coupon["coupon"]!!.jsonPrimitive.boolean)
    }

    @Test
    fun `validate_gtin evaluates the channel identity gate when channelId is given`() {
        val result = structured(
            call(
                server(),
                "validate_gtin",
                buildJsonObject {
                    put("gtin", "4006381333932")
                    put("channelId", "google-merchant")
                },
            ),
        )
        val channel = result["channel"]!!.jsonObject
        assertEquals("google-merchant", channel["channelId"]!!.jsonPrimitive.content)
        assertEquals("NO-GO", channel["verdict"]!!.jsonPrimitive.content)
        assertEquals("GTIN_CHECK_DIGIT", channel["rule"]!!.jsonPrimitive.content)
    }

    @Test
    fun `validate_gtin reports an unknown channel as a tool error`() {
        val message = toolError(
            call(
                server(),
                "validate_gtin",
                buildJsonObject {
                    put("gtin", "4006381333931")
                    put("channelId", "nope")
                },
            ),
        )
        assertTrue(message.contains("Unknown channel: nope"))
    }

    @Test
    fun `check_channel_readiness returns GO and NO-GO with the failing rule`() {
        val server = server()
        val bp43 = structured(call(server, "check_channel_readiness", buildJsonObject { put("productId", "BP-43") }))
        assertEquals(0, bp43["go"]!!.jsonPrimitive.int)
        assertEquals(3, bp43["noGo"]!!.jsonPrimitive.int)
        bp43["results"]!!.jsonArray.forEach { result ->
            assertEquals("GTIN_CHECK_DIGIT", result.jsonObject["rule"]!!.jsonPrimitive.content)
        }
        val marketplace = structured(
            call(
                server,
                "check_channel_readiness",
                buildJsonObject {
                    put("productId", "BP-42")
                    put("channelId", "marketplace")
                },
            ),
        )
        assertEquals(1, marketplace["noGo"]!!.jsonPrimitive.int)
        assertEquals(
            "FEED_REQUIRED_FIELD_MISSING",
            marketplace["results"]!!.jsonArray.first().jsonObject["rule"]!!.jsonPrimitive.content,
        )
    }

    @Test
    fun `explain_attribute returns accepted and rejected evidence entries`() {
        val server = server()
        val conflict = structured(
            call(
                server,
                "explain_attribute",
                buildJsonObject {
                    put("productId", "BP-46")
                    put("attribute", "material")
                },
            ),
        )
        assertEquals(0, conflict["accepted"]!!.jsonPrimitive.int)
        assertEquals(2, conflict["rejected"]!!.jsonPrimitive.int)
        conflict["entries"]!!.jsonArray.forEach { entry ->
            assertEquals("R2", entry.jsonObject["rule"]!!.jsonPrimitive.content)
        }
        val accepted = structured(
            call(
                server,
                "explain_attribute",
                buildJsonObject {
                    put("productId", "BP-42")
                    put("attribute", "material")
                },
            ),
        )
        assertEquals(1, accepted["accepted"]!!.jsonPrimitive.int)
        assertEquals("supplier spec sheet", accepted["entries"]!!.jsonArray.first().jsonObject["source"]!!.jsonPrimitive.content)
    }

    @Test
    fun `find_fitment returns FITS with the covering edge or UNKNOWN with the missing dimension`() {
        val server = server()
        val fits = structured(
            call(
                server,
                "find_fitment",
                buildJsonObject {
                    put("productId", "BP-42")
                    put("year", 2015)
                    put("make", "Volkswagen")
                    put("model", "Golf VII")
                    put("engine", "2.0 TDI")
                    put("position", "front")
                },
            ),
        )
        assertEquals("FITS", fits["decision"]!!.jsonPrimitive.content)
        assertEquals("manufacturer sheet", fits["edge"]!!.jsonObject["source"]!!.jsonPrimitive.content)
        val unknown = structured(
            call(
                server,
                "find_fitment",
                buildJsonObject {
                    put("productId", "BP-43")
                    put("year", 2015)
                    put("make", "Volkswagen")
                    put("model", "Golf VII")
                    put("engine", "2.0 TDI")
                    put("position", "front")
                },
            ),
        )
        assertEquals("UNKNOWN", unknown["decision"]!!.jsonPrimitive.content)
        assertEquals("source", unknown["missing"]!!.jsonPrimitive.content)
    }

    @Test
    fun `unknown tool and unknown method return JSON-RPC errors`() {
        val server = server()
        val unknownTool = server.handle(
            request(
                1,
                "tools/call",
                buildJsonObject {
                    put("name", "nope")
                    put("arguments", buildJsonObject {})
                },
            ).toString(),
        )!!
        assertEquals(-32602, unknownTool["error"]!!.jsonObject["code"]!!.jsonPrimitive.int)
        val unknownMethod = server.handle(request(2, "nope/nope").toString())!!
        assertEquals(-32601, unknownMethod["error"]!!.jsonObject["code"]!!.jsonPrimitive.int)
    }

    @Test
    fun `notifications get no response and parse errors get -32700`() {
        val server = server()
        assertNull(server.handle("""{"jsonrpc":"2.0","method":"notifications/initialized"}"""))
        val parseError = server.handle("{not json")!!
        assertEquals(-32700, parseError["error"]!!.jsonObject["code"]!!.jsonPrimitive.int)
    }

    @Test
    fun `run reads newline-delimited JSON-RPC from stdin and writes responses to stdout`() {
        val input = listOf(
            request(
                1,
                "initialize",
                buildJsonObject {
                    put("protocolVersion", "2025-06-18")
                    put("capabilities", buildJsonObject {})
                    put("clientInfo", buildJsonObject { put("name", "test"); put("version", "1") })
                },
            ).toString(),
            "",
            request(2, "tools/list").toString(),
        ).joinToString("\n")
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val code = McpServer(
            CatalogTools.load(
                catalogPath = java.nio.file.Path.of("samples/catalog.csv"),
                channelsPath = java.nio.file.Path.of("samples/channels.json"),
            ),
        ).run(ByteArrayInputStream(input.toByteArray()), PrintStream(out), PrintStream(err))
        assertEquals(0, code)
        val lines = out.toString().trim().lines()
        assertEquals(2, lines.size)
        assertTrue(lines[0].contains("\"protocolVersion\""))
        assertTrue(lines[1].contains("search_products"))
        assertTrue(err.toString().isEmpty())
    }

    @Test
    fun `cli --mcp starts the stdio server`() {
        val input = listOf(
            request(1, "ping").toString(),
            request(2, "tools/call", buildJsonObject {
                put("name", "audit_catalog")
                put("arguments", buildJsonObject {})
            }).toString(),
        ).joinToString("\n")
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val code = Cli.run(
            arrayOf(
                "--mcp",
                "--catalog", "samples/catalog.csv",
                "--channels", "samples/channels.json",
                "--enrichment", "samples/enrichment.json",
                "--fitment", "samples/fitment.json",
                "--feed", "samples/feed.json",
                "--feed-schema", "samples/feed-schema.json",
            ),
            PrintStream(out),
            PrintStream(err),
            input = ByteArrayInputStream(input.toByteArray()),
        )
        assertEquals(0, code)
        val lines = out.toString().trim().lines()
        assertEquals(2, lines.size)
        assertTrue(lines[1].contains("structuredContent"))
        assertTrue(lines[1].contains("\"noGo\":18"))
        assertTrue(err.toString().isEmpty())
    }
}
