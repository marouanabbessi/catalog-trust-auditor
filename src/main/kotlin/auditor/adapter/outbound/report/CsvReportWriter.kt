package auditor.adapter.outbound.report

import auditor.application.port.ReportWriter
import auditor.domain.model.AuditReport
import auditor.domain.model.GateResult
import java.nio.file.Files
import java.nio.file.Path

class CsvReportWriter : ReportWriter {
    override val format = "csv"

    override fun write(report: AuditReport, path: Path) {
        val lines = mutableListOf(
            "product_id,product_name,gtin,channel_id,channel_name,verdict,rule,message,identity,attributes,relationships,channels",
        )
        report.results.forEach { result ->
            lines.add(
                listOf(
                    result.productId,
                    result.productName,
                    result.gtin.orEmpty(),
                    result.channelId,
                    result.channelName,
                    result.verdict.label,
                    result.rule.orEmpty(),
                    result.message,
                    result.checkVerdict("identity"),
                    result.checkVerdict("attributes"),
                    result.checkVerdict("relationships"),
                    result.checkVerdict("channels"),
                ).joinToString(",") { csvCell(it) },
            )
        }
        Files.writeString(path, lines.joinToString("\n") + "\n")
    }

    private fun GateResult.checkVerdict(gate: String): String =
        checks.firstOrNull { it.gate == gate }?.verdict?.label.orEmpty()

    private fun csvCell(value: String): String {
        val safe = if (value.isNotEmpty() && value.first() in "=+-@\t\r") "'$value" else value
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"${safe.replace("\"", "\"\"")}\""
        } else {
            safe
        }
    }
}
