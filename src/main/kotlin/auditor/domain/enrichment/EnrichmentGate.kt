package auditor.domain.enrichment

import auditor.domain.gate.Gate
import auditor.domain.model.AuditContext
import auditor.domain.model.ChannelRule
import auditor.domain.model.GateCheck
import auditor.domain.model.Product
import auditor.domain.model.Verdict

class EnrichmentGate : Gate {
    override val id = "attributes"

    override fun evaluate(product: Product, channel: ChannelRule, context: AuditContext): GateCheck {
        val evaluation = context.enrichmentEvaluation ?: EnrichmentEvaluator().evaluate(context.enrichment)
        val rejected = evaluation.rejectedFor(product.id)
        if (rejected.isNotEmpty()) {
            val first = rejected.first()
            return GateCheck(
                gate = id,
                verdict = Verdict.NO_GO,
                rule = first.rule,
                message = "Attribute '${first.attribute}' rejected (${first.rule}): ${first.reason}",
            )
        }
        val missing = channel.requiredAttributes.filter { attribute ->
            evaluation.acceptedFor(product.id, attribute.trim()).isEmpty()
        }
        if (missing.isNotEmpty()) {
            return GateCheck(
                gate = id,
                verdict = Verdict.NO_GO,
                rule = "ATTRIBUTE_MISSING",
                message = "Missing evidence-backed attribute(s): ${missing.joinToString(", ")}",
            )
        }
        val accepted = evaluation.entries.filter {
            it.productId == product.id && it.status == EvidenceStatus.ACCEPTED
        }
        val message = if (accepted.isEmpty()) {
            "No enrichment proposals; no required attributes"
        } else {
            accepted.joinToString("; ") { it.reason }
        }
        return GateCheck(gate = id, verdict = Verdict.GO, rule = null, message = message)
    }
}
