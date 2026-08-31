package auditor.adapter.outbound.catalog

import auditor.domain.model.Product
import kotlinx.serialization.Serializable

@Serializable
data class ProductDto(
    val id: String,
    val name: String,
    val gtin: String? = null,
    val category: String? = null,
) {
    fun toDomain() = Product(id = id, name = name, gtin = gtin, category = category)
}

@Serializable
data class CatalogFileDto(
    val products: List<ProductDto>,
)
