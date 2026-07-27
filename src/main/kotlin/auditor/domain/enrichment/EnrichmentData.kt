package auditor.domain.enrichment

import java.time.LocalDate

data class EnrichmentData(
    val asOf: LocalDate? = null,
    val attributeRules: List<AttributeRule> = emptyList(),
    val proposals: List<EnrichmentProposal> = emptyList(),
)
