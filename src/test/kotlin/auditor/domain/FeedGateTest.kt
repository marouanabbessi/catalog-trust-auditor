package auditor.domain

import auditor.domain.feed.FeedData
import auditor.domain.feed.FeedField
import auditor.domain.feed.FeedGate
import auditor.domain.feed.FeedProduct
import auditor.domain.feed.FeedSchema
import auditor.domain.model.AuditContext
import auditor.domain.model.ChannelRule
import auditor.domain.model.Product
import auditor.domain.model.Verdict
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FeedGateTest {
    private val gate = FeedGate()
    private val product = Product("BP-42", "Brake pad BP-42")
    private val channel = ChannelRule(id = "google", name = "Google")
    private val schema = FeedSchema(
        channelId = "google",
        requiredFields = listOf("title", "gtin"),
        allowedFields = listOf("title", "gtin", "material"),
    )

    @Test
    fun `passes when no feed schema is configured`() {
        val result = gate.evaluate(product, channel, AuditContext())
        assertEquals(Verdict.GO, result.verdict)
        assertNull(result.rule)
    }

    @Test
    fun `passes when all required fields are backed`() {
        val context = AuditContext(
            feed = FeedData(
                products = listOf(
                    FeedProduct(
                        "BP-42",
                        listOf(
                            FeedField("title", "Brake pad BP-42", "catalog"),
                            FeedField("gtin", "4006381333931", "catalog"),
                            FeedField("material", "Ceramic", null),
                        ),
                    ),
                ),
            ),
            feedSchemas = mapOf("google" to schema),
        )
        val result = gate.evaluate(product, channel, context)
        assertEquals(Verdict.GO, result.verdict)
        assertNull(result.rule)
        assertTrue(result.message.contains("2 mapped"))
        assertTrue(result.message.contains("1 dropped"))
    }

    @Test
    fun `fails when a required field is unbacked`() {
        val context = AuditContext(
            feed = FeedData(
                products = listOf(
                    FeedProduct(
                        "BP-42",
                        listOf(
                            FeedField("title", "Brake pad BP-42", "catalog"),
                            FeedField("gtin", "4006381333931", null),
                        ),
                    ),
                ),
            ),
            feedSchemas = mapOf("google" to schema),
        )
        val result = gate.evaluate(product, channel, context)
        assertEquals(Verdict.NO_GO, result.verdict)
        assertEquals("FEED_REQUIRED_FIELD_MISSING", result.rule)
        assertTrue(result.message.contains("gtin"))
    }
}
