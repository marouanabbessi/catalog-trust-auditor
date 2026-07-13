package auditor.domain.model

data class GateResult(
    val productId: String,
    val productName: String,
    val gtin: String?,
    val channelId: String,
    val channelName: String,
    val verdict: Verdict,
    val rule: String? = null,
    val message: String,
    val checks: List<GateCheck> = emptyList(),
)
