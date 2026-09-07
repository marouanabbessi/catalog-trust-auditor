package auditor.adapter.outbound.enrichment

import auditor.domain.enrichment.AttributeRule
import auditor.domain.enrichment.EnrichmentProposal
import kotlinx.serialization.Serializable
import java.time.LocalDate

@Serializable
data class AttributeRuleDto(
    val attribute: String,
    val expectedUnit: String? = null,
    val maxAgeDays: Int? = null,
) {
    fun toDomain() = AttributeRule(
        attribute = attribute.trim(),
        expectedUnit = expectedUnit?.trim()?.ifEmpty { null },
        maxAgeDays = maxAgeDays,
    )
}

@Serializable
data class EnrichmentProposalDto(
    val productId: String,
    val attribute: String,
    val value: String,
    val source: String? = null,
    val unit: String? = null,
    val observedAt: String? = null,
) {
    fun toDomain(observedAtDate: LocalDate?) = EnrichmentProposal(
        productId = productId.trim(),
        attribute = attribute.trim(),
        value = value.trim(),
        source = source?.trim()?.ifEmpty { null },
        unit = unit?.trim()?.ifEmpty { null },
        observedAt = observedAtDate,
    )
}

@Serializable
data class EnrichmentFileDto(
    val asOf: String? = null,
    val attributeRules: List<AttributeRuleDto> = emptyList(),
    val proposals: List<EnrichmentProposalDto> = emptyList(),
)
