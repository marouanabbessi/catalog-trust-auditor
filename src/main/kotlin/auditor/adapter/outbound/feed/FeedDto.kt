package auditor.adapter.outbound.feed

import auditor.domain.feed.FeedField
import auditor.domain.feed.FeedProduct
import kotlinx.serialization.Serializable

@Serializable
data class FeedFieldDto(
    val name: String,
    val value: String? = null,
    val source: String? = null,
) {
    fun toDomain() = FeedField(
        name = name.trim(),
        value = value?.trim()?.ifEmpty { null },
        source = source?.trim()?.ifEmpty { null },
    )
}

@Serializable
data class FeedProductDto(
    val productId: String,
    val fields: List<FeedFieldDto> = emptyList(),
) {
    fun toDomain() = FeedProduct(
        productId = productId.trim(),
        fields = fields.map { it.toDomain() },
    )
}

@Serializable
data class FeedFileDto(
    val products: List<FeedProductDto> = emptyList(),
)
