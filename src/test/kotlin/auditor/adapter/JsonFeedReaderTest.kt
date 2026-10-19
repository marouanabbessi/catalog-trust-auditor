package auditor.adapter

import auditor.adapter.outbound.feed.JsonFeedReader
import auditor.application.error.InputException
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class JsonFeedReaderTest {
    private val reader = JsonFeedReader()

    @Test
    fun `reads feed products and fields`(@TempDir dir: Path) {
        val file = dir.resolve("feed.json")
        Files.writeString(
            file,
            """
            {
              "products": [
                {"productId": "BP-42", "fields": [
                  {"name": "title", "value": "Brake pad BP-42", "source": "catalog"},
                  {"name": "weight", "value": "1.2", "source": null}
                ]}
              ]
            }
            """.trimIndent(),
        )
        val data = reader.read(file)
        assertEquals(1, data.products.size)
        assertEquals("BP-42", data.products.single().productId)
        assertEquals(2, data.products.single().fields.size)
        assertEquals("catalog", data.products.single().fields.first().source)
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
    fun `rejects a blank field name`(@TempDir dir: Path) {
        val file = dir.resolve("blank.json")
        Files.writeString(file, """{"products":[{"productId":"BP-42","fields":[{"name":"  "}]}]}""")
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("blank field name"))
    }

    @Test
    fun `rejects duplicate feed products`(@TempDir dir: Path) {
        val file = dir.resolve("dup.json")
        Files.writeString(
            file,
            """{"products":[{"productId":"BP-42"},{"productId":"BP-42"}]}""",
        )
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("Duplicate feed product"))
    }

    @Test
    fun `rejects duplicate field names`(@TempDir dir: Path) {
        val file = dir.resolve("dup-field.json")
        Files.writeString(
            file,
            """{"products":[{"productId":"BP-42","fields":[{"name":"title"},{"name":"title"}]}]}""",
        )
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("duplicate field"))
    }

    @Test
    fun `rejects unknown keys`(@TempDir dir: Path) {
        val file = dir.resolve("typo.json")
        Files.writeString(
            file,
            """{"products":[{"productId":"BP-42","fields":[{"name":"title","sorce":"catalog"}]}]}""",
        )
        assertFailsWith<InputException> { reader.read(file) }
    }
}
