package auditor.adapter

import auditor.adapter.outbound.report.CsvReportWriter
import auditor.domain.model.AuditReport
import auditor.domain.model.GateCheck
import auditor.domain.model.GateResult
import auditor.domain.model.Verdict
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CsvReportWriterTest {
    @Test
    fun `writes a CSV report with one row per product and channel`(@TempDir dir: Path) {
        val report = AuditReport(
            catalog = "test",
            channels = listOf("google"),
            results = listOf(
                GateResult(
                    productId = "P-1",
                    productName = "Pad",
                    gtin = "4006381333931",
                    channelId = "google",
                    channelName = "Google",
                    verdict = Verdict.GO,
                    rule = null,
                    message = "All gates passed",
                    checks = listOf(
                        GateCheck("identity", Verdict.GO, null, "Valid GTIN-13"),
                        GateCheck("attributes", Verdict.GO, null, "No enrichment proposals"),
                        GateCheck("relationships", Verdict.GO, null, "No fitment claims"),
                        GateCheck("channels", Verdict.GO, null, "Feed valid"),
                    ),
                ),
            ),
            scorecard = emptyList(),
        )
        val file = dir.resolve("report.csv")
        CsvReportWriter().write(report, file)
        val lines = Files.readAllLines(file)
        assertEquals(2, lines.size)
        assertEquals(
            "product_id,product_name,gtin,channel_id,channel_name,verdict,rule,message,identity,attributes,relationships,channels",
            lines.first(),
        )
        assertTrue(lines[1].startsWith("P-1,Pad,4006381333931,google,Google,GO,,All gates passed,GO,GO,GO,GO"))
    }

    @Test
    fun `escapes CSV cells with commas and quotes`(@TempDir dir: Path) {
        val report = AuditReport(
            catalog = "test",
            channels = listOf("c"),
            results = listOf(
                GateResult(
                    productId = "P-1",
                    productName = "Pad, \"premium\"",
                    gtin = null,
                    channelId = "c",
                    channelName = "Channel",
                    verdict = Verdict.NO_GO,
                    rule = "GTIN_MISSING",
                    message = "GTIN is required, please add one",
                ),
            ),
            scorecard = emptyList(),
        )
        val file = dir.resolve("report.csv")
        CsvReportWriter().write(report, file)
        val text = Files.readString(file)
        assertTrue(text.contains("\"Pad, \"\"premium\"\"\""))
        assertTrue(text.contains("\"GTIN is required, please add one\""))
    }

    @Test
    fun `neutralizes spreadsheet formula cells`(@TempDir dir: Path) {
        val report = AuditReport(
            catalog = "test",
            channels = listOf("c"),
            results = listOf(
                GateResult(
                    productId = "=1+1",
                    productName = "=HYPERLINK(\"http://evil\",\"click\")",
                    gtin = null,
                    channelId = "c",
                    channelName = "+cmd",
                    verdict = Verdict.NO_GO,
                    rule = "-1",
                    message = "@SUM(A1)",
                ),
            ),
            scorecard = emptyList(),
        )
        val file = dir.resolve("report.csv")
        CsvReportWriter().write(report, file)
        val text = Files.readString(file)
        assertTrue(text.contains("'=1+1"))
        assertTrue(text.contains("\"'=HYPERLINK(\"\"http://evil\"\",\"\"click\"\")\""))
        assertTrue(text.contains("'+cmd"))
        assertTrue(text.contains("'-1"))
        assertTrue(text.contains("'@SUM(A1)"))
    }
}
