package auditor.adapter

import auditor.adapter.inbound.cli.Cli
import auditor.adapter.outbound.channels.JsonChannelRulesReader
import auditor.adapter.outbound.report.JsonReportWriter
import auditor.application.port.CatalogReader
import auditor.application.usecase.AuditCatalogUseCase
import auditor.domain.model.Product
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CliTest {
    private fun run(vararg args: String): Triple<Int, String, String> {
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val code = Cli.run(arrayOf(*args), PrintStream(out), PrintStream(err))
        return Triple(code, out.toString(), err.toString())
    }

    @Test
    fun `runs the sample catalog and exits 1 when there are NO-GO results`(@TempDir dir: Path) {
        val (code, out, err) = run(
            "--catalog", "samples/catalog.csv",
            "--channels", "samples/channels.json",
            "--enrichment", "samples/enrichment.json",
            "--fitment", "samples/fitment.json",
            "--feed", "samples/feed.json",
            "--feed-schema", "samples/feed-schema.json",
            "--out", dir.toString(),
            "--format", "all",
        )
        assertEquals(1, code)
        assertTrue(out.contains("Products: 9"))
        assertTrue(out.contains("Results: 27 (GO 9, NO-GO 18)"))
        assertTrue(out.contains("google-merchant: 3/9 (33.3%)"))
        assertTrue(out.contains("internal-pim: 5/9 (55.6%)"))
        assertTrue(out.contains("marketplace: 1/9 (11.1%)"))
        assertTrue(out.contains("Evidence: 4 accepted, 5 rejected"))
        assertTrue(out.contains("Feed: 21 valid, 6 invalid"))
        assertTrue(err.isEmpty())
        assertTrue(Files.exists(dir.resolve("report.json")))
        assertTrue(Files.exists(dir.resolve("report.csv")))
        assertTrue(Files.exists(dir.resolve("report.html")))
        assertTrue(Files.exists(dir.resolve("feed.json")))
    }

    @Test
    fun `exits 0 when every product passes`(@TempDir dir: Path) {
        val catalog = dir.resolve("catalog.csv")
        Files.writeString(catalog, "id,name,gtin\nP-1,Valid pad,4006381333931\n")
        val channels = dir.resolve("channels.json")
        Files.writeString(
            channels,
            """{"channels":[{"id":"google-merchant","name":"Google Merchant Center","requireGtin":true}]}""",
        )
        val (code, out, err) = run(
            "--catalog", catalog.toString(),
            "--channels", channels.toString(),
            "--out", dir.resolve("out").toString(),
            "--format", "json",
        )
        assertEquals(0, code)
        assertTrue(out.contains("Results: 1 (GO 1, NO-GO 0)"))
        assertTrue(err.isEmpty())
        assertTrue(Files.exists(dir.resolve("out/report.json")))
        assertFalse(Files.exists(dir.resolve("out/report.csv")))
        assertFalse(Files.exists(dir.resolve("out/report.html")))
    }

    @Test
    fun `exits 2 on missing arguments`() {
        val (code, _, err) = run("--catalog", "samples/catalog.csv")
        assertEquals(2, code)
        assertTrue(err.contains("--channels is required"))
    }

    @Test
    fun `exits 2 on malformed catalog`(@TempDir dir: Path) {
        val catalog = dir.resolve("bad.csv")
        Files.writeString(catalog, "sku,title\nP-1,Pad\n")
        val (code, _, err) = run(
            "--catalog", catalog.toString(),
            "--channels", "samples/channels.json",
            "--out", dir.resolve("out").toString(),
        )
        assertEquals(2, code)
        assertTrue(err.contains("must have 'id' and 'name' columns"))
    }

    @Test
    fun `exits 2 when enrichment references an unknown product`(@TempDir dir: Path) {
        val enrichment = dir.resolve("enrichment.json")
        Files.writeString(
            enrichment,
            """{"proposals":[{"productId":"NOPE","attribute":"material","value":"Ceramic","source":"supplier spec sheet"}]}""",
        )
        val (code, _, err) = run(
            "--catalog", "samples/catalog.csv",
            "--channels", "samples/channels.json",
            "--enrichment", enrichment.toString(),
            "--out", dir.resolve("out").toString(),
        )
        assertEquals(2, code)
        assertTrue(err.contains("unknown product id"))
    }

    @Test
    fun `exits 2 when an optional input file is missing`(@TempDir dir: Path) {
        val (code, _, err) = run(
            "--catalog", "samples/catalog.csv",
            "--channels", "samples/channels.json",
            "--enrichment", dir.resolve("missing.json").toString(),
            "--out", dir.resolve("out").toString(),
        )
        assertEquals(2, code)
        assertTrue(err.contains("Enrichment file not found"))
    }

    @Test
    fun `prints help and exits 0`() {
        val (code, out, err) = run("--help")
        assertEquals(0, code)
        assertTrue(out.contains("Usage: catalog-trust-auditor"))
        assertTrue(out.contains("--enrichment"))
        assertTrue(out.contains("--fitment"))
        assertTrue(out.contains("--feed"))
        assertTrue(out.contains("--feed-schema"))
        assertTrue(err.isEmpty())
    }

    @Test
    fun `exits 2 on an empty JSON catalog`(@TempDir dir: Path) {
        val catalog = dir.resolve("empty.json")
        Files.writeString(catalog, "[]")
        val (code, _, err) = run(
            "--catalog", catalog.toString(),
            "--channels", "samples/channels.json",
            "--out", dir.resolve("out").toString(),
        )
        assertEquals(2, code)
        assertTrue(err.contains("no product rows"))
    }

    @Test
    fun `exits 2 on duplicate product ids`(@TempDir dir: Path) {
        val catalog = dir.resolve("dup.json")
        Files.writeString(
            catalog,
            """{"products":[{"id":"P-1","name":"One","gtin":"4006381333931"},{"id":"P-1","name":"Two","gtin":"4006381333931"}]}""",
        )
        val (code, _, err) = run(
            "--catalog", catalog.toString(),
            "--channels", "samples/channels.json",
            "--out", dir.resolve("out").toString(),
        )
        assertEquals(2, code)
        assertTrue(err.contains("Duplicate product id"))
    }

    @Test
    fun `exits 2 on a blank product id`(@TempDir dir: Path) {
        val catalog = dir.resolve("blank.jsonl")
        Files.writeString(catalog, """{"id":"  ","name":"Pad"}""" + "\n")
        val (code, _, err) = run(
            "--catalog", catalog.toString(),
            "--channels", "samples/channels.json",
            "--out", dir.resolve("out").toString(),
        )
        assertEquals(2, code)
        assertTrue(err.contains("blank id"))
    }

    @Test
    fun `exits 2 on a blank product name`(@TempDir dir: Path) {
        val catalog = dir.resolve("blank-name.json")
        Files.writeString(catalog, """{"products":[{"id":"P-1","name":"  "}]}""")
        val (code, _, err) = run(
            "--catalog", catalog.toString(),
            "--channels", "samples/channels.json",
            "--out", dir.resolve("out").toString(),
        )
        assertEquals(2, code)
        assertTrue(err.contains("blank name"))
    }

    @Test
    fun `exits 2 on duplicate CSV product ids`(@TempDir dir: Path) {
        val catalog = dir.resolve("dup.csv")
        Files.writeString(
            catalog,
            "id,name,gtin\nP-1,One,4006381333931\nP-1,Two,4006381333931\n",
        )
        val (code, _, err) = run(
            "--catalog", catalog.toString(),
            "--channels", "samples/channels.json",
            "--out", dir.resolve("out").toString(),
        )
        assertEquals(2, code)
        assertTrue(err.contains("Duplicate product id"))
    }

    @Test
    fun `trims product ids before reference validation`(@TempDir dir: Path) {
        val catalog = dir.resolve("spaces.json")
        Files.writeString(
            catalog,
            """{"products":[{"id":" P-1 ","name":" Pad ","gtin":"4006381333931"}]}""",
        )
        val channels = dir.resolve("channels.json")
        Files.writeString(
            channels,
            """{"channels":[{"id":"google","name":"Google","requireGtin":true}]}""",
        )
        val enrichment = dir.resolve("enrichment.json")
        Files.writeString(
            enrichment,
            """{"proposals":[{"productId":"P-1","attribute":"material","value":"Ceramic","source":"supplier spec sheet"}]}""",
        )
        val (code, out, err) = run(
            "--catalog", catalog.toString(),
            "--channels", channels.toString(),
            "--enrichment", enrichment.toString(),
            "--out", dir.resolve("out").toString(),
            "--format", "json",
        )
        assertEquals(0, code)
        assertTrue(out.contains("Products: 1"))
        assertTrue(err.isEmpty())
    }

    @Test
    fun `omits feed output when no feed or schema is configured`(@TempDir dir: Path) {
        val catalog = dir.resolve("catalog.csv")
        Files.writeString(catalog, "id,name,gtin\nP-1,Valid pad,4006381333931\n")
        val channels = dir.resolve("channels.json")
        Files.writeString(
            channels,
            """{"channels":[{"id":"google","name":"Google","requireGtin":true}]}""",
        )
        val outDir = dir.resolve("out")
        val (code, out, err) = run(
            "--catalog", catalog.toString(),
            "--channels", channels.toString(),
            "--out", outDir.toString(),
            "--format", "all",
        )
        assertEquals(0, code)
        assertFalse(out.contains("Feed:"))
        assertTrue(err.isEmpty())
        assertFalse(Files.exists(outDir.resolve("feed.json")))
        assertTrue(Files.readString(outDir.resolve("report.json")).contains("\"feed\": []"))
        assertFalse(Files.readString(outDir.resolve("report.html")).contains("<h2>Feed</h2>"))
    }

    @Test
    fun `removes a stale feed report when no feed is configured`(@TempDir dir: Path) {
        val outDir = dir.resolve("out")
        val (firstCode, _, firstErr) = run(
            "--catalog", "samples/catalog.csv",
            "--channels", "samples/channels.json",
            "--feed", "samples/feed.json",
            "--feed-schema", "samples/feed-schema.json",
            "--out", outDir.toString(),
            "--format", "json",
        )
        assertEquals(1, firstCode)
        assertTrue(firstErr.isEmpty())
        assertTrue(Files.exists(outDir.resolve("feed.json")))
        val (secondCode, secondOut, secondErr) = run(
            "--catalog", "samples/catalog.csv",
            "--channels", "samples/channels.json",
            "--out", outDir.toString(),
            "--format", "json",
        )
        assertEquals(1, secondCode)
        assertTrue(secondErr.isEmpty())
        assertFalse(secondOut.contains("Feed:"))
        assertFalse(Files.exists(outDir.resolve("feed.json")))
        assertTrue(Files.readString(outDir.resolve("report.json")).contains("\"feed\": []"))
    }

    @Test
    fun `rejects unknown format tokens even with all`(@TempDir dir: Path) {
        val (code, _, err) = run(
            "--catalog", "samples/catalog.csv",
            "--channels", "samples/channels.json",
            "--out", dir.resolve("out").toString(),
            "--format", "all,bogus",
        )
        assertEquals(2, code)
        assertTrue(err.contains("unknown format"))
    }

    @Test
    fun `reports read errors separately from write errors`(@TempDir dir: Path) {
        val catalogDir = dir.resolve("dir.csv")
        Files.createDirectories(catalogDir)
        val (code, _, err) = run(
            "--catalog", catalogDir.toString(),
            "--channels", "samples/channels.json",
            "--out", dir.resolve("out").toString(),
        )
        assertEquals(2, code)
        assertTrue(err.contains("Could not read catalog file"))
        assertFalse(err.contains("could not write reports"))
    }

    @Test
    fun `reports write errors`(@TempDir dir: Path) {
        val outFile = dir.resolve("out")
        Files.writeString(outFile, "not a directory")
        val (code, _, err) = run(
            "--catalog", "samples/catalog.csv",
            "--channels", "samples/channels.json",
            "--out", outFile.toString(),
            "--format", "json",
        )
        assertEquals(2, code)
        assertTrue(err.contains("could not write reports"))
    }

    @Test
    fun `prints a stack trace for unexpected failures`(@TempDir dir: Path) {
        val useCase = AuditCatalogUseCase(
            catalogReader = object : CatalogReader {
                override fun read(path: Path): List<Product> = throw IllegalStateException("boom")
            },
            channelRulesReader = JsonChannelRulesReader(),
            reportWriters = listOf(JsonReportWriter()),
        )
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val code = Cli.run(
            arrayOf(
                "--catalog", "samples/catalog.csv",
                "--channels", "samples/channels.json",
                "--out", dir.resolve("out").toString(),
                "--format", "json",
            ),
            PrintStream(out),
            PrintStream(err),
            useCase,
        )
        assertEquals(2, code)
        val errText = err.toString()
        assertTrue(errText.contains("unexpected failure"))
        assertTrue(errText.contains("IllegalStateException"))
    }
}
