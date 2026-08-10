package auditor.domain.feed

data class FeedProduct(
    val productId: String,
    val fields: List<FeedField> = emptyList(),
)
