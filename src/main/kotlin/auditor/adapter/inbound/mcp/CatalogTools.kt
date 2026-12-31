package auditor.adapter.inbound.mcp

import auditor.application.error.InputException
import auditor.application.usecase.CatalogQueryUseCase
import auditor.application.usecase.LoadedAudit
import auditor.config.AppConfig
import auditor.domain.enrichment.EvidenceEntry
import auditor.domain.enrichment.EvidenceStatus
import auditor.domain.feed.BuiltFeed
import auditor.domain.fitment.FitmentClaim
import auditor.domain.fitment.FitmentDecision
import auditor.domain.fitment.FitmentEdge
import auditor.domain.model.GateCheck
import auditor.domain.model.GateResult
import auditor.domain.model.Product
import auditor.domain.model.Verdict
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.nio.file.Path

class ToolException(message: String) : RuntimeException(message)

class UnknownToolException(val toolName: String) : RuntimeException("Unknown tool: $toolName")

class CatalogTools private constructor(private val queries: CatalogQueryUseCase) {
    private val json = Json { encodeDefaults = true }

    fun definitions(): JsonArray = buildJsonArray {
        add(
            tool(
                name = "search_products",
                title = "Search products",
                description = "Search the catalog by id, name, GTIN or category. Returns each match with its per-channel verdict summary.",
                properties = buildJsonObject {
                    put("query", stringProperty("Case-insensitive text to match in id, name, GTIN or category."))
                    put("category", stringProperty("Exact category filter, case-insensitive."))
                    put(
                        "limit",
                        integerProperty(
                            "Maximum number of products to return (1-100, default 20).",
                            minimum = 1,
                            maximum = 100,
                            default = 20,
                        ),
                    )
                },
            ),
        )
        add(
            tool(
                name = "get_product",
                title = "Get product",
                description = "Return one product with its per-channel GO/NO-GO results and gate checks, enrichment evidence, fitment edges and claims, and built feed fields when configured.",
                properties = buildJsonObject {
                    put("id", stringProperty("Product id, for example BP-42."))
                },
                required = listOf("id"),
            ),
        )
        add(
            tool(
                name = "validate_gtin",
                title = "Validate GTIN",
                description = "Check a GTIN's format, GS1 check digit, reserved and coupon ranges. With channelId, also evaluate the channel's identity gate and return GO/NO-GO with the rule and reason.",
                properties = buildJsonObject {
                    put("gtin", stringProperty("GTIN-8, GTIN-12, GTIN-13 or GTIN-14 as digits."))
                    put("channelId", stringProperty("Optional channel id to evaluate the identity gate against."))
                },
                required = listOf("gtin"),
            ),
        )
        add(
            tool(
                name = "check_channel_readiness",
                title = "Check channel readiness",
                description = "Return the GO/NO-GO verdict, first failing rule, message and gate checks for a product across its channels, or for one channel when channelId is given.",
                properties = buildJsonObject {
                    put("productId", stringProperty("Product id, for example BP-43."))
                    put("channelId", stringProperty("Optional channel id; omit to check every channel."))
                },
                required = listOf("productId"),
            ),
        )
        add(
            tool(
                name = "explain_attribute",
                title = "Explain attribute evidence",
                description = "Return the enrichment evidence entries for a product, optionally filtered to one attribute: accepted or rejected, the rule (R1-R4), the source, the observed date and the reason.",
                properties = buildJsonObject {
                    put("productId", stringProperty("Product id, for example BP-46."))
                    put("attribute", stringProperty("Optional attribute name, for example material."))
                },
                required = listOf("productId"),
            ),
        )
        add(
            tool(
                name = "find_fitment",
                title = "Find fitment",
                description = "Evaluate a fitment claim against the fitment graph. Returns FITS with the covering edge and its source, or UNKNOWN with the missing dimension or missing provenance.",
                properties = buildJsonObject {
                    put("productId", stringProperty("Product id, for example BP-42."))
                    put("year", integerProperty("Vehicle year, for example 2015."))
                    put("make", stringProperty("Vehicle make, for example Volkswagen."))
                    put("model", stringProperty("Vehicle model, for example Golf VII."))
                    put("engine", stringProperty("Engine, for example 2.0 TDI."))
                    put("position", stringProperty("Position, for example front."))
                },
                required = listOf("productId"),
            ),
        )
        add(
            tool(
                name = "audit_catalog",
                title = "Audit catalog",
                description = "Return the catalog audit summary: product and channel counts, GO/NO-GO totals, per-channel scorecard, evidence accepted/rejected and feed valid/invalid when configured.",
                properties = buildJsonObject {},
            ),
        )
    }

    fun call(name: String, arguments: JsonObject): JsonObject = try {
        when (name) {
            "search_products" -> searchProducts(arguments)
            "get_product" -> getProduct(arguments)
            "validate_gtin" -> validateGtin(arguments)
            "check_channel_readiness" -> checkChannelReadiness(arguments)
            "explain_attribute" -> explainAttribute(arguments)
            "find_fitment" -> findFitment(arguments)
            "audit_catalog" -> auditCatalog()
            else -> throw UnknownToolException(name)
        }
    } catch (error: InputException) {
        throw ToolException(error.message ?: "Invalid input")
    }

    private fun searchProducts(args: JsonObject): JsonObject {
        val query = args.optionalString("query")
        val category = args.optionalString("category")
        val limit = (args.int("limit") ?: 20).coerceIn(1, 100)
        val result = queries.search(query, category, limit)
        return buildJsonObject {
            query?.let { put("query", it) }
            category?.let { put("category", it) }
            put("total", result.total)
            put("count", result.products.size)
            putJsonArray("products") { result.products.forEach { add(productSummary(it)) } }
        }
    }

    private fun getProduct(args: JsonObject): JsonObject {
        val id = args.requireString("id")
        val product = queries.product(id)
        return buildJsonObject {
            putJsonObject("product") {
                put("id", product.id)
                put("name", product.name)
                product.gtin?.let { put("gtin", it) }
                product.category?.let { put("category", it) }
            }
            putJsonArray("channels") { queries.results(id).forEach { add(gateResultJson(it)) } }
            putJsonArray("evidence") { queries.evidence(id).forEach { add(evidenceJson(it)) } }
            putJsonObject("fitment") {
                putJsonArray("edges") { queries.fitmentEdges(id).forEach { add(fitmentEdgeJson(it)) } }
                putJsonArray("claims") { queries.fitmentClaims(id).forEach { add(fitmentClaimJson(it)) } }
            }
            val feeds = queries.feeds(id)
            if (feeds.isNotEmpty()) {
                putJsonArray("feed") { feeds.forEach { add(builtFeedJson(it)) } }
            }
        }
    }

    private fun validateGtin(args: JsonObject): JsonObject {
        val gtin = args.requireString("gtin")
        val channelId = args.optionalString("channelId")
        val validation = queries.validateGtin(gtin, channelId)
        return buildJsonObject {
            put("gtin", gtin)
            put("valid", validation.check.valid)
            validation.check.length?.let { put("length", it) }
            validation.check.checkDigit?.let { put("checkDigit", it) }
            validation.check.rule?.let { put("rule", it) }
            put("message", validation.check.message)
            put("reserved", validation.reserved)
            put("coupon", validation.coupon)
            validation.channelCheck?.let { check ->
                putJsonObject("channel") {
                    put("channelId", validation.channelId)
                    put("verdict", check.verdict.label)
                    check.rule?.let { put("rule", it) }
                    put("message", check.message)
                }
            }
        }
    }

    private fun checkChannelReadiness(args: JsonObject): JsonObject {
        val productId = args.requireString("productId")
        val channelId = args.optionalString("channelId")
        val product = queries.product(productId)
        val results = queries.readiness(productId, channelId)
        val go = results.count { it.verdict == Verdict.GO }
        return buildJsonObject {
            put("productId", product.id)
            put("productName", product.name)
            put("go", go)
            put("noGo", results.size - go)
            putJsonArray("results") { results.forEach { add(gateResultJson(it)) } }
        }
    }

    private fun explainAttribute(args: JsonObject): JsonObject {
        val productId = args.requireString("productId")
        val attribute = args.optionalString("attribute")
        queries.product(productId)
        val entries = queries.evidence(productId, attribute)
        val accepted = entries.count { it.status == EvidenceStatus.ACCEPTED }
        return buildJsonObject {
            put("productId", productId)
            attribute?.let { put("attribute", it) }
            put("accepted", accepted)
            put("rejected", entries.size - accepted)
            putJsonArray("entries") { entries.forEach { add(evidenceJson(it)) } }
            if (entries.isEmpty()) {
                val suffix = attribute?.let { " and attribute '$it'" } ?: ""
                put("message", "No enrichment proposals for this product$suffix")
            }
        }
    }

    private fun findFitment(args: JsonObject): JsonObject {
        val productId = args.requireString("productId")
        val claim = FitmentClaim(
            productId = productId,
            year = args.int("year"),
            make = args.optionalString("make"),
            model = args.optionalString("model"),
            engine = args.optionalString("engine"),
            position = args.optionalString("position"),
        )
        val decision = queries.evaluateFitment(claim)
        return buildJsonObject {
            put("productId", productId)
            put("claim", fitmentClaimJson(claim))
            when (decision) {
                is FitmentDecision.Fits -> {
                    put("decision", "FITS")
                    put("edge", fitmentEdgeJson(decision.edge))
                    put("message", "FITS with covering edge from ${decision.edge.source ?: "an unknown source"}")
                }
                is FitmentDecision.Unknown -> {
                    put("decision", "UNKNOWN")
                    put("missing", decision.missing)
                    put("message", decision.message)
                }
            }
        }
    }

    private fun auditCatalog(): JsonObject {
        val report = queries.report()
        val failed = report.results.count { it.verdict == Verdict.NO_GO }
        val productCount = report.results.map { it.productId }.distinct().size
        val accepted = report.evidence.count { it.status == EvidenceStatus.ACCEPTED }
        return buildJsonObject {
            put("catalog", report.catalog)
            put("products", productCount)
            putJsonArray("channels") {
                report.scorecard.forEach { row ->
                    add(
                        buildJsonObject {
                            put("id", row.channelId)
                            put("name", row.channelName)
                            put("total", row.total)
                            put("passed", row.passed)
                            put("failed", row.failed)
                            put("passRate", row.passRate)
                        },
                    )
                }
            }
            putJsonObject("results") {
                put("total", report.results.size)
                put("go", report.results.size - failed)
                put("noGo", failed)
            }
            putJsonObject("evidence") {
                put("accepted", accepted)
                put("rejected", report.evidence.size - accepted)
            }
            if (report.feed.isNotEmpty()) {
                putJsonObject("feed") {
                    put("valid", report.feed.count { it.valid })
                    put("invalid", report.feed.count { !it.valid })
                }
            }
        }
    }

    private fun productSummary(product: Product): JsonObject = buildJsonObject {
        put("id", product.id)
        put("name", product.name)
        product.gtin?.let { put("gtin", it) }
        product.category?.let { put("category", it) }
        putJsonArray("channels") {
            queries.results(product.id).forEach { result ->
                add(
                    buildJsonObject {
                        put("channelId", result.channelId)
                        put("verdict", result.verdict.label)
                        result.rule?.let { put("rule", it) }
                    },
                )
            }
        }
    }

    private fun gateResultJson(result: GateResult): JsonObject = buildJsonObject {
        put("channelId", result.channelId)
        put("channelName", result.channelName)
        put("verdict", result.verdict.label)
        result.rule?.let { put("rule", it) }
        put("message", result.message)
        putJsonArray("checks") { result.checks.forEach { add(gateCheckJson(it)) } }
    }

    private fun gateCheckJson(check: GateCheck): JsonObject = buildJsonObject {
        put("gate", check.gate)
        put("verdict", check.verdict.label)
        check.rule?.let { put("rule", it) }
        put("message", check.message)
    }

    private fun evidenceJson(entry: EvidenceEntry): JsonObject = buildJsonObject {
        put("attribute", entry.attribute)
        put("value", entry.value)
        entry.unit?.let { put("unit", it) }
        entry.source?.let { put("source", it) }
        entry.observedAt?.let { put("observedAt", it.toString()) }
        put("status", entry.status.name.lowercase())
        entry.rule?.let { put("rule", it) }
        put("reason", entry.reason)
    }

    private fun fitmentEdgeJson(edge: FitmentEdge): JsonObject = buildJsonObject {
        edge.year?.let { put("year", it) }
        edge.make?.let { put("make", it) }
        edge.model?.let { put("model", it) }
        edge.engine?.let { put("engine", it) }
        edge.position?.let { put("position", it) }
        edge.source?.let { put("source", it) }
    }

    private fun fitmentClaimJson(claim: FitmentClaim): JsonObject = buildJsonObject {
        claim.year?.let { put("year", it) }
        claim.make?.let { put("make", it) }
        claim.model?.let { put("model", it) }
        claim.engine?.let { put("engine", it) }
        claim.position?.let { put("position", it) }
    }

    private fun builtFeedJson(feed: BuiltFeed): JsonObject = buildJsonObject {
        put("channelId", feed.channelId)
        put("valid", feed.valid)
        putJsonArray("missingRequired") { feed.missingRequired.forEach { add(it) } }
        putJsonArray("fields") {
            feed.fields.forEach { field ->
                add(
                    buildJsonObject {
                        put("name", field.name)
                        put("status", field.status.name.lowercase())
                        field.value?.let { put("value", it) }
                        field.source?.let { put("source", it) }
                        field.reason?.let { put("reason", it) }
                    },
                )
            }
        }
    }

    private fun tool(
        name: String,
        title: String,
        description: String,
        properties: JsonObject,
        required: List<String> = emptyList(),
    ): JsonObject = buildJsonObject {
        put("name", name)
        put("title", title)
        put("description", description)
        put(
            "inputSchema",
            buildJsonObject {
                put("type", "object")
                put("properties", properties)
                if (required.isNotEmpty()) {
                    put("required", buildJsonArray { required.forEach { add(it) } })
                }
                put("additionalProperties", false)
            },
        )
        put(
            "annotations",
            buildJsonObject {
                put("readOnlyHint", true)
                put("destructiveHint", false)
                put("idempotentHint", true)
                put("openWorldHint", false)
            },
        )
    }

    private fun stringProperty(description: String): JsonObject = buildJsonObject {
        put("type", "string")
        put("description", description)
    }

    private fun integerProperty(
        description: String,
        minimum: Int? = null,
        maximum: Int? = null,
        default: Int? = null,
    ): JsonObject = buildJsonObject {
        put("type", "integer")
        put("description", description)
        minimum?.let { put("minimum", it) }
        maximum?.let { put("maximum", it) }
        default?.let { put("default", it) }
    }

    private fun JsonObject.string(name: String): String? =
        (this[name] as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonObject.optionalString(name: String): String? =
        string(name)?.trim()?.takeIf { it.isNotEmpty() }

    private fun JsonObject.requireString(name: String): String =
        optionalString(name) ?: throw ToolException("Missing required argument: $name")

    private fun JsonObject.int(name: String): Int? =
        (this[name] as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull

    companion object {
        fun load(
            catalogPath: Path,
            channelsPath: Path,
            enrichmentPath: Path? = null,
            fitmentPath: Path? = null,
            feedPath: Path? = null,
            feedSchemaPath: Path? = null,
        ): CatalogTools {
            val loaded: LoadedAudit = AppConfig.useCase().load(
                catalogPath = catalogPath,
                channelsPath = channelsPath,
                enrichmentPath = enrichmentPath,
                fitmentPath = fitmentPath,
                feedPath = feedPath,
                feedSchemaPath = feedSchemaPath,
            )
            return from(loaded)
        }

        fun from(loaded: LoadedAudit): CatalogTools = CatalogTools(AppConfig.queryUseCase(loaded))
    }
}
