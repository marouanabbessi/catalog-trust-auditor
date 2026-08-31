package auditor.adapter.outbound.catalog

import auditor.application.error.InputException
import auditor.application.port.CatalogReader
import auditor.domain.model.Product
import java.nio.file.Files
import java.nio.file.Path

class CompositeCatalogReader(
    private val csv: CatalogReader = CsvCatalogReader(),
    private val json: CatalogReader = JsonCatalogReader(),
    private val jsonLines: CatalogReader = JsonLinesCatalogReader(),
) : CatalogReader {
    override fun read(path: Path): List<Product> {
        if (!Files.exists(path)) throw InputException("Catalog file not found: $path")
        val fileName = path.fileName.toString()
        val extension = if ('.' in fileName) fileName.substringAfterLast('.').lowercase() else ""
        return when (extension) {
            "csv" -> csv.read(path)
            "json" -> json.read(path)
            "jsonl", "ndjson" -> jsonLines.read(path)
            else -> throw InputException(
                if (extension.isEmpty()) {
                    "Catalog file has no extension: $path — use .csv, .json or .jsonl"
                } else {
                    "Unsupported catalog extension '.$extension' — use .csv, .json or .jsonl"
                },
            )
        }
    }
}
