package auditor.adapter.outbound.channels

import auditor.domain.model.ChannelRule
import kotlinx.serialization.Serializable

@Serializable
data class ChannelRuleDto(
    val id: String,
    val name: String,
    val requireGtin: Boolean = true,
    val allowMissingGtin: Boolean = false,
    val allowReserved: Boolean = false,
    val allowCoupon: Boolean = false,
    val requiredAttributes: List<String> = emptyList(),
    val requireFitment: Boolean = false,
) {
    fun toDomain() = ChannelRule(
        id = id.trim(),
        name = name.trim(),
        requireGtin = requireGtin,
        allowMissingGtin = allowMissingGtin,
        allowReserved = allowReserved,
        allowCoupon = allowCoupon,
        requiredAttributes = requiredAttributes.map { it.trim() },
        requireFitment = requireFitment,
    )
}

@Serializable
data class ChannelRulesDto(
    val channels: List<ChannelRuleDto>,
)
