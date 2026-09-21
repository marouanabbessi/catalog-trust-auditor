package auditor.adapter.outbound.report

import auditor.application.port.ReportWriter
import auditor.domain.model.AuditReport
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path

class JsonReportWriter : ReportWriter {
    override val format = "json"
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    override fun write(report: AuditReport, path: Path) {
        Files.writeString(path, json.encodeToString(report.toDto()) + "\n")
    }
}
