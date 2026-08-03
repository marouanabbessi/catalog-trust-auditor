package auditor.domain.fitment

class FitmentGraph(private val edges: List<FitmentEdge>) {
    fun evaluate(claim: FitmentClaim): FitmentDecision {
        val productEdges = edges.filter { it.productId == claim.productId }
        if (productEdges.isEmpty()) {
            return FitmentDecision.Unknown("part", "No fitment edges for product ${claim.productId}")
        }
        val dimensions = listOf(
            "year" to claim.year,
            "make" to claim.make,
            "model" to claim.model,
            "engine" to claim.engine,
            "position" to claim.position,
        )
        var candidates = productEdges
        for ((name, value) in dimensions) {
            if (value == null) continue
            val next = candidates.filter { edge -> matches(edge, name, value) }
            if (next.isEmpty()) {
                return FitmentDecision.Unknown(
                    name,
                    "No covering edge for ${claim.productId}; missing $name",
                )
            }
            candidates = next
        }
        val proven = candidates.firstOrNull { !it.source.isNullOrBlank() }
        if (proven == null) {
            return FitmentDecision.Unknown(
                "source",
                "Matching fitment edge for ${claim.productId} has no provenance",
            )
        }
        return FitmentDecision.Fits(proven)
    }

    private fun matches(edge: FitmentEdge, dimension: String, value: Any): Boolean = when (dimension) {
        "year" -> edge.year == value
        "make" -> edge.make?.equals(value as String, ignoreCase = true) == true
        "model" -> edge.model?.equals(value as String, ignoreCase = true) == true
        "engine" -> edge.engine?.equals(value as String, ignoreCase = true) == true
        "position" -> edge.position?.equals(value as String, ignoreCase = true) == true
        else -> false
    }
}
