package auditor.application.port

import auditor.domain.model.AuditReport
import java.nio.file.Path

interface ReportWriter {
    val format: String
    fun write(report: AuditReport, path: Path)
}
