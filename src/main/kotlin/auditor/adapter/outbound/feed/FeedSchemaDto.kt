package auditor.adapter.outbound.feed

import auditor.domain.feed.FeedSchema
import kotlinx.serialization.Serializable

@Serializable
data class FeedSchemaDto(
    val channelId: String,
    val requiredFields: List<String> = emptyList(),
    val allowedFields: List<String>? = null,
) {
    fun toDomain() = FeedSchema(
        channelId = channelId.trim(),
        requiredFields = requiredFields.map { it.trim() },
        allowedFields = allowedFields?.map { it.trim() },
    )
}

@Serializable
data class FeedSchemasDto(
    val schemas: List<FeedSchemaDto> = emptyList(),
)
