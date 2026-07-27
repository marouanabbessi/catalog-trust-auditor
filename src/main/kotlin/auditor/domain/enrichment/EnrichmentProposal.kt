package auditor.domain.enrichment

import java.time.LocalDate

data class EnrichmentProposal(
    val productId: String,
    val attribute: String,
    val value: String,
    val source: String? = null,
    val unit: String? = null,
    val observedAt: LocalDate? = null,
)
