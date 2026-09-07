package auditor.adapter.outbound.enrichment

import auditor.application.error.InputException
import auditor.application.port.EnrichmentReader
import auditor.domain.enrichment.AttributeRule
import auditor.domain.enrichment.EnrichmentData
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import java.time.format.DateTimeParseException

class JsonEnrichmentReader : EnrichmentReader {
    private val json = Json

    override fun read(path: Path): EnrichmentData {
        if (!Files.exists(path)) throw InputException("Enrichment file not found: $path")
        val dto = try {
            json.decodeFromString<EnrichmentFileDto>(Files.readString(path).removePrefix("\uFEFF"))
        } catch (error: SerializationException) {
            throw InputException("Enrichment JSON is invalid: ${error.message}")
        }
        val asOf = dto.asOf?.let { parseDate(it, "asOf") }
        val rules = dto.attributeRules.map { it.toDomain() }
        validateRules(rules, asOf)
        val proposals = dto.proposals.map { proposal ->
            if (proposal.productId.isBlank()) {
                throw InputException("Enrichment proposal has a blank productId")
            }
            if (proposal.attribute.isBlank()) {
                throw InputException("Enrichment proposal for '${proposal.productId}' has a blank attribute")
            }
            if (proposal.value.isBlank()) {
                throw InputException(
                    "Enrichment proposal for '${proposal.productId}' attribute '${proposal.attribute}' has a blank value",
                )
            }
            val observedAt = proposal.observedAt?.let {
                parseDate(it, "observedAt for ${proposal.productId}/${proposal.attribute}")
            }
            proposal.toDomain(observedAt)
        }
        return EnrichmentData(asOf = asOf, attributeRules = rules, proposals = proposals)
    }

    private fun validateRules(rules: List<AttributeRule>, asOf: LocalDate?) {
        val seen = mutableSetOf<String>()
        rules.forEach { rule ->
            if (rule.attribute.isBlank()) throw InputException("Attribute rule has a blank attribute")
            if (!seen.add(rule.attribute.lowercase())) {
                throw InputException("Duplicate attribute rule: ${rule.attribute}")
            }
            if (rule.maxAgeDays != null && rule.maxAgeDays < 0) {
                throw InputException("Attribute rule '${rule.attribute}' has a negative maxAgeDays")
            }
            if (rule.maxAgeDays != null && asOf == null) {
                throw InputException("Enrichment file must set asOf when attribute rules use maxAgeDays")
            }
        }
    }

    private fun parseDate(value: String, field: String): LocalDate = try {
        LocalDate.parse(value.trim())
    } catch (error: DateTimeParseException) {
        throw InputException("Invalid date for $field: '$value' (expected YYYY-MM-DD)")
    }
}
