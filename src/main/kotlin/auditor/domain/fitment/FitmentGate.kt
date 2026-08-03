package auditor.domain.fitment

import auditor.domain.gate.Gate
import auditor.domain.model.AuditContext
import auditor.domain.model.ChannelRule
import auditor.domain.model.GateCheck
import auditor.domain.model.Product
import auditor.domain.model.Verdict

class FitmentGate : Gate {
    override val id = "relationships"

    override fun evaluate(product: Product, channel: ChannelRule, context: AuditContext): GateCheck {
        val claims = context.fitment.claims.filter { it.productId == product.id }
        if (claims.isEmpty()) {
            if (channel.requireFitment) {
                return GateCheck(
                    gate = id,
                    verdict = Verdict.NO_GO,
                    rule = "FITMENT_MISSING",
                    message = "Channel requires at least one fitment claim",
                )
            }
            return GateCheck(gate = id, verdict = Verdict.GO, rule = null, message = "No fitment claims")
        }
        val graph = context.fitmentGraph ?: FitmentGraph(context.fitment.edges)
        val decisions = claims.map { claim -> claim to graph.evaluate(claim) }
        val unknown = decisions.firstOrNull { it.second is FitmentDecision.Unknown }
        if (unknown != null) {
            val decision = unknown.second as FitmentDecision.Unknown
            return GateCheck(
                gate = id,
                verdict = Verdict.NO_GO,
                rule = "FITMENT_UNKNOWN",
                message = "Fitment claim for ${describe(unknown.first)} is UNKNOWN: missing ${decision.missing} (${decision.message})",
            )
        }
        val fits = decisions.map { it.second as FitmentDecision.Fits }
        val sources = fits.mapNotNull { it.edge.source }.distinct().joinToString(", ")
        return GateCheck(
            gate = id,
            verdict = Verdict.GO,
            rule = null,
            message = "FITS with covering edge(s) from $sources",
        )
    }

    private fun describe(claim: FitmentClaim): String = listOfNotNull(
        claim.year?.toString(),
        claim.make,
        claim.model,
        claim.engine,
        claim.position,
    ).joinToString(" ")
}
