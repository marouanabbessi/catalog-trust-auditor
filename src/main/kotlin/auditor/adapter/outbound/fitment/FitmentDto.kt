package auditor.adapter.outbound.fitment

import auditor.domain.fitment.FitmentClaim
import auditor.domain.fitment.FitmentEdge
import kotlinx.serialization.Serializable

@Serializable
data class FitmentEdgeDto(
    val productId: String,
    val year: Int? = null,
    val make: String? = null,
    val model: String? = null,
    val engine: String? = null,
    val position: String? = null,
    val source: String? = null,
) {
    fun toDomain() = FitmentEdge(
        productId = productId.trim(),
        year = year,
        make = make?.trim()?.ifEmpty { null },
        model = model?.trim()?.ifEmpty { null },
        engine = engine?.trim()?.ifEmpty { null },
        position = position?.trim()?.ifEmpty { null },
        source = source?.trim()?.ifEmpty { null },
    )
}

@Serializable
data class FitmentClaimDto(
    val productId: String,
    val year: Int? = null,
    val make: String? = null,
    val model: String? = null,
    val engine: String? = null,
    val position: String? = null,
) {
    fun toDomain() = FitmentClaim(
        productId = productId.trim(),
        year = year,
        make = make?.trim()?.ifEmpty { null },
        model = model?.trim()?.ifEmpty { null },
        engine = engine?.trim()?.ifEmpty { null },
        position = position?.trim()?.ifEmpty { null },
    )
}

@Serializable
data class FitmentFileDto(
    val edges: List<FitmentEdgeDto> = emptyList(),
    val claims: List<FitmentClaimDto> = emptyList(),
)
