package auditor.domain.enrichment

data class AttributeRule(
    val attribute: String,
    val expectedUnit: String? = null,
    val maxAgeDays: Int? = null,
)
