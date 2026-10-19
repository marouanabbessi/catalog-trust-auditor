package auditor.adapter

import auditor.adapter.outbound.feed.JsonFeedSchemaReader
import auditor.application.error.InputException
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class JsonFeedSchemaReaderTest {
    private val reader = JsonFeedSchemaReader()

    @Test
    fun `reads feed schemas keyed by channel`(@TempDir dir: Path) {
        val file = dir.resolve("schemas.json")
        Files.writeString(
            file,
            """
            {
              "schemas": [
                {"channelId": "google-merchant", "requiredFields": ["title", "gtin"], "allowedFields": ["title", "gtin", "material"]}
              ]
            }
            """.trimIndent(),
        )
        val schemas = reader.read(file)
        assertEquals(setOf("google-merchant"), schemas.keys)
        assertEquals(listOf("title", "gtin"), schemas.getValue("google-merchant").requiredFields)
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
    fun `rejects duplicate channel schemas`(@TempDir dir: Path) {
        val file = dir.resolve("dup.json")
        Files.writeString(
            file,
            """{"schemas":[{"channelId":"google"},{"channelId":"google"}]}""",
        )
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("Duplicate feed schema"))
    }

    @Test
    fun `rejects a required field that is not allowed`(@TempDir dir: Path) {
        val file = dir.resolve("required.json")
        Files.writeString(
            file,
            """{"schemas":[{"channelId":"google","requiredFields":["title"],"allowedFields":["gtin"]}]}""",
        )
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("not in allowedFields"))
    }

    @Test
    fun `rejects duplicate required fields`(@TempDir dir: Path) {
        val file = dir.resolve("dup-required.json")
        Files.writeString(
            file,
            """{"schemas":[{"channelId":"google","requiredFields":["title","title"]}]}""",
        )
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("duplicate required fields"))
    }

    @Test
    fun `rejects unknown keys`(@TempDir dir: Path) {
        val file = dir.resolve("typo.json")
        Files.writeString(
            file,
            """{"schemas":[{"channelId":"google","requiredField":["title"]}]}""",
        )
        assertFailsWith<InputException> { reader.read(file) }
    }
}
