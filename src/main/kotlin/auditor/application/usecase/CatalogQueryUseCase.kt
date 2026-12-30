package auditor.application.usecase

import auditor.application.error.InputException
import auditor.domain.enrichment.EvidenceEntry
import auditor.domain.feed.BuiltFeed
import auditor.domain.fitment.FitmentClaim
import auditor.domain.fitment.FitmentDecision
import auditor.domain.fitment.FitmentEdge
import auditor.domain.fitment.FitmentGraph
import auditor.domain.gtin.Gtin
import auditor.domain.gtin.GtinCheck
import auditor.domain.gtin.GtinGate
import auditor.domain.model.AuditContext
import auditor.domain.model.AuditReport
import auditor.domain.model.ChannelRule
import auditor.domain.model.GateCheck
import auditor.domain.model.GateResult
import auditor.domain.model.Product

data class ProductSearchResult(
    val products: List<Product>,
    val total: Int,
)

data class GtinValidation(
    val check: GtinCheck,
    val reserved: Boolean,
    val coupon: Boolean,
    val channelId: String? = null,
    val channelCheck: GateCheck? = null,
)

class CatalogQueryUseCase(private val loaded: LoadedAudit) {
    private val productsById = loaded.products.associateBy { it.id }
    private val channelsById = loaded.channels.associateBy { it.id }
    private val resultsByProduct = loaded.report.results.groupBy { it.productId }
    private val evidenceByProduct = loaded.report.evidence.groupBy { it.productId }
    private val feedsByProduct = loaded.report.feed.groupBy { it.productId }
    private val fitmentGraph = FitmentGraph(loaded.fitment.edges)

    fun report(): AuditReport = loaded.report

    fun products(): List<Product> = loaded.products

    fun channels(): List<ChannelRule> = loaded.channels

    fun product(id: String): Product =
        productsById[id] ?: throw InputException("Product not found: $id")

    fun channel(id: String): ChannelRule =
        channelsById[id] ?: throw InputException("Unknown channel: $id")

    fun results(productId: String): List<GateResult> {
        product(productId)
        return resultsByProduct[productId].orEmpty()
    }

    fun readiness(productId: String, channelId: String?): List<GateResult> {
        product(productId)
        val results = resultsByProduct[productId].orEmpty()
        if (channelId == null) return results
        channel(channelId)
        return results.filter { it.channelId == channelId }
    }

    fun evidence(productId: String, attribute: String? = null): List<EvidenceEntry> {
        product(productId)
        return evidenceByProduct[productId].orEmpty().filter {
            attribute == null || it.attribute.equals(attribute, ignoreCase = true)
        }
    }

    fun feeds(productId: String): List<BuiltFeed> {
        product(productId)
        return feedsByProduct[productId].orEmpty()
    }

    fun fitmentEdges(productId: String): List<FitmentEdge> {
        product(productId)
        return loaded.fitment.edges.filter { it.productId == productId }
    }

    fun fitmentClaims(productId: String): List<FitmentClaim> {
        product(productId)
        return loaded.fitment.claims.filter { it.productId == productId }
    }

    fun search(query: String?, category: String?, limit: Int): ProductSearchResult {
        val needle = query?.trim()?.lowercase().orEmpty()
        val categoryKey = category?.trim()?.lowercase().orEmpty()
        val matches = loaded.products.filter { product ->
            val matchesQuery = needle.isEmpty() || listOfNotNull(
                product.id,
                product.name,
                product.gtin,
                product.category,
            ).any { it.lowercase().contains(needle) }
            val matchesCategory = categoryKey.isEmpty() || product.category?.lowercase() == categoryKey
            matchesQuery && matchesCategory
        }
        return ProductSearchResult(products = matches.take(limit.coerceAtLeast(0)), total = matches.size)
    }

    fun validateGtin(gtin: String, channelId: String?): GtinValidation {
        val check = Gtin.check(gtin)
        val reserved = Gtin.isReserved(gtin)
        val coupon = Gtin.isCoupon(gtin)
        if (channelId == null) return GtinValidation(check, reserved, coupon)
        val rule = channel(channelId)
        val gate = GtinGate().evaluate(Product(id = "", name = "", gtin = gtin), rule, AuditContext())
        return GtinValidation(check, reserved, coupon, channelId, gate)
    }

    fun evaluateFitment(claim: FitmentClaim): FitmentDecision {
        product(claim.productId)
        return fitmentGraph.evaluate(claim)
    }
}
