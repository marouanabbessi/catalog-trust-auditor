package auditor.domain

import auditor.domain.gtin.GtinGate
import auditor.domain.model.ChannelRule
import auditor.domain.model.Product
import auditor.domain.model.Verdict
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GtinGateTest {
    private val gate = GtinGate()
    private val channel = ChannelRule(id = "google-merchant", name = "Google Merchant Center")

    @Test
    fun `valid GTIN passes`() {
        val result = gate.evaluate(Product("P-1", "Pad", "4006381333931"), channel)
        assertEquals(Verdict.GO, result.verdict)
        assertNull(result.rule)
    }

    @Test
    fun `missing GTIN fails when the channel requires one`() {
        val result = gate.evaluate(Product("P-1", "Pad"), channel)
        assertEquals(Verdict.NO_GO, result.verdict)
        assertEquals("GTIN_MISSING", result.rule)
    }

    @Test
    fun `missing GTIN passes when the channel allows it`() {
        val result = gate.evaluate(
            Product("P-1", "Pad"),
            ChannelRule(id = "internal", name = "Internal", requireGtin = false, allowMissingGtin = true),
        )
        assertEquals(Verdict.GO, result.verdict)
        assertNull(result.rule)
    }

    @Test
    fun `invalid check digit fails`() {
        val result = gate.evaluate(Product("P-1", "Pad", "4006381333932"), channel)
        assertEquals(Verdict.NO_GO, result.verdict)
        assertEquals("GTIN_CHECK_DIGIT", result.rule)
    }

    @Test
    fun `reserved range fails when the channel does not allow it`() {
        val result = gate.evaluate(Product("P-1", "Pad", "2000000000008"), channel)
        assertEquals(Verdict.NO_GO, result.verdict)
        assertEquals("GTIN_RESERVED", result.rule)
    }

    @Test
    fun `reserved range passes when the channel allows it`() {
        val result = gate.evaluate(
            Product("P-1", "Pad", "2000000000008"),
            ChannelRule(id = "internal", name = "Internal", allowReserved = true),
        )
        assertEquals(Verdict.GO, result.verdict)
        assertNull(result.rule)
    }

    @Test
    fun `coupon range fails when the channel does not allow it`() {
        val result = gate.evaluate(Product("P-1", "Pad", "0500000000005"), channel)
        assertEquals(Verdict.NO_GO, result.verdict)
        assertEquals("GTIN_COUPON", result.rule)
    }

    @Test
    fun `coupon range passes when the channel allows it`() {
        val result = gate.evaluate(
            Product("P-1", "Pad", "0500000000005"),
            ChannelRule(id = "internal", name = "Internal", allowCoupon = true),
        )
        assertEquals(Verdict.GO, result.verdict)
        assertNull(result.rule)
    }
}
