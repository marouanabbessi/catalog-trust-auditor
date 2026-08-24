package auditor.application.port

import auditor.domain.fitment.FitmentData
import java.nio.file.Path

interface FitmentReader {
    fun read(path: Path): FitmentData
}
