package auditor.application.usecase

import auditor.application.error.InputException
import auditor.application.port.CatalogReader
import auditor.application.port.ChannelRulesReader
import auditor.application.port.EnrichmentReader
import auditor.application.port.FeedReader
import auditor.application.port.FeedSchemaReader
import auditor.application.port.FeedWriter
import auditor.application.port.FitmentReader
import auditor.application.port.ReportWriter
import auditor.domain.enrichment.EnrichmentData
import auditor.domain.feed.FeedData
import auditor.domain.feed.FeedSchema
import auditor.domain.fitment.FitmentData
import auditor.domain.model.AuditContext
import auditor.domain.model.AuditReport
import auditor.domain.model.ChannelRule
import auditor.domain.model.Product
import auditor.domain.service.AuditCatalog
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

data class AuditCatalogResult(
    val report: AuditReport,
    val writtenPaths: List<Path>,
)

data class LoadedAudit(
    val report: AuditReport,
    val products: List<Product>,
    val channels: List<ChannelRule>,
    val enrichment: EnrichmentData,
    val fitment: FitmentData,
    val feed: FeedData,
    val feedSchemas: Map<String, FeedSchema>,
)

class AuditCatalogUseCase(
    private val catalogReader: CatalogReader,
    private val channelRulesReader: ChannelRulesReader,
    private val reportWriters: List<ReportWriter>,
    private val auditCatalog: AuditCatalog = AuditCatalog(),
    private val enrichmentReader: EnrichmentReader? = null,
    private val fitmentReader: FitmentReader? = null,
    private val feedReader: FeedReader? = null,
    private val feedSchemaReader: FeedSchemaReader? = null,
    private val feedWriter: FeedWriter? = null,
) {
    fun load(
        catalogPath: Path,
        channelsPath: Path,
        enrichmentPath: Path? = null,
        fitmentPath: Path? = null,
        feedPath: Path? = null,
        feedSchemaPath: Path? = null,
    ): LoadedAudit {
        val products = normalizeProducts(
            readInput("catalog", catalogPath) { catalogReader.read(catalogPath) },
        )
        val channels = readInput("channel rules", channelsPath) { channelRulesReader.read(channelsPath) }
        val enrichment = enrichmentPath?.let { path ->
            val reader = enrichmentReader ?: throw InputException("Enrichment reader is not configured")
            readInput("enrichment", path) { reader.read(path) }
        } ?: EnrichmentData()
        val fitment = fitmentPath?.let { path ->
            val reader = fitmentReader ?: throw InputException("Fitment reader is not configured")
            readInput("fitment", path) { reader.read(path) }
        } ?: FitmentData()
        val feed = feedPath?.let { path ->
            val reader = feedReader ?: throw InputException("Feed reader is not configured")
            readInput("feed", path) { reader.read(path) }
        } ?: FeedData()
        val feedSchemas = feedSchemaPath?.let { path ->
            val reader = feedSchemaReader ?: throw InputException("Feed schema reader is not configured")
            readInput("feed schema", path) { reader.read(path) }
        } ?: emptyMap()
        validateReferences(
            productIds = products.map { it.id }.toSet(),
            channelIds = channels.map { it.id }.toSet(),
            enrichment = enrichment,
            fitment = fitment,
            feed = feed,
            feedSchemas = feedSchemas,
        )
        val context = AuditContext(
            enrichment = enrichment,
            fitment = fitment,
            feed = feed,
            feedSchemas = feedSchemas,
        )
        val report = auditCatalog.audit(products, channels, catalogPath.toString(), context)
        return LoadedAudit(
            report = report,
            products = products,
            channels = channels,
            enrichment = enrichment,
            fitment = fitment,
            feed = feed,
            feedSchemas = feedSchemas,
        )
    }

    fun execute(
        catalogPath: Path,
        channelsPath: Path,
        outputDir: Path,
        formats: List<String>,
        enrichmentPath: Path? = null,
        fitmentPath: Path? = null,
        feedPath: Path? = null,
        feedSchemaPath: Path? = null,
    ): AuditCatalogResult {
        val available = reportWriters.map { it.format }.toSet()
        val unknown = formats.filterNot { it in available }
        if (unknown.isNotEmpty()) {
            throw InputException("unknown format(s): ${unknown.joinToString(", ")}")
        }
        val loaded = load(
            catalogPath = catalogPath,
            channelsPath = channelsPath,
            enrichmentPath = enrichmentPath,
            fitmentPath = fitmentPath,
            feedPath = feedPath,
            feedSchemaPath = feedSchemaPath,
        )
        val report = loaded.report
        Files.createDirectories(outputDir)
        val selected = reportWriters.filter { it.format in formats }
        val written = selected.map { writer ->
            val path = outputDir.resolve("report.${writer.format}")
            writer.write(report, path)
            path
        }.toMutableList()
        val feedConfigured = loaded.feed.products.isNotEmpty() || loaded.feedSchemas.isNotEmpty()
        if (feedConfigured) {
            if (feedWriter != null) {
                val feedOutput = outputDir.resolve("feed.json")
                feedWriter.write(report.feed, feedOutput)
                written.add(feedOutput)
            }
        } else {
            Files.deleteIfExists(outputDir.resolve("feed.json"))
        }
        return AuditCatalogResult(report = report, writtenPaths = written)
    }

    private fun <T> readInput(label: String, path: Path, read: () -> T): T = try {
        read()
    } catch (error: InputException) {
        throw error
    } catch (error: IOException) {
        throw InputException("Could not read $label file $path: ${error.message}")
    }

    private fun normalizeProducts(products: List<Product>): List<Product> {
        if (products.isEmpty()) throw InputException("Catalog has no products")
        val seen = mutableSetOf<String>()
        return products.map { product ->
            val id = product.id.trim()
            val name = product.name.trim()
            if (id.isEmpty()) throw InputException("Catalog product has a blank id")
            if (name.isEmpty()) throw InputException("Catalog product '$id' has a blank name")
            if (!seen.add(id)) throw InputException("Duplicate product id: $id")
            product.copy(
                id = id,
                name = name,
                gtin = product.gtin?.trim()?.ifEmpty { null },
                category = product.category?.trim()?.ifEmpty { null },
            )
        }
    }

    private fun validateReferences(
        productIds: Set<String>,
        channelIds: Set<String>,
        enrichment: EnrichmentData,
        fitment: FitmentData,
        feed: FeedData,
        feedSchemas: Map<String, FeedSchema>,
    ) {
        val unknownEnrichment = enrichment.proposals
            .map { it.productId }
            .filterNot { it in productIds }
            .distinct()
        if (unknownEnrichment.isNotEmpty()) {
            throw InputException(
                "Enrichment references unknown product id(s): ${unknownEnrichment.joinToString(", ")}",
            )
        }
        val unknownFitment = (fitment.edges.map { it.productId } + fitment.claims.map { it.productId })
            .filterNot { it in productIds }
            .distinct()
        if (unknownFitment.isNotEmpty()) {
            throw InputException(
                "Fitment references unknown product id(s): ${unknownFitment.joinToString(", ")}",
            )
        }
        val unknownFeed = feed.products
            .map { it.productId }
            .filterNot { it in productIds }
            .distinct()
        if (unknownFeed.isNotEmpty()) {
            throw InputException(
                "Feed references unknown product id(s): ${unknownFeed.joinToString(", ")}",
            )
        }
        val unknownSchemas = feedSchemas.keys.filterNot { it in channelIds }
        if (unknownSchemas.isNotEmpty()) {
            throw InputException(
                "Feed schema references unknown channel id(s): ${unknownSchemas.joinToString(", ")}",
            )
        }
    }
}
