package auditor.domain.gtin

data class GtinCheck(
    val valid: Boolean,
    val rule: String? = null,
    val message: String,
    val length: Int? = null,
    val checkDigit: Int? = null,
)
