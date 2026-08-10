package auditor.domain.feed

enum class FeedFieldStatus {
    MAPPED,
    DROPPED,
}

data class BuiltFeedField(
    val name: String,
    val status: FeedFieldStatus,
    val value: String? = null,
    val source: String? = null,
    val reason: String? = null,
)

data class BuiltFeed(
    val productId: String,
    val channelId: String,
    val fields: List<BuiltFeedField>,
    val missingRequired: List<String>,
    val valid: Boolean,
)
