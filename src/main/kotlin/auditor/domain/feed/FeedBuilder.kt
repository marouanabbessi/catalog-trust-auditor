package auditor.domain.feed

import auditor.domain.model.ChannelRule
import auditor.domain.model.Product

class FeedBuilder {
    fun build(
        product: Product,
        channel: ChannelRule,
        data: FeedData,
        schemas: Map<String, FeedSchema>,
    ): BuiltFeed {
        val schema = schemas[channel.id]
        val feedProduct = data.products.firstOrNull { it.productId == product.id }
        val allowed = schema?.allowedFields?.toSet()
        val builtFields = feedProduct?.fields.orEmpty().map { field ->
            val name = field.name.trim()
            val value = field.value?.trim()?.ifEmpty { null }
            val source = field.source?.trim()?.ifEmpty { null }
            when {
                value == null || source == null -> BuiltFeedField(
                    name = name,
                    status = FeedFieldStatus.DROPPED,
                    reason = "unbacked",
                )
                allowed != null && name !in allowed -> BuiltFeedField(
                    name = name,
                    status = FeedFieldStatus.DROPPED,
                    reason = "not-in-schema",
                )
                else -> BuiltFeedField(
                    name = name,
                    status = FeedFieldStatus.MAPPED,
                    value = value,
                    source = source,
                )
            }
        }
        val mappedNames = builtFields
            .filter { it.status == FeedFieldStatus.MAPPED }
            .map { it.name }
            .toSet()
        val missingRequired = schema?.requiredFields.orEmpty().filterNot { it in mappedNames }
        return BuiltFeed(
            productId = product.id,
            channelId = channel.id,
            fields = builtFields,
            missingRequired = missingRequired,
            valid = missingRequired.isEmpty(),
        )
    }

    fun buildAll(
        products: List<Product>,
        channels: List<ChannelRule>,
        data: FeedData,
        schemas: Map<String, FeedSchema>,
    ): List<BuiltFeed> = products.flatMap { product ->
        channels.map { channel -> build(product, channel, data, schemas) }
    }
}
