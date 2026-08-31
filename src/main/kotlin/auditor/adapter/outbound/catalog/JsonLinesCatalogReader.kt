package auditor.adapter.outbound.catalog

import auditor.application.error.InputException
import auditor.application.port.CatalogReader
import auditor.domain.model.Product
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path

class JsonLinesCatalogReader : CatalogReader {
    private val json = Json

    override fun read(path: Path): List<Product> {
        val products = mutableListOf<Product>()
        Files.readString(path).removePrefix("\uFEFF").lines().forEachIndexed { index, line ->
            if (line.isBlank()) return@forEachIndexed
            try {
                products.add(json.decodeFromString<ProductDto>(line).toDomain())
            } catch (error: SerializationException) {
                throw InputException("Catalog JSONL line ${index + 1} is invalid: ${error.message}")
            }
        }
        if (products.isEmpty()) throw InputException("Catalog JSONL has no product rows: $path")
        return products
    }
}
