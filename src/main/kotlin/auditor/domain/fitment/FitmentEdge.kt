package auditor.domain.fitment

data class FitmentEdge(
    val productId: String,
    val year: Int? = null,
    val make: String? = null,
    val model: String? = null,
    val engine: String? = null,
    val position: String? = null,
    val source: String? = null,
)
