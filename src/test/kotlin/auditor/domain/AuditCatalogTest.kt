package auditor.domain

import auditor.domain.enrichment.EnrichmentData
import auditor.domain.enrichment.EnrichmentProposal
import auditor.domain.feed.FeedData
import auditor.domain.feed.FeedField
import auditor.domain.feed.FeedProduct
import auditor.domain.feed.FeedSchema
import auditor.domain.model.AuditContext
import auditor.domain.model.ChannelRule
import auditor.domain.model.Product
import auditor.domain.model.Verdict
import auditor.domain.service.AuditCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AuditCatalogTest {
    private val products = listOf(
        Product("P-1", "Valid pad", "4006381333931"),
        Product("P-2", "Invalid pad", "4006381333932"),
        Product("P-3", "No barcode"),
    )
    private val channels = listOf(
        ChannelRule(id = "google", name = "Google"),
        ChannelRule(id = "internal", name = "Internal", requireGtin = false, allowMissingGtin = true),
    )
    private val report = AuditCatalog().audit(products, channels, "test")

    @Test
    fun `audits every product against every channel`() {
        assertEquals(6, report.results.size)
        assertEquals(2, report.scorecard.size)
    }

    @Test
    fun `scorecard reports the share of the catalog that passes`() {
        val google = report.scorecard.first { it.channelId == "google" }
        assertEquals(3, google.total)
        assertEquals(1, google.passed)
        assertEquals(2, google.failed)
        assertEquals(1.0 / 3.0, google.passRate, 0.0001)
        val internal = report.scorecard.first { it.channelId == "internal" }
        assertEquals(2, internal.passed)
        assertEquals(1, internal.failed)
    }

    @Test
    fun `results carry the failing rule`() {
        val invalid = report.results.first { it.productId == "P-2" && it.channelId == "google" }
        assertEquals(Verdict.NO_GO, invalid.verdict)
        assertEquals("GTIN_CHECK_DIGIT", invalid.rule)
    }

    @Test
    fun `runs all four gates and keeps the first failing rule`() {
        val context = AuditContext(
            enrichment = EnrichmentData(
                proposals = listOf(
                    EnrichmentProposal("P-1", "material", "Ceramic", source = null),
                ),
            ),
        )
        val result = AuditCatalog().audit(products, channels, "test", context)
        val p1 = result.results.first { it.productId == "P-1" && it.channelId == "google" }
        assertEquals(4, p1.checks.size)
        assertEquals(listOf("identity", "attributes", "relationships", "channels"), p1.checks.map { it.gate })
        assertEquals(Verdict.NO_GO, p1.verdict)
        assertEquals("R1", p1.rule)
    }

    @Test
    fun `omits feed results when no feed data or schema is configured`() {
        val result = AuditCatalog().audit(products, channels, "test")
        assertTrue(result.feed.isEmpty())
    }

    @Test
    fun `builds feed results when feed data is configured`() {
        val context = AuditContext(
            feed = FeedData(
                products = listOf(
                    FeedProduct("P-1", listOf(FeedField("title", "Valid pad", "catalog"))),
                ),
            ),
            feedSchemas = mapOf(
                "google" to FeedSchema(channelId = "google", requiredFields = listOf("title")),
            ),
        )
        val result = AuditCatalog().audit(products, channels, "test", context)
        assertEquals(6, result.feed.size)
    }
}
