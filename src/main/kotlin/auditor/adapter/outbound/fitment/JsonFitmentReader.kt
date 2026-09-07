package auditor.adapter.outbound.fitment

import auditor.application.error.InputException
import auditor.application.port.FitmentReader
import auditor.domain.fitment.FitmentData
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path

class JsonFitmentReader : FitmentReader {
    private val json = Json

    override fun read(path: Path): FitmentData {
        if (!Files.exists(path)) throw InputException("Fitment file not found: $path")
        val dto = try {
            json.decodeFromString<FitmentFileDto>(Files.readString(path).removePrefix("\uFEFF"))
        } catch (error: SerializationException) {
            throw InputException("Fitment JSON is invalid: ${error.message}")
        }
        dto.edges.forEach { edge ->
            if (edge.productId.isBlank()) throw InputException("Fitment edge has a blank productId")
            validateYear(edge.year, "edge for ${edge.productId}")
        }
        dto.claims.forEach { claim ->
            if (claim.productId.isBlank()) throw InputException("Fitment claim has a blank productId")
            validateYear(claim.year, "claim for ${claim.productId}")
        }
        return FitmentData(
            edges = dto.edges.map { it.toDomain() },
            claims = dto.claims.map { it.toDomain() },
        )
    }

    private fun validateYear(year: Int?, context: String) {
        if (year != null && year !in 1900..2100) {
            throw InputException("Fitment $context has an invalid year: $year")
        }
    }
}
