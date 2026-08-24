package auditor.application.port

import auditor.domain.model.Product
import java.nio.file.Path

interface CatalogReader {
    fun read(path: Path): List<Product>
}
