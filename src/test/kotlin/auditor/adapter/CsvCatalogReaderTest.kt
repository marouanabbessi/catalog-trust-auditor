package auditor.adapter

import auditor.adapter.outbound.catalog.CsvCatalogReader
import auditor.application.error.InputException
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CsvCatalogReaderTest {
    private val reader = CsvCatalogReader()

    @Test
    fun `reads a CSV with a UTF-8 BOM`(@TempDir dir: Path) {
        val file = dir.resolve("bom.csv")
        Files.writeString(file, "\uFEFFid,name,gtin\nBP-42,Brake pad,4006381333931\n")
        val products = reader.read(file)
        assertEquals(1, products.size)
        assertEquals("BP-42", products.single().id)
    }

    @Test
    fun `reads quoted fields with embedded newlines and escaped quotes`(@TempDir dir: Path) {
        val file = dir.resolve("multiline.csv")
        Files.writeString(
            file,
            "id,name,category\nBP-42,\"Brake pad, \"\"premium\"\"\nline two\",auto-parts\n",
        )
        val products = reader.read(file)
        assertEquals(1, products.size)
        assertEquals("Brake pad, \"premium\"\nline two", products.single().name)
        assertEquals("auto-parts", products.single().category)
    }

    @Test
    fun `rejects a stray quote in an unquoted field`(@TempDir dir: Path) {
        val file = dir.resolve("stray.csv")
        Files.writeString(file, "id,name\nBP-42,Brake \"pad\n")
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("unexpected quote"))
    }

    @Test
    fun `rejects text after a closing quote`(@TempDir dir: Path) {
        val file = dir.resolve("after.csv")
        Files.writeString(file, "id,name\nBP-42,\"Brake pad\"x\n")
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("after closing quote"))
    }

    @Test
    fun `rejects an unterminated quoted field`(@TempDir dir: Path) {
        val file = dir.resolve("unterminated.csv")
        Files.writeString(file, "id,name\nBP-42,\"Brake pad\n")
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("unterminated quoted field"))
    }

    @Test
    fun `rejects duplicate header names`(@TempDir dir: Path) {
        val file = dir.resolve("dup-header.csv")
        Files.writeString(file, "id,name,gtin,gtin\nBP-42,Brake pad,4006381333931,4006381333931\n")
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("duplicate column"))
    }

    @Test
    fun `rejects a blank header name`(@TempDir dir: Path) {
        val file = dir.resolve("blank-header.csv")
        Files.writeString(file, "id,name,\nBP-42,Brake pad,\n")
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("blank column name"))
    }

    @Test
    fun `rejects rows with extra cells`(@TempDir dir: Path) {
        val file = dir.resolve("extra.csv")
        Files.writeString(file, "id,name,gtin\nBP-42,Brake pad,4006381333931,extra\n")
        val error = assertFailsWith<InputException> { reader.read(file) }
        assertTrue(error.message!!.contains("expected at most 3 columns"))
    }
}
