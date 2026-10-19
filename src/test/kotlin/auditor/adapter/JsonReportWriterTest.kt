package auditor.adapter

import auditor.adapter.outbound.report.JsonReportWriter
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

class JsonReportWriterTest {
    @Test
    fun `writes a JSON report with verdicts, checks, evidence and feed`(@TempDir dir: Path) {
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
                        GateCheck("attributes", Verdict.GO, null, "supplier spec sheet → material = Ceramic"),
                        GateCheck("relationships", Verdict.GO, null, "No fitment claims"),
                        GateCheck("channels", Verdict.GO, null, "Feed valid"),
                    ),
                ),
            ),
            scorecard = listOf(ChannelScorecard("google", "Google", 1, 1, 0, 1.0)),
            evidence = listOf(
                EvidenceEntry(
                    productId = "P-1",
                    attribute = "material",
                    value = "Ceramic",
                    source = "supplier spec sheet",
                    status = EvidenceStatus.ACCEPTED,
                    reason = "supplier spec sheet → material = Ceramic",
                ),
            ),
            feed = listOf(
                BuiltFeed(
                    productId = "P-1",
                    channelId = "google",
                    fields = listOf(
                        BuiltFeedField("title", FeedFieldStatus.MAPPED, value = "Pad", source = "catalog"),
                    ),
                    missingRequired = emptyList(),
                    valid = true,
                ),
            ),
        )
        val file = dir.resolve("report.json")
        JsonReportWriter().write(report, file)
        val text = Files.readString(file)
        assertTrue(text.contains("\"verdict\": \"GO\""))
        assertTrue(text.contains("\"channelId\": \"google\""))
        assertTrue(text.contains("\"passRate\": 1.0"))
        assertTrue(text.contains("\"checks\""))
        assertTrue(text.contains("\"gate\": \"identity\""))
        assertTrue(text.contains("\"evidence\""))
        assertTrue(text.contains("\"status\": \"accepted\""))
        assertTrue(text.contains("\"feed\""))
        assertTrue(text.contains("\"valid\": true"))
    }
}
