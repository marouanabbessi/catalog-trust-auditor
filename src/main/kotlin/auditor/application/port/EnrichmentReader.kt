package auditor.application.port

import auditor.domain.enrichment.EnrichmentData
import java.nio.file.Path

interface EnrichmentReader {
    fun read(path: Path): EnrichmentData
}
