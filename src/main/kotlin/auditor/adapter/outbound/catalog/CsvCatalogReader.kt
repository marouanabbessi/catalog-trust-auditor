package auditor.adapter.outbound.catalog

import auditor.application.error.InputException
import auditor.application.port.CatalogReader
import auditor.domain.model.Product
import java.nio.file.Files
import java.nio.file.Path

class CsvCatalogReader : CatalogReader {
    override fun read(path: Path): List<Product> {
        val text = Files.readString(path).removePrefix("\uFEFF")
        val records = parseCsv(text)
        if (records.isEmpty()) throw InputException("Catalog CSV is empty: $path")
        val header = records.first().cells.map { it.trim().lowercase() }
        if (header.any { it.isEmpty() }) {
            throw InputException("Catalog CSV has a blank column name")
        }
        if (header.size != header.distinct().size) {
            val duplicate = header.groupingBy { it }.eachCount().filter { it.value > 1 }.keys.first()
            throw InputException("Catalog CSV has duplicate column: $duplicate")
        }
        val idIndex = header.indexOf("id")
        val nameIndex = header.indexOf("name")
        if (idIndex < 0 || nameIndex < 0) {
            throw InputException("Catalog CSV must have 'id' and 'name' columns")
        }
        val gtinIndex = header.indexOf("gtin")
        val categoryIndex = header.indexOf("category")
        val products = mutableListOf<Product>()
        records.drop(1).forEach { record ->
            if (record.cells.all { it.isBlank() }) return@forEach
            val cells = record.cells
            if (cells.size > header.size) {
                throw InputException(
                    "Catalog CSV line ${record.line}: expected at most ${header.size} columns, got ${cells.size}",
                )
            }
            fun cell(index: Int): String? =
                if (index >= 0 && index < cells.size) cells[index].trim().ifEmpty { null } else null
            val id = cell(idIndex) ?: throw InputException("Catalog CSV line ${record.line}: missing id")
            val name = cell(nameIndex) ?: throw InputException("Catalog CSV line ${record.line}: missing name")
            products.add(
                Product(
                    id = id,
                    name = name,
                    gtin = cell(gtinIndex),
                    category = cell(categoryIndex),
                ),
            )
        }
        if (products.isEmpty()) throw InputException("Catalog CSV has no product rows: $path")
        return products
    }

    private data class CsvRecord(val line: Int, val cells: List<String>)

    private fun parseCsv(text: String): List<CsvRecord> {
        val records = mutableListOf<CsvRecord>()
        var cells = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var afterQuote = false
        var line = 1
        var recordStartLine = 1
        var index = 0

        fun finishRecord() {
            cells.add(current.toString())
            current.clear()
            records.add(CsvRecord(recordStartLine, cells))
            cells = mutableListOf()
            afterQuote = false
        }

        while (index < text.length) {
            val char = text[index]
            if (inQuotes) {
                when {
                    char == '"' && index + 1 < text.length && text[index + 1] == '"' -> {
                        current.append('"')
                        index += 2
                    }
                    char == '"' -> {
                        inQuotes = false
                        afterQuote = true
                        index++
                    }
                    else -> {
                        if (char == '\n') line++
                        current.append(char)
                        index++
                    }
                }
                continue
            }
            if (afterQuote) {
                when (char) {
                    ',' -> {
                        cells.add(current.toString())
                        current.clear()
                        afterQuote = false
                        index++
                    }
                    '\r' -> {
                        if (index + 1 < text.length && text[index + 1] == '\n') index++
                        finishRecord()
                        line++
                        recordStartLine = line
                        index++
                    }
                    '\n' -> {
                        finishRecord()
                        line++
                        recordStartLine = line
                        index++
                    }
                    else -> throw InputException(
                        "Catalog CSV line $line: unexpected character after closing quote",
                    )
                }
                continue
            }
            when (char) {
                '"' -> {
                    if (current.isNotEmpty()) {
                        throw InputException("Catalog CSV line $line: unexpected quote in unquoted field")
                    }
                    inQuotes = true
                    index++
                }
                ',' -> {
                    cells.add(current.toString())
                    current.clear()
                    index++
                }
                '\r' -> {
                    if (index + 1 < text.length && text[index + 1] == '\n') index++
                    finishRecord()
                    line++
                    recordStartLine = line
                    index++
                }
                '\n' -> {
                    finishRecord()
                    line++
                    recordStartLine = line
                    index++
                }
                else -> {
                    current.append(char)
                    index++
                }
            }
        }
        if (inQuotes) throw InputException("Catalog CSV has an unterminated quoted field")
        if (afterQuote || current.isNotEmpty() || cells.isNotEmpty()) {
            finishRecord()
        }
        return records
    }
}
