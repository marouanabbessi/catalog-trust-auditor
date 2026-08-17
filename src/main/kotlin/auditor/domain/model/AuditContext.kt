package auditor.domain.model

import auditor.domain.enrichment.EnrichmentData
import auditor.domain.enrichment.EnrichmentEvaluation
import auditor.domain.feed.BuiltFeed
import auditor.domain.feed.FeedData
import auditor.domain.feed.FeedSchema
import auditor.domain.fitment.FitmentData
import auditor.domain.fitment.FitmentGraph

data class AuditContext(
    val enrichment: EnrichmentData = EnrichmentData(),
    val fitment: FitmentData = FitmentData(),
    val feed: FeedData = FeedData(),
    val feedSchemas: Map<String, FeedSchema> = emptyMap(),
    val enrichmentEvaluation: EnrichmentEvaluation? = null,
    val fitmentGraph: FitmentGraph? = null,
    val builtFeeds: Map<Pair<String, String>, BuiltFeed> = emptyMap(),
)
