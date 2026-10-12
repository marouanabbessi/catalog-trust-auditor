package auditor.domain

import auditor.domain.enrichment.AttributeRule
import auditor.domain.enrichment.EnrichmentData
import auditor.domain.enrichment.EnrichmentEvaluator
import auditor.domain.enrichment.EnrichmentProposal
import auditor.domain.enrichment.EvidenceStatus
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EnrichmentEvaluatorTest {
    private val asOf = LocalDate.parse("2026-12-29")
    private val evaluator = EnrichmentEvaluator()

    @Test
    fun `accepts a sourced proposal and records the evidence chain`() {
        val data = EnrichmentData(
            asOf = asOf,
            attributeRules = listOf(AttributeRule("material", maxAgeDays = 365)),
            proposals = listOf(
                EnrichmentProposal(
                    productId = "P-1",
                    attribute = "material",
                    value = "Ceramic",
                    source = "supplier spec sheet",
                    observedAt = LocalDate.parse("2026-11-01"),
                ),
            ),
        )
        val entry = evaluator.evaluate(data).entries.single()
        assertEquals(EvidenceStatus.ACCEPTED, entry.status)
        assertNull(entry.rule)
        assertEquals("supplier spec sheet → material = Ceramic", entry.reason)
    }

    @Test
    fun `rejects an unsupported proposal with R1`() {
        val data = EnrichmentData(
            proposals = listOf(
                EnrichmentProposal("P-1", "material", "Ceramic", source = null),
            ),
        )
        val entry = evaluator.evaluate(data).entries.single()
        assertEquals(EvidenceStatus.REJECTED, entry.status)
        assertEquals("R1", entry.rule)
    }

    @Test
    fun `rejects conflicting sourced proposals with R2`() {
        val data = EnrichmentData(
            proposals = listOf(
                EnrichmentProposal("P-1", "material", "Ceramic", source = "supplier spec sheet"),
                EnrichmentProposal("P-1", "material", "Semi-metallic", source = "catalog"),
            ),
        )
        val entries = evaluator.evaluate(data).entries
        assertEquals(2, entries.size)
        entries.forEach { entry ->
            assertEquals(EvidenceStatus.REJECTED, entry.status)
            assertEquals("R2", entry.rule)
        }
    }

    @Test
    fun `rejects a stale proposal with R3`() {
        val data = EnrichmentData(
            asOf = asOf,
            attributeRules = listOf(AttributeRule("material", maxAgeDays = 365)),
            proposals = listOf(
                EnrichmentProposal(
                    "P-1", "material", "Rubber", source = "supplier spec sheet",
                    observedAt = LocalDate.parse("2024-01-01"),
                ),
            ),
        )
        val entry = evaluator.evaluate(data).entries.single()
        assertEquals(EvidenceStatus.REJECTED, entry.status)
        assertEquals("R3", entry.rule)
    }

    @Test
    fun `rejects a proposal without an observation date when staleness is checked`() {
        val data = EnrichmentData(
            asOf = asOf,
            attributeRules = listOf(AttributeRule("material", maxAgeDays = 365)),
            proposals = listOf(
                EnrichmentProposal("P-1", "material", "Rubber", source = "supplier spec sheet"),
            ),
        )
        val entry = evaluator.evaluate(data).entries.single()
        assertEquals(EvidenceStatus.REJECTED, entry.status)
        assertEquals("R3", entry.rule)
    }

    @Test
    fun `rejects a unit mismatch with R4`() {
        val data = EnrichmentData(
            asOf = asOf,
            attributeRules = listOf(AttributeRule("weight", expectedUnit = "kg", maxAgeDays = 365)),
            proposals = listOf(
                EnrichmentProposal(
                    "P-1", "weight", "1.2", source = "supplier spec sheet", unit = "lb",
                    observedAt = LocalDate.parse("2026-11-01"),
                ),
            ),
        )
        val entry = evaluator.evaluate(data).entries.single()
        assertEquals(EvidenceStatus.REJECTED, entry.status)
        assertEquals("R4", entry.rule)
    }

    @Test
    fun `accepts a unit that matches case-insensitively`() {
        val data = EnrichmentData(
            asOf = asOf,
            attributeRules = listOf(AttributeRule("weight", expectedUnit = "kg", maxAgeDays = 365)),
            proposals = listOf(
                EnrichmentProposal(
                    "P-1", "weight", "1.2", source = "supplier spec sheet", unit = "KG",
                    observedAt = LocalDate.parse("2026-11-01"),
                ),
            ),
        )
        val entry = evaluator.evaluate(data).entries.single()
        assertEquals(EvidenceStatus.ACCEPTED, entry.status)
        assertEquals("supplier spec sheet → weight = 1.2 KG", entry.reason)
    }

    @Test
    fun `rejects conflicting units with R2`() {
        val data = EnrichmentData(
            proposals = listOf(
                EnrichmentProposal("P-1", "weight", "1.2", source = "supplier spec sheet", unit = "kg"),
                EnrichmentProposal("P-1", "weight", "1.2", source = "catalog", unit = "lb"),
            ),
        )
        val entries = evaluator.evaluate(data).entries
        assertEquals(2, entries.size)
        entries.forEach { entry ->
            assertEquals(EvidenceStatus.REJECTED, entry.status)
            assertEquals("R2", entry.rule)
        }
    }

    @Test
    fun `accepts the same value and unit with different case`() {
        val data = EnrichmentData(
            proposals = listOf(
                EnrichmentProposal("P-1", "weight", "1.2", source = "supplier spec sheet", unit = "kg"),
                EnrichmentProposal("P-1", "weight", "1.2", source = "catalog", unit = "KG"),
            ),
        )
        val entries = evaluator.evaluate(data).entries
        assertEquals(2, entries.size)
        entries.forEach { entry -> assertEquals(EvidenceStatus.ACCEPTED, entry.status) }
    }

    @Test
    fun `rejects future-dated evidence with R3`() {
        val data = EnrichmentData(
            asOf = asOf,
            attributeRules = listOf(AttributeRule("material", maxAgeDays = 365)),
            proposals = listOf(
                EnrichmentProposal(
                    "P-1", "material", "Ceramic", source = "supplier spec sheet",
                    observedAt = LocalDate.parse("2030-01-01"),
                ),
            ),
        )
        val entry = evaluator.evaluate(data).entries.single()
        assertEquals(EvidenceStatus.REJECTED, entry.status)
        assertEquals("R3", entry.rule)
    }

    @Test
    fun `rejects future-dated evidence even without a staleness rule`() {
        val data = EnrichmentData(
            asOf = asOf,
            proposals = listOf(
                EnrichmentProposal(
                    "P-1", "material", "Ceramic", source = "supplier spec sheet",
                    observedAt = LocalDate.parse("2030-01-01"),
                ),
            ),
        )
        val entry = evaluator.evaluate(data).entries.single()
        assertEquals(EvidenceStatus.REJECTED, entry.status)
        assertEquals("R3", entry.rule)
    }
}
