package auditor.domain.service

import auditor.domain.enrichment.EnrichmentEvaluator
import auditor.domain.enrichment.EnrichmentGate
import auditor.domain.feed.FeedBuilder
import auditor.domain.feed.FeedGate
import auditor.domain.fitment.FitmentGate
import auditor.domain.fitment.FitmentGraph
import auditor.domain.gate.Gate
import auditor.domain.gtin.GtinGate
import auditor.domain.model.AuditContext
import auditor.domain.model.AuditReport
import auditor.domain.model.ChannelRule
import auditor.domain.model.ChannelScorecard
import auditor.domain.model.GateResult
import auditor.domain.model.Product
import auditor.domain.model.Verdict

class AuditCatalog(
    private val gates: List<Gate> = listOf(GtinGate(), EnrichmentGate(), FitmentGate(), FeedGate()),
) {
    fun audit(
        products: List<Product>,
        channels: List<ChannelRule>,
        catalogName: String,
        context: AuditContext = AuditContext(),
    ): AuditReport {
        val enrichmentEvaluation = EnrichmentEvaluator().evaluate(context.enrichment)
        val fitmentGraph = FitmentGraph(context.fitment.edges)
        val feedConfigured = context.feed.products.isNotEmpty() || context.feedSchemas.isNotEmpty()
        val builtFeeds = if (feedConfigured) {
            FeedBuilder().buildAll(products, channels, context.feed, context.feedSchemas)
        } else {
            emptyList()
        }
        val auditContext = context.copy(
            enrichmentEvaluation = enrichmentEvaluation,
            fitmentGraph = fitmentGraph,
            builtFeeds = builtFeeds.associateBy { it.productId to it.channelId },
        )
        val results = products.flatMap { product ->
            channels.map { channel ->
                val checks = gates.map { it.evaluate(product, channel, auditContext) }
                val failed = checks.firstOrNull { it.verdict == Verdict.NO_GO }
                GateResult(
                    productId = product.id,
                    productName = product.name,
                    gtin = product.gtin?.trim()?.ifEmpty { null },
                    channelId = channel.id,
                    channelName = channel.name,
                    verdict = if (failed == null) Verdict.GO else Verdict.NO_GO,
                    rule = failed?.rule,
                    message = failed?.message ?: "All gates passed",
                    checks = checks,
                )
            }
        }
        val scorecard = channels.map { channel ->
            val channelResults = results.filter { it.channelId == channel.id }
            val passed = channelResults.count { it.verdict == Verdict.GO }
            val total = channelResults.size
            ChannelScorecard(
                channelId = channel.id,
                channelName = channel.name,
                total = total,
                passed = passed,
                failed = total - passed,
                passRate = if (total == 0) 0.0 else passed.toDouble() / total,
            )
        }
        return AuditReport(
            catalog = catalogName,
            channels = channels.map { it.id },
            results = results,
            scorecard = scorecard,
            evidence = enrichmentEvaluation.entries,
            feed = builtFeeds,
        )
    }
}
