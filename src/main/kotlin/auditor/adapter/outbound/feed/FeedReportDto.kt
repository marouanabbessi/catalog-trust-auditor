package auditor.adapter.outbound.feed

import auditor.domain.feed.BuiltFeed
import auditor.domain.feed.BuiltFeedField
import kotlinx.serialization.Serializable

@Serializable
data class BuiltFeedFieldDto(
    val name: String,
    val status: String,
    val value: String? = null,
    val source: String? = null,
    val reason: String? = null,
)

@Serializable
data class BuiltFeedDto(
    val productId: String,
    val channelId: String,
    val valid: Boolean,
    val missingRequired: List<String>,
    val fields: List<BuiltFeedFieldDto>,
)

@Serializable
data class FeedReportDto(
    val feeds: List<BuiltFeedDto>,
)

fun BuiltFeed.toDto() = BuiltFeedDto(
    productId = productId,
    channelId = channelId,
    valid = valid,
    missingRequired = missingRequired,
    fields = fields.map { it.toDto() },
)

fun BuiltFeedField.toDto() = BuiltFeedFieldDto(
    name = name,
    status = status.name.lowercase(),
    value = value,
    source = source,
    reason = reason,
)
