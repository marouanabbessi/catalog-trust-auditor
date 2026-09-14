package auditor.adapter.outbound.feed

import auditor.application.error.InputException
import auditor.application.port.FeedReader
import auditor.domain.feed.FeedData
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path

class JsonFeedReader : FeedReader {
    private val json = Json

    override fun read(path: Path): FeedData {
        if (!Files.exists(path)) throw InputException("Feed file not found: $path")
        val dto = try {
            json.decodeFromString<FeedFileDto>(Files.readString(path).removePrefix("\uFEFF"))
        } catch (error: SerializationException) {
            throw InputException("Feed JSON is invalid: ${error.message}")
        }
        val seenProducts = mutableSetOf<String>()
        dto.products.forEach { product ->
            if (product.productId.isBlank()) throw InputException("Feed product has a blank productId")
            if (!seenProducts.add(product.productId.trim())) {
                throw InputException("Duplicate feed product: ${product.productId}")
            }
            val seenFields = mutableSetOf<String>()
            product.fields.forEach { field ->
                if (field.name.isBlank()) {
                    throw InputException("Feed product '${product.productId}' has a blank field name")
                }
                if (!seenFields.add(field.name.trim())) {
                    throw InputException("Feed product '${product.productId}' has duplicate field: ${field.name}")
                }
            }
        }
        return FeedData(products = dto.products.map { it.toDomain() })
    }
}
