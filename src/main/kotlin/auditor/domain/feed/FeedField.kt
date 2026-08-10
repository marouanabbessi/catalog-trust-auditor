package auditor.domain.feed

data class FeedField(
    val name: String,
    val value: String? = null,
    val source: String? = null,
)
