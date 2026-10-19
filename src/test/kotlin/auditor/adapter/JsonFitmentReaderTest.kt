package auditor.adapter

import auditor.adapter.outbound.fitment.JsonFitmentReader
import auditor.application.error.InputException
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class JsonFitmentReaderTest {
    private val reader = JsonFitmentReader()

    @Test
    fun `reads fitment edges and claims`(@TempDir dir: Path) {
        val file = dir.resolve("fitment.json")
        Files.writeString(
            file,
            """
            {
              "edges": [
                {"productId": "BP-42", "year": 2015, "make": "Volkswagen", "model": "Golf VII", "engine": "2.0 TDI", "position": "front", "source": "manufacturer sheet"}
              ],
              "claims": [
                {"productId": "BP-42", "year": 2015, "make": "Volkswagen", "model": "Golf VII", "engine": "2.0 TDI", "position": "front"}
              ]
            }
            """.trimIndent(),
        )
        val data = reader.read(file)
        assertEquals(1, data.edges.size)
        assertEquals(1, data.claims.size)
        assertEquals("manufacturer sheet", data.edges.single().source)
        assertEquals("Golf VII", data.claims.single().model)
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
    fun `rejects a blank product id`(@TempDir dir: Path) {
        val file = dir.resolve("blank.json")
        Files.writeString(file, """{"edges":[{"productId":"  "}],"claims":[]}""")
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("blank productId"))
    }

    @Test
    fun `rejects an invalid year`(@TempDir dir: Path) {
        val file = dir.resolve("year.json")
        Files.writeString(file, """{"edges":[],"claims":[{"productId":"BP-42","year":1800}]}""")
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("invalid year"))
    }

    @Test
    fun `rejects unknown keys`(@TempDir dir: Path) {
        val file = dir.resolve("typo.json")
        Files.writeString(file, """{"edges":[{"productId":"BP-42","yeer":2015}],"claims":[]}""")
        assertFailsWith<InputException> { reader.read(file) }
    }
}
