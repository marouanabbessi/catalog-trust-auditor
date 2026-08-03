package auditor.domain.fitment

sealed interface FitmentDecision {
    data class Fits(val edge: FitmentEdge) : FitmentDecision
    data class Unknown(val missing: String, val message: String) : FitmentDecision
}
