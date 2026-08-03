package auditor.domain.fitment

data class FitmentData(
    val edges: List<FitmentEdge> = emptyList(),
    val claims: List<FitmentClaim> = emptyList(),
)
