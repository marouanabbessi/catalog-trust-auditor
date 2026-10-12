package auditor.domain

import auditor.domain.feed.FeedBuilder
import auditor.domain.feed.FeedData
import auditor.domain.feed.FeedField
import auditor.domain.feed.FeedFieldStatus
import auditor.domain.feed.FeedProduct
import auditor.domain.feed.FeedSchema
import auditor.domain.model.ChannelRule
import auditor.domain.model.Product
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FeedBuilderTest {
    private val builder = FeedBuilder()
    private val product = Product("P-1", "Pad")
    private val channel = ChannelRule(id = "google", name = "Google")
    private val data = FeedData(
        products = listOf(
            FeedProduct(
                productId = "P-1",
                fields = listOf(
                    FeedField("title", "Pad", "catalog"),
                    FeedField("material", "Ceramic", "supplier spec sheet"),
                    FeedField("weight", "1.2", null),
                    FeedField("internalNote", "secret", "catalog"),
                ),
            ),
        ),
    )
    private val schema = FeedSchema(
        channelId = "google",
        requiredFields = listOf("title", "material"),
        allowedFields = listOf("title", "material", "weight"),
    )

    @Test
    fun `maps backed fields and drops unbacked and out-of-schema fields`() {
        val built = builder.build(product, channel, data, mapOf("google" to schema))
        val byName = built.fields.associateBy { it.name }
        assertEquals(FeedFieldStatus.MAPPED, byName.getValue("title").status)
        assertEquals("catalog", byName.getValue("title").source)
        assertEquals(FeedFieldStatus.MAPPED, byName.getValue("material").status)
        assertEquals(FeedFieldStatus.DROPPED, byName.getValue("weight").status)
        assertEquals("unbacked", byName.getValue("weight").reason)
        assertEquals(FeedFieldStatus.DROPPED, byName.getValue("internalNote").status)
        assertEquals("not-in-schema", byName.getValue("internalNote").reason)
        assertTrue(built.valid)
        assertTrue(built.missingRequired.isEmpty())
    }

    @Test
    fun `reports missing required fields`() {
        val missingData = FeedData(
            products = listOf(
                FeedProduct(
                    productId = "P-1",
                    fields = listOf(FeedField("title", "Pad", "catalog")),
                ),
            ),
        )
        val built = builder.build(product, channel, missingData, mapOf("google" to schema))
        assertFalse(built.valid)
        assertEquals(listOf("material"), built.missingRequired)
    }

    @Test
    fun `passes when no schema is configured`() {
        val built = builder.build(product, channel, data, emptyMap())
        assertTrue(built.valid)
        assertTrue(built.missingRequired.isEmpty())
        assertEquals(FeedFieldStatus.MAPPED, built.fields.first { it.name == "title" }.status)
    }

    @Test
    fun `builds one feed per product and channel`() {
        val channels = listOf(channel, ChannelRule("internal", "Internal"))
        val feeds = builder.buildAll(listOf(product), channels, data, mapOf("google" to schema))
        assertEquals(2, feeds.size)
        assertEquals(listOf("google", "internal"), feeds.map { it.channelId })
    }
}
