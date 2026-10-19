package auditor.adapter

import auditor.adapter.outbound.channels.JsonChannelRulesReader
import auditor.application.error.InputException
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class JsonChannelRulesReaderTest {
    private val reader = JsonChannelRulesReader()

    @Test
    fun `reads the sample channel rules`() {
        val channels = reader.read(Path.of("samples/channels.json"))
        assertEquals(3, channels.size)
        assertEquals("google-merchant", channels.first().id)
        assertTrue(channels.first().requireGtin)
        assertEquals(listOf("material"), channels.first().requiredAttributes)
        assertTrue(channels.first { it.id == "marketplace" }.requireFitment)
    }

    @Test
    fun `rejects contradictory requireGtin and allowMissingGtin`(@TempDir dir: Path) {
        val file = dir.resolve("channels.json")
        Files.writeString(
            file,
            """{"channels":[{"id":"bad","name":"Bad","requireGtin":true,"allowMissingGtin":true}]}""",
        )
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("cannot both require"))
    }

    @Test
    fun `rejects duplicate channel ids`(@TempDir dir: Path) {
        val file = dir.resolve("channels.json")
        Files.writeString(
            file,
            """{"channels":[{"id":"dup","name":"One"},{"id":"dup","name":"Two"}]}""",
        )
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("Duplicate"))
    }

    @Test
    fun `rejects an empty channel list`(@TempDir dir: Path) {
        val file = dir.resolve("channels.json")
        Files.writeString(file, """{"channels":[]}""")
        assertFailsWith<InputException> { reader.read(file) }
    }

    @Test
    fun `rejects unknown keys`(@TempDir dir: Path) {
        val file = dir.resolve("typo.json")
        Files.writeString(
            file,
            """{"channels":[{"id":"google","name":"Google","requiredAttribtues":["material"]}]}""",
        )
        assertFailsWith<InputException> { reader.read(file) }
    }

    @Test
    fun `trims channel id, name and required attributes`(@TempDir dir: Path) {
        val file = dir.resolve("spaces.json")
        Files.writeString(
            file,
            """{"channels":[{"id":" google ","name":" Google ","requiredAttributes":[" material "]}]}""",
        )
        val channel = reader.read(file).single()
        assertEquals("google", channel.id)
        assertEquals("Google", channel.name)
        assertEquals(listOf("material"), channel.requiredAttributes)
    }

    @Test
    fun `reads channel rules with a UTF-8 BOM`(@TempDir dir: Path) {
        val file = dir.resolve("bom.json")
        Files.writeString(
            file,
            "\uFEFF" + """{"channels":[{"id":"google","name":"Google"}]}""",
        )
        val channel = reader.read(file).single()
        assertEquals("google", channel.id)
    }
}
