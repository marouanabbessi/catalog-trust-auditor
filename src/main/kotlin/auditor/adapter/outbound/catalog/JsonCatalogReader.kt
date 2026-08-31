package auditor.adapter.outbound.catalog

import auditor.application.error.InputException
import auditor.application.port.CatalogReader
import auditor.domain.model.Product
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path

class JsonCatalogReader : CatalogReader {
    private val json = Json

    override fun read(path: Path): List<Product> {
        val text = Files.readString(path).removePrefix("\uFEFF").trim()
        val products = try {
            if (text.startsWith("[")) {
                json.decodeFromString<List<ProductDto>>(text).map { it.toDomain() }
            } else {
                json.decodeFromString<CatalogFileDto>(text).products.map { it.toDomain() }
            }
        } catch (error: SerializationException) {
            throw InputException("Catalog JSON is invalid: ${error.message}")
        }
        if (products.isEmpty()) throw InputException("Catalog JSON has no product rows: $path")
        return products
    }
}
