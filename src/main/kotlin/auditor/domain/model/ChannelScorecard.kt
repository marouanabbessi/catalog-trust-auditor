package auditor.domain.model

data class ChannelScorecard(
    val channelId: String,
    val channelName: String,
    val total: Int,
    val passed: Int,
    val failed: Int,
    val passRate: Double,
)
