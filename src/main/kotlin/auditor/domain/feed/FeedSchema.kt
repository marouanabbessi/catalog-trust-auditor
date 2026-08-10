package auditor.domain.feed

data class FeedSchema(
    val channelId: String,
    val requiredFields: List<String> = emptyList(),
    val allowedFields: List<String>? = null,
)
