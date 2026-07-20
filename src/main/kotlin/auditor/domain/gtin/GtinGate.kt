package auditor.domain.gtin

import auditor.domain.gate.Gate
import auditor.domain.model.AuditContext
import auditor.domain.model.ChannelRule
import auditor.domain.model.GateCheck
import auditor.domain.model.Product
import auditor.domain.model.Verdict

class GtinGate : Gate {
    override val id = "identity"

    override fun evaluate(product: Product, channel: ChannelRule, context: AuditContext): GateCheck {
        val gtin = product.gtin?.trim().orEmpty()
        if (gtin.isEmpty()) {
            return when {
                channel.allowMissingGtin -> result(
                    Verdict.GO, null, "No GTIN; allowed by channel",
                )
                channel.requireGtin -> result(
                    Verdict.NO_GO, "GTIN_MISSING", "GTIN is required by this channel",
                )
                else -> result(
                    Verdict.GO, null, "No GTIN; not required by channel",
                )
            }
        }
        val check = Gtin.check(gtin)
        if (!check.valid) {
            return result(Verdict.NO_GO, check.rule, check.message)
        }
        if (Gtin.isReserved(gtin) && !channel.allowReserved) {
            return result(
                Verdict.NO_GO, "GTIN_RESERVED",
                "GTIN is in a reserved range and this channel does not allow it",
            )
        }
        if (Gtin.isCoupon(gtin) && !channel.allowCoupon) {
            return result(
                Verdict.NO_GO, "GTIN_COUPON",
                "GTIN is in a coupon range and this channel does not allow it",
            )
        }
        val notes = buildList {
            if (Gtin.isReserved(gtin)) add("reserved range allowed by channel")
            if (Gtin.isCoupon(gtin)) add("coupon range allowed by channel")
        }
        val message = if (notes.isEmpty()) check.message else "${check.message} (${notes.joinToString("; ")})"
        return result(Verdict.GO, null, message)
    }

    private fun result(verdict: Verdict, rule: String?, message: String) =
        GateCheck(gate = id, verdict = verdict, rule = rule, message = message)
}
