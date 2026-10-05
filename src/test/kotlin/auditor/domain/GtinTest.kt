package auditor.domain

import auditor.domain.gtin.Gtin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GtinTest {
    @Test
    fun `valid GTIN-8 passes`() {
        val result = Gtin.check("96385074")
        assertTrue(result.valid)
        assertEquals(8, result.length)
    }

    @Test
    fun `valid GTIN-12 passes`() {
        val result = Gtin.check("036000291452")
        assertTrue(result.valid)
        assertEquals(12, result.length)
    }

    @Test
    fun `valid GTIN-13 passes`() {
        val result = Gtin.check("4006381333931")
        assertTrue(result.valid)
        assertEquals(13, result.length)
    }

    @Test
    fun `valid GTIN-14 passes`() {
        val result = Gtin.check("10012345000017")
        assertTrue(result.valid)
        assertEquals(14, result.length)
    }

    @Test
    fun `invalid check digit is rejected`() {
        val result = Gtin.check("4006381333932")
        assertFalse(result.valid)
        assertEquals("GTIN_CHECK_DIGIT", result.rule)
        assertEquals("Expected check digit 1, got 2", result.message)
    }

    @Test
    fun `invalid length is rejected`() {
        val result = Gtin.check("12345")
        assertFalse(result.valid)
        assertEquals("GTIN_LENGTH", result.rule)
    }

    @Test
    fun `non-digits are rejected`() {
        val result = Gtin.check("40063813339AB")
        assertFalse(result.valid)
        assertEquals("GTIN_FORMAT", result.rule)
    }

    @Test
    fun `non-ASCII digits are rejected`() {
        val result = Gtin.check("٤٠٠٦٣٨١٣٣٣٩٣١")
        assertFalse(result.valid)
        assertEquals("GTIN_FORMAT", result.rule)
    }

    @Test
    fun `check digit rejects non-ASCII digits`() {
        assertFailsWith<IllegalArgumentException> { Gtin.checkDigit("٤٠٠٦٣٨١٣٣٣٩٣") }
    }

    @Test
    fun `missing GTIN is rejected`() {
        val result = Gtin.check("  ")
        assertFalse(result.valid)
        assertEquals("GTIN_MISSING", result.rule)
    }

    @Test
    fun `reserved ranges are detected`() {
        assertTrue(Gtin.isReserved("0200000000005"))
        assertTrue(Gtin.isReserved("0400000000007"))
        assertTrue(Gtin.isReserved("2000000000008"))
        assertFalse(Gtin.isReserved("4006381333931"))
    }

    @Test
    fun `coupon ranges are detected`() {
        assertTrue(Gtin.isCoupon("0500000000005"))
        assertTrue(Gtin.isCoupon("9800000000009"))
        assertTrue(Gtin.isCoupon("9900000000006"))
        assertFalse(Gtin.isCoupon("4006381333931"))
    }

    @Test
    fun `check digit matches known values`() {
        assertEquals(4, Gtin.checkDigit("9638507"))
        assertEquals(2, Gtin.checkDigit("03600029145"))
        assertEquals(1, Gtin.checkDigit("400638133393"))
        assertEquals(7, Gtin.checkDigit("1001234500001"))
    }
}
