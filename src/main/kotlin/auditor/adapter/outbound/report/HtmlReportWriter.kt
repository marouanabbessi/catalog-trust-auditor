package auditor.adapter.outbound.report

import auditor.application.port.ReportWriter
import auditor.domain.feed.FeedFieldStatus
import auditor.domain.model.AuditReport
import auditor.domain.model.GateResult
import auditor.domain.model.Verdict
import java.nio.file.Files
import java.nio.file.Path

class HtmlReportWriter : ReportWriter {
    override val format = "html"

    override fun write(report: AuditReport, path: Path) {
        val html = buildString {
            appendLine("<!doctype html>")
            appendLine("<html lang=\"en\">")
            appendLine("<head>")
            appendLine("  <meta charset=\"utf-8\">")
            appendLine("  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
            appendLine("  <title>Catalog Trust Auditor — ${escapeHtml(report.catalog)}</title>")
            appendLine("  <style>")
            appendLine("    body { font-family: system-ui, sans-serif; margin: 2rem; color: #111; }")
            appendLine("    h1 { font-size: 1.5rem; }")
            appendLine("    table { border-collapse: collapse; width: 100%; margin: 1rem 0 2rem; }")
            appendLine("    th, td { border: 1px solid #ccc; padding: 0.4rem 0.6rem; text-align: left; vertical-align: top; }")
            appendLine("    th { background: #f4f4f4; }")
            appendLine("    .go { color: #0a7a2f; font-weight: 600; }")
            appendLine("    .no-go { color: #b00020; font-weight: 600; }")
            appendLine("  </style>")
            appendLine("</head>")
            appendLine("<body>")
            appendLine("  <h1>Catalog Trust Auditor</h1>")
            appendLine("  <p>Catalog: <code>${escapeHtml(report.catalog)}</code></p>")
            appendLine("  <h2>Channel scorecard</h2>")
            appendLine("  <table>")
            appendLine("    <thead><tr><th>Channel</th><th>Total</th><th>GO</th><th>NO-GO</th><th>Pass rate</th></tr></thead>")
            appendLine("    <tbody>")
            report.scorecard.forEach { row ->
                appendLine(
                    "      <tr><td>${escapeHtml(row.channelName)}</td><td>${row.total}</td><td>${row.passed}</td><td>${row.failed}</td><td>${PercentFormat.format(row.passRate)}</td></tr>",
                )
            }
            appendLine("    </tbody>")
            appendLine("  </table>")
            appendLine("  <h2>Results</h2>")
            appendLine("  <table>")
            appendLine("    <thead><tr><th>Product</th><th>GTIN</th><th>Channel</th><th>Verdict</th><th>Identity</th><th>Attributes</th><th>Relationships</th><th>Channels</th><th>Rule</th><th>Message</th></tr></thead>")
            appendLine("    <tbody>")
            report.results.forEach { result ->
                val verdictClass = if (result.verdict == Verdict.GO) "go" else "no-go"
                appendLine(
                    "      <tr><td>${escapeHtml(result.productName)}</td><td>${escapeHtml(result.gtin.orEmpty())}</td><td>${escapeHtml(result.channelName)}</td><td class=\"$verdictClass\">${result.verdict.label}</td><td>${result.checkVerdict("identity")}</td><td>${result.checkVerdict("attributes")}</td><td>${result.checkVerdict("relationships")}</td><td>${result.checkVerdict("channels")}</td><td>${escapeHtml(result.rule.orEmpty())}</td><td>${escapeHtml(result.message)}</td></tr>",
                )
            }
            appendLine("    </tbody>")
            appendLine("  </table>")
            if (report.evidence.isNotEmpty()) {
                appendLine("  <h2>Evidence chain</h2>")
                appendLine("  <table>")
                appendLine("    <thead><tr><th>Product</th><th>Attribute</th><th>Value</th><th>Unit</th><th>Source</th><th>Observed</th><th>Status</th><th>Rule</th><th>Reason</th></tr></thead>")
                appendLine("    <tbody>")
                report.evidence.forEach { entry ->
                    appendLine(
                        "      <tr><td>${escapeHtml(entry.productId)}</td><td>${escapeHtml(entry.attribute)}</td><td>${escapeHtml(entry.value)}</td><td>${escapeHtml(entry.unit.orEmpty())}</td><td>${escapeHtml(entry.source.orEmpty())}</td><td>${escapeHtml(entry.observedAt?.toString().orEmpty())}</td><td>${entry.status.name.lowercase()}</td><td>${escapeHtml(entry.rule.orEmpty())}</td><td>${escapeHtml(entry.reason)}</td></tr>",
                    )
                }
                appendLine("    </tbody>")
                appendLine("  </table>")
            }
            if (report.feed.isNotEmpty()) {
                appendLine("  <h2>Feed</h2>")
                appendLine("  <table>")
                appendLine("    <thead><tr><th>Product</th><th>Channel</th><th>Valid</th><th>Missing required</th><th>Mapped</th><th>Dropped</th></tr></thead>")
                appendLine("    <tbody>")
                report.feed.forEach { feed ->
                    val mapped = feed.fields.count { it.status == FeedFieldStatus.MAPPED }
                    val dropped = feed.fields.count { it.status == FeedFieldStatus.DROPPED }
                    appendLine(
                        "      <tr><td>${escapeHtml(feed.productId)}</td><td>${escapeHtml(feed.channelId)}</td><td>${feed.valid}</td><td>${escapeHtml(feed.missingRequired.joinToString(", "))}</td><td>$mapped</td><td>$dropped</td></tr>",
                    )
                }
                appendLine("    </tbody>")
                appendLine("  </table>")
            }
            appendLine("</body>")
            appendLine("</html>")
        }
        Files.writeString(path, html)
    }

    private fun GateResult.checkVerdict(gate: String): String =
        checks.firstOrNull { it.gate == gate }?.verdict?.label.orEmpty()

    private fun escapeHtml(value: String): String =
        value.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")
}
