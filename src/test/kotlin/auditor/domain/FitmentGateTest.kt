package auditor.domain

import auditor.domain.fitment.FitmentClaim
import auditor.domain.fitment.FitmentData
import auditor.domain.fitment.FitmentEdge
import auditor.domain.fitment.FitmentGate
import auditor.domain.model.AuditContext
import auditor.domain.model.ChannelRule
import auditor.domain.model.Product
import auditor.domain.model.Verdict
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FitmentGateTest {
    private val gate = FitmentGate()
    private val product = Product("BP-42", "Brake pad BP-42")
    private val channel = ChannelRule(id = "google", name = "Google")
    private val edge = FitmentEdge(
        productId = "BP-42",
        year = 2015,
        make = "Volkswagen",
        model = "Golf VII",
        engine = "2.0 TDI",
        position = "front",
        source = "manufacturer sheet",
    )
    private val claim = FitmentClaim("BP-42", 2015, "Volkswagen", "Golf VII", "2.0 TDI", "front")

    @Test
    fun `passes when there are no claims and the channel does not require fitment`() {
        val result = gate.evaluate(product, channel, AuditContext())
        assertEquals(Verdict.GO, result.verdict)
        assertNull(result.rule)
    }

    @Test
    fun `fails when the channel requires fitment and there are no claims`() {
        val result = gate.evaluate(
            product,
            ChannelRule(id = "marketplace", name = "Marketplace", requireFitment = true),
            AuditContext(),
        )
        assertEquals(Verdict.NO_GO, result.verdict)
        assertEquals("FITMENT_MISSING", result.rule)
    }

    @Test
    fun `passes when a claim is covered by a proven edge`() {
        val context = AuditContext(fitment = FitmentData(edges = listOf(edge), claims = listOf(claim)))
        val result = gate.evaluate(product, channel, context)
        assertEquals(Verdict.GO, result.verdict)
        assertNull(result.rule)
        assertTrue(result.message.contains("manufacturer sheet"))
    }

    @Test
    fun `fails when a claim has no covering edge`() {
        val context = AuditContext(
            fitment = FitmentData(
                edges = listOf(edge),
                claims = listOf(FitmentClaim("BP-42", 2015, "Volkswagen", "Golf VII", "2.0 TDI", "rear")),
            ),
        )
        val result = gate.evaluate(product, channel, context)
        assertEquals(Verdict.NO_GO, result.verdict)
        assertEquals("FITMENT_UNKNOWN", result.rule)
        assertTrue(result.message.contains("missing position"))
    }

    @Test
    fun `fails when a claim has no provenance`() {
        val context = AuditContext(
            fitment = FitmentData(
                edges = listOf(edge.copy(source = null)),
                claims = listOf(claim),
            ),
        )
        val result = gate.evaluate(product, channel, context)
        assertEquals(Verdict.NO_GO, result.verdict)
        assertEquals("FITMENT_UNKNOWN", result.rule)
        assertTrue(result.message.contains("missing source"))
    }
}
