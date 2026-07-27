package auditor.domain.enrichment

import java.time.LocalDate

enum class EvidenceStatus {
    ACCEPTED,
    REJECTED,
}

data class EvidenceEntry(
    val productId: String,
    val attribute: String,
    val value: String,
    val unit: String? = null,
    val source: String? = null,
    val observedAt: LocalDate? = null,
    val status: EvidenceStatus,
    val rule: String? = null,
    val reason: String,
)
