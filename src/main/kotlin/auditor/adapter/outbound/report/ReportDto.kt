package auditor.adapter.outbound.report

import auditor.adapter.outbound.feed.BuiltFeedDto
import auditor.adapter.outbound.feed.toDto
import auditor.domain.enrichment.EvidenceEntry
import auditor.domain.model.AuditReport
import auditor.domain.model.ChannelScorecard
import auditor.domain.model.GateCheck
import auditor.domain.model.GateResult
import kotlinx.serialization.Serializable

@Serializable
data class GateCheckDto(
    val gate: String,
    val verdict: String,
    val rule: String?,
    val message: String,
)

@Serializable
data class GateResultDto(
    val productId: String,
    val productName: String,
    val gtin: String?,
    val channelId: String,
    val channelName: String,
    val verdict: String,
    val rule: String?,
    val message: String,
    val checks: List<GateCheckDto>,
)

@Serializable
data class ChannelScorecardDto(
    val channelId: String,
    val channelName: String,
    val total: Int,
    val passed: Int,
    val failed: Int,
    val passRate: Double,
)

@Serializable
data class EvidenceEntryDto(
    val productId: String,
    val attribute: String,
    val value: String,
    val unit: String?,
    val source: String?,
    val observedAt: String?,
    val status: String,
    val rule: String?,
    val reason: String,
)

@Serializable
data class AuditReportDto(
    val catalog: String,
    val channels: List<String>,
    val results: List<GateResultDto>,
    val scorecard: List<ChannelScorecardDto>,
    val evidence: List<EvidenceEntryDto>,
    val feed: List<BuiltFeedDto>,
)

fun AuditReport.toDto() = AuditReportDto(
    catalog = catalog,
    channels = channels,
    results = results.map { it.toDto() },
    scorecard = scorecard.map { it.toDto() },
    evidence = evidence.map { it.toDto() },
    feed = feed.map { it.toDto() },
)

fun GateResult.toDto() = GateResultDto(
    productId = productId,
    productName = productName,
    gtin = gtin,
    channelId = channelId,
    channelName = channelName,
    verdict = verdict.label,
    rule = rule,
    message = message,
    checks = checks.map { it.toDto() },
)

fun GateCheck.toDto() = GateCheckDto(
    gate = gate,
    verdict = verdict.label,
    rule = rule,
    message = message,
)

fun ChannelScorecard.toDto() = ChannelScorecardDto(
    channelId = channelId,
    channelName = channelName,
    total = total,
    passed = passed,
    failed = failed,
    passRate = passRate,
)

fun EvidenceEntry.toDto() = EvidenceEntryDto(
    productId = productId,
    attribute = attribute,
    value = value,
    unit = unit,
    source = source,
    observedAt = observedAt?.toString(),
    status = status.name.lowercase(),
    rule = rule,
    reason = reason,
)
