package auditor.domain.model

import auditor.domain.enrichment.EvidenceEntry
import auditor.domain.feed.BuiltFeed

data class AuditReport(
    val catalog: String,
    val channels: List<String>,
    val results: List<GateResult>,
    val scorecard: List<ChannelScorecard>,
    val evidence: List<EvidenceEntry> = emptyList(),
    val feed: List<BuiltFeed> = emptyList(),
)
