package auditor.domain.model

data class GateCheck(
    val gate: String,
    val verdict: Verdict,
    val rule: String? = null,
    val message: String,
)
