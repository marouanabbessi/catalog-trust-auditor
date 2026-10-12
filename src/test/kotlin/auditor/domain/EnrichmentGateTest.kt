package auditor.domain

import auditor.domain.enrichment.EnrichmentData
import auditor.domain.enrichment.EnrichmentGate
import auditor.domain.enrichment.EnrichmentProposal
import auditor.domain.model.AuditContext
import auditor.domain.model.ChannelRule
import auditor.domain.model.Product
import auditor.domain.model.Verdict
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EnrichmentGateTest {
    private val gate = EnrichmentGate()
    private val product = Product("P-1", "Pad")
    private val channel = ChannelRule(id = "google", name = "Google")

    @Test
    fun `passes when there are no proposals and no required attributes`() {
        val result = gate.evaluate(product, channel, AuditContext())
        assertEquals(Verdict.GO, result.verdict)
        assertNull(result.rule)
    }

    @Test
    fun `fails when a proposal is rejected`() {
        val context = AuditContext(
            enrichment = EnrichmentData(
                proposals = listOf(EnrichmentProposal("P-1", "material", "Ceramic", source = null)),
            ),
        )
        val result = gate.evaluate(product, channel, context)
        assertEquals(Verdict.NO_GO, result.verdict)
        assertEquals("R1", result.rule)
    }

    @Test
    fun `fails when a required attribute has no accepted evidence`() {
        val context = AuditContext(
            enrichment = EnrichmentData(
                proposals = listOf(
                    EnrichmentProposal("P-1", "material", "Ceramic", source = "supplier spec sheet"),
                ),
            ),
        )
        val result = gate.evaluate(
            product,
            ChannelRule(id = "google", name = "Google", requiredAttributes = listOf("weight")),
            context,
        )
        assertEquals(Verdict.NO_GO, result.verdict)
        assertEquals("ATTRIBUTE_MISSING", result.rule)
    }

    @Test
    fun `passes when a required attribute has accepted evidence`() {
        val context = AuditContext(
            enrichment = EnrichmentData(
                proposals = listOf(
                    EnrichmentProposal("P-1", "material", "Ceramic", source = "supplier spec sheet"),
                ),
            ),
        )
        val result = gate.evaluate(
            product,
            ChannelRule(id = "google", name = "Google", requiredAttributes = listOf("material")),
            context,
        )
        assertEquals(Verdict.GO, result.verdict)
        assertNull(result.rule)
    }

    @Test
    fun `matches required attributes after trimming`() {
        val context = AuditContext(
            enrichment = EnrichmentData(
                proposals = listOf(
                    EnrichmentProposal("P-1", "material", "Ceramic", source = "supplier spec sheet"),
                ),
            ),
        )
        val result = gate.evaluate(
            product,
            ChannelRule(id = "google", name = "Google", requiredAttributes = listOf(" material ")),
            context,
        )
        assertEquals(Verdict.GO, result.verdict)
        assertNull(result.rule)
    }
}
