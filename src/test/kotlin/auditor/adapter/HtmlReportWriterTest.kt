package auditor.adapter

import auditor.adapter.outbound.report.HtmlReportWriter
import auditor.domain.enrichment.EvidenceEntry
import auditor.domain.enrichment.EvidenceStatus
import auditor.domain.feed.BuiltFeed
import auditor.domain.feed.BuiltFeedField
import auditor.domain.feed.FeedFieldStatus
import auditor.domain.model.AuditReport
import auditor.domain.model.ChannelScorecard
import auditor.domain.model.GateCheck
import auditor.domain.model.GateResult
import auditor.domain.model.Verdict
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertTrue

class HtmlReportWriterTest {
    @Test
    fun `writes an HTML report and escapes catalog values`(@TempDir dir: Path) {
        val report = AuditReport(
            catalog = "<script>alert(1)</script>",
            channels = listOf("c"),
            results = listOf(
                GateResult(
                    productId = "P-1",
                    productName = "<b>Pad</b>",
                    gtin = null,
                    channelId = "c",
                    channelName = "Channel",
                    verdict = Verdict.NO_GO,
                    rule = "GTIN_MISSING",
                    message = "GTIN is required",
                    checks = listOf(
                        GateCheck("identity", Verdict.NO_GO, "GTIN_MISSING", "GTIN is required"),
                        GateCheck("attributes", Verdict.GO, null, "No enrichment proposals"),
                        GateCheck("relationships", Verdict.GO, null, "No fitment claims"),
                        GateCheck("channels", Verdict.GO, null, "Feed valid"),
                    ),
                ),
            ),
            scorecard = listOf(ChannelScorecard("c", "Channel", 1, 0, 1, 0.0)),
            evidence = listOf(
                EvidenceEntry(
                    productId = "P-1",
                    attribute = "material",
                    value = "<i>Ceramic</i>",
                    source = "supplier spec sheet",
                    status = EvidenceStatus.ACCEPTED,
                    reason = "supplier spec sheet → material = Ceramic",
                ),
            ),
            feed = listOf(
                BuiltFeed(
                    productId = "P-1",
                    channelId = "c",
                    fields = listOf(
                        BuiltFeedField("title", FeedFieldStatus.MAPPED, value = "Pad", source = "catalog"),
                        BuiltFeedField("weight", FeedFieldStatus.DROPPED, reason = "unbacked"),
                    ),
                    missingRequired = emptyList(),
                    valid = true,
                ),
            ),
        )
        val file = dir.resolve("report.html")
        HtmlReportWriter().write(report, file)
        val text = Files.readString(file)
        assertTrue(text.contains("&lt;script&gt;alert(1)&lt;/script&gt;"))
        assertTrue(text.contains("&lt;b&gt;Pad&lt;/b&gt;"))
        assertTrue(text.contains("NO-GO"))
        assertTrue(text.contains("0.0%"))
        assertTrue(text.contains("Evidence chain"))
        assertTrue(text.contains("&lt;i&gt;Ceramic&lt;/i&gt;"))
        assertTrue(text.contains("Feed"))
        assertTrue(text.contains("supplier spec sheet"))
    }
}
