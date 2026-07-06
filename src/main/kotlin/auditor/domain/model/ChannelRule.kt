package auditor.domain.model

data class ChannelRule(
    val id: String,
    val name: String,
    val requireGtin: Boolean = true,
    val allowMissingGtin: Boolean = false,
    val allowReserved: Boolean = false,
    val allowCoupon: Boolean = false,
    val requiredAttributes: List<String> = emptyList(),
    val requireFitment: Boolean = false,
)
