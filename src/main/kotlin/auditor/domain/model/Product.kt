package auditor.domain.model

data class Product(
    val id: String,
    val name: String,
    val gtin: String? = null,
    val category: String? = null,
)
