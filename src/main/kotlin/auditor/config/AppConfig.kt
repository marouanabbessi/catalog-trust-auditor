package auditor.config

import auditor.adapter.outbound.catalog.CompositeCatalogReader
import auditor.adapter.outbound.channels.JsonChannelRulesReader
import auditor.adapter.outbound.enrichment.JsonEnrichmentReader
import auditor.adapter.outbound.feed.JsonFeedReader
import auditor.adapter.outbound.feed.JsonFeedSchemaReader
import auditor.adapter.outbound.feed.JsonFeedWriter
import auditor.adapter.outbound.fitment.JsonFitmentReader
import auditor.adapter.outbound.report.CsvReportWriter
import auditor.adapter.outbound.report.HtmlReportWriter
import auditor.adapter.outbound.report.JsonReportWriter
import auditor.application.usecase.AuditCatalogUseCase
import auditor.application.usecase.CatalogQueryUseCase
import auditor.application.usecase.LoadedAudit
import auditor.domain.service.AuditCatalog

object AppConfig {
    fun useCase(): AuditCatalogUseCase = AuditCatalogUseCase(
        catalogReader = CompositeCatalogReader(),
        channelRulesReader = JsonChannelRulesReader(),
        reportWriters = listOf(JsonReportWriter(), CsvReportWriter(), HtmlReportWriter()),
        auditCatalog = AuditCatalog(),
        enrichmentReader = JsonEnrichmentReader(),
        fitmentReader = JsonFitmentReader(),
        feedReader = JsonFeedReader(),
        feedSchemaReader = JsonFeedSchemaReader(),
        feedWriter = JsonFeedWriter(),
    )

    fun queryUseCase(loaded: LoadedAudit): CatalogQueryUseCase = CatalogQueryUseCase(loaded)
}
