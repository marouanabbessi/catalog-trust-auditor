package auditor.adapter

import auditor.adapter.outbound.enrichment.JsonEnrichmentReader
import auditor.application.error.InputException
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class JsonEnrichmentReaderTest {
    private val reader = JsonEnrichmentReader()

    @Test
    fun `reads enrichment rules and proposals`(@TempDir dir: Path) {
        val file = dir.resolve("enrichment.json")
        Files.writeString(
            file,
            """
            {
              "asOf": "2026-12-29",
              "attributeRules": [
                {"attribute": "material", "maxAgeDays": 365},
                {"attribute": "weight", "expectedUnit": "kg", "maxAgeDays": 365}
              ],
              "proposals": [
                {"productId": "P-1", "attribute": "material", "value": "Ceramic", "source": "supplier spec sheet", "observedAt": "2026-11-01"}
              ]
            }
            """.trimIndent(),
        )
        val data = reader.read(file)
        assertEquals(LocalDate.parse("2026-12-29"), data.asOf)
        assertEquals(2, data.attributeRules.size)
        assertEquals("kg", data.attributeRules[1].expectedUnit)
        assertEquals(1, data.proposals.size)
        assertEquals(LocalDate.parse("2026-11-01"), data.proposals.single().observedAt)
    }

    @Test
    fun `rejects a missing file`(@TempDir dir: Path) {
        assertFailsWith<InputException> { reader.read(dir.resolve("missing.json")) }
    }

    @Test
    fun `rejects invalid JSON`(@TempDir dir: Path) {
        val file = dir.resolve("bad.json")
        Files.writeString(file, "{not json")
        assertFailsWith<InputException> { reader.read(file) }
    }

    @Test
    fun `rejects an invalid date`(@TempDir dir: Path) {
        val file = dir.resolve("bad-date.json")
        Files.writeString(
            file,
            """{"asOf":"29-12-2026","proposals":[]}""",
        )
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("Invalid date"))
    }

    @Test
    fun `rejects maxAgeDays without asOf`(@TempDir dir: Path) {
        val file = dir.resolve("no-asof.json")
        Files.writeString(
            file,
            """{"attributeRules":[{"attribute":"material","maxAgeDays":365}],"proposals":[]}""",
        )
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("asOf"))
    }

    @Test
    fun `rejects duplicate attribute rules`(@TempDir dir: Path) {
        val file = dir.resolve("dup.json")
        Files.writeString(
            file,
            """{"asOf":"2026-12-29","attributeRules":[{"attribute":"material"},{"attribute":"Material"}],"proposals":[]}""",
        )
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("Duplicate attribute rule"))
    }

    @Test
    fun `rejects a blank proposal value`(@TempDir dir: Path) {
        val file = dir.resolve("blank.json")
        Files.writeString(
            file,
            """{"proposals":[{"productId":"P-1","attribute":"material","value":"  "}]}""",
        )
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("blank value"))
    }

    @Test
    fun `rejects a negative maxAgeDays`(@TempDir dir: Path) {
        val file = dir.resolve("negative.json")
        Files.writeString(
            file,
            """{"asOf":"2026-12-29","attributeRules":[{"attribute":"material","maxAgeDays":-1}],"proposals":[]}""",
        )
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("negative maxAgeDays"))
    }

    @Test
    fun `rejects unknown keys`(@TempDir dir: Path) {
        val file = dir.resolve("typo.json")
        Files.writeString(
            file,
            """{"asOf":"2026-12-29","proposals":[{"productId":"P-1","attribute":"material","value":"Ceramic","sorce":"x"}]}""",
        )
        assertFailsWith<InputException> { reader.read(file) }
    }
}
