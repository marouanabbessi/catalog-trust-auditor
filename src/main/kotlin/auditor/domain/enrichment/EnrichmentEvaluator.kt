package auditor.domain.enrichment

import java.time.temporal.ChronoUnit

class EnrichmentEvaluator {
    fun evaluate(data: EnrichmentData): EnrichmentEvaluation {
        val rules = data.attributeRules.associateBy { it.attribute.trim().lowercase() }
        val groups = data.proposals.groupBy { it.productId to it.attribute.trim().lowercase() }
        val conflicts = groups.mapValues { (_, proposals) ->
            val sourced = proposals.filter { !it.source.isNullOrBlank() }
            val distinct = sourced.map { proposal ->
                val value = proposal.value.trim()
                val unit = proposal.unit?.trim()?.ifEmpty { null }
                (value to unit?.lowercase()) to (if (unit == null) value else "$value $unit")
            }.distinctBy { it.first }
            if (distinct.size > 1) distinct.map { it.second } else emptyList()
        }
        val entries = data.proposals.map { proposal ->
            val attribute = proposal.attribute.trim()
            val attributeKey = attribute.lowercase()
            val value = proposal.value.trim()
            val source = proposal.source?.trim()?.ifEmpty { null }
            val unit = proposal.unit?.trim()?.ifEmpty { null }
            val observedAt = proposal.observedAt
            val asOf = data.asOf
            val rule = rules[attributeKey]
            val maxAgeDays = rule?.maxAgeDays
            val conflictValues = conflicts[proposal.productId to attributeKey].orEmpty()
            when {
                source == null -> rejected(
                    proposal, attribute, value, unit, source, "R1",
                    "'$value' is unsupported by any source.",
                )
                conflictValues.isNotEmpty() -> rejected(
                    proposal, attribute, value, unit, source, "R2",
                    "Conflicting values for '$attribute': ${conflictValues.joinToString(", ")}",
                )
                asOf != null && observedAt != null && observedAt.isAfter(asOf) -> rejected(
                    proposal, attribute, value, unit, source, "R3",
                    "Evidence for '$attribute' is dated in the future: observed $observedAt, asOf is $asOf",
                )
                maxAgeDays != null && observedAt == null -> rejected(
                    proposal, attribute, value, unit, source, "R3",
                    "Evidence for '$attribute' has no observation date; max age is $maxAgeDays days",
                )
                maxAgeDays != null && asOf == null -> rejected(
                    proposal, attribute, value, unit, source, "R3",
                    "Cannot evaluate staleness for '$attribute': asOf date is missing",
                )
                maxAgeDays != null && observedAt != null && asOf != null &&
                    ChronoUnit.DAYS.between(observedAt, asOf) > maxAgeDays -> rejected(
                    proposal, attribute, value, unit, source, "R3",
                    "Evidence for '$attribute' is stale: observed $observedAt, max age is $maxAgeDays days",
                )
                rule?.expectedUnit != null &&
                    (unit == null || !unit.equals(rule.expectedUnit, ignoreCase = true)) -> rejected(
                    proposal, attribute, value, unit, source, "R4",
                    "Unit mismatch for '$attribute': expected ${rule.expectedUnit}, got ${unit ?: "none"}",
                )
                else -> EvidenceEntry(
                    productId = proposal.productId,
                    attribute = attribute,
                    value = value,
                    unit = unit,
                    source = source,
                    observedAt = observedAt,
                    status = EvidenceStatus.ACCEPTED,
                    rule = null,
                    reason = "$source → $attribute = $value${unit?.let { " $it" } ?: ""}",
                )
            }
        }
        return EnrichmentEvaluation(entries)
    }

    private fun rejected(
        proposal: EnrichmentProposal,
        attribute: String,
        value: String,
        unit: String?,
        source: String?,
        rule: String,
        reason: String,
    ) = EvidenceEntry(
        productId = proposal.productId,
        attribute = attribute,
        value = value,
        unit = unit,
        source = source,
        observedAt = proposal.observedAt,
        status = EvidenceStatus.REJECTED,
        rule = rule,
        reason = reason,
    )
}
