package auditor.adapter

import auditor.adapter.outbound.catalog.CompositeCatalogReader
import auditor.application.error.InputException
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CompositeCatalogReaderTest {
    private val reader = CompositeCatalogReader()
    private val samples = Path.of("samples")

    @Test
    fun `reads the CSV sample`() {
        val products = reader.read(samples.resolve("catalog.csv"))
        assertEquals(9, products.size)
        assertEquals("BP-42", products.first().id)
        assertEquals("4006381333931", products.first().gtin)
    }

    @Test
    fun `reads the JSON sample`() {
        val products = reader.read(samples.resolve("catalog.json"))
        assertEquals(9, products.size)
        assertEquals("BP-42", products.first().id)
    }

    @Test
    fun `reads the JSONL sample`() {
        val products = reader.read(samples.resolve("catalog.jsonl"))
        assertEquals(9, products.size)
        assertEquals("BP-42", products.first().id)
    }

    @Test
    fun `rejects a CSV without id and name columns`(@TempDir dir: Path) {
        val file = dir.resolve("bad.csv")
        Files.writeString(file, "sku,title\nBP-42,Brake pad\n")
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("id"))
    }

    @Test
    fun `rejects malformed JSON`(@TempDir dir: Path) {
        val file = dir.resolve("bad.json")
        Files.writeString(file, "{not json")
        assertFailsWith<InputException> { reader.read(file) }
    }

    @Test
    fun `rejects malformed JSONL with the line number`(@TempDir dir: Path) {
        val file = dir.resolve("bad.jsonl")
        Files.writeString(file, "{\"id\":\"BP-42\",\"name\":\"Brake pad\"}\nnot json\n")
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("line 2"))
    }

    @Test
    fun `rejects an unsupported extension`(@TempDir dir: Path) {
        val file = dir.resolve("catalog.txt")
        Files.writeString(file, "id,name\nBP-42,Brake pad\n")
        assertFailsWith<InputException> { reader.read(file) }
    }

    @Test
    fun `rejects a catalog path with no extension`(@TempDir dir: Path) {
        val file = dir.resolve("catalog")
        Files.writeString(file, "id,name\nBP-42,Brake pad\n")
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("no extension"))
    }

    @Test
    fun `rejects an empty JSON array catalog`(@TempDir dir: Path) {
        val file = dir.resolve("empty.json")
        Files.writeString(file, "[]")
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("no product rows"))
    }

    @Test
    fun `rejects an empty JSON object catalog`(@TempDir dir: Path) {
        val file = dir.resolve("empty.json")
        Files.writeString(file, """{"products":[]}""")
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("no product rows"))
    }

    @Test
    fun `rejects unknown JSON keys`(@TempDir dir: Path) {
        val file = dir.resolve("typo.json")
        Files.writeString(file, """{"products":[{"id":"BP-42","name":"Brake pad","typo":true}]}""")
        assertFailsWith<InputException> { reader.read(file) }
    }

    @Test
    fun `rejects unknown JSONL keys`(@TempDir dir: Path) {
        val file = dir.resolve("typo.jsonl")
        Files.writeString(file, """{"id":"BP-42","name":"Brake pad","typo":true}""")
        assertFailsWith<InputException> { reader.read(file) }
    }

    @Test
    fun `reads a JSON catalog with a UTF-8 BOM`(@TempDir dir: Path) {
        val file = dir.resolve("bom.json")
        Files.writeString(file, "\uFEFF" + """{"products":[{"id":"BP-42","name":"Brake pad"}]}""")
        val products = reader.read(file)
        assertEquals(1, products.size)
        assertEquals("BP-42", products.single().id)
    }

    @Test
    fun `reads a JSONL catalog with a UTF-8 BOM`(@TempDir dir: Path) {
        val file = dir.resolve("bom.jsonl")
        Files.writeString(file, "\uFEFF" + """{"id":"BP-42","name":"Brake pad"}""" + "\n")
        val products = reader.read(file)
        assertEquals(1, products.size)
        assertEquals("BP-42", products.single().id)
    }
}
