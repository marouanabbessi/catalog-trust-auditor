package auditor.domain.feed

import auditor.domain.gate.Gate
import auditor.domain.model.AuditContext
import auditor.domain.model.ChannelRule
import auditor.domain.model.GateCheck
import auditor.domain.model.Product
import auditor.domain.model.Verdict

class FeedGate : Gate {
    override val id = "channels"

    override fun evaluate(product: Product, channel: ChannelRule, context: AuditContext): GateCheck {
        val schema = context.feedSchemas[channel.id]
        if (schema == null) {
            return GateCheck(
                gate = id,
                verdict = Verdict.GO,
                rule = null,
                message = "No feed schema configured for channel ${channel.id}",
            )
        }
        val built = context.builtFeeds[product.id to channel.id]
            ?: FeedBuilder().build(product, channel, context.feed, context.feedSchemas)
        if (!built.valid) {
            return GateCheck(
                gate = id,
                verdict = Verdict.NO_GO,
                rule = "FEED_REQUIRED_FIELD_MISSING",
                message = "Feed is missing required field(s): ${built.missingRequired.joinToString(", ")}",
            )
        }
        val mapped = built.fields.count { it.status == FeedFieldStatus.MAPPED }
        val dropped = built.fields.count { it.status == FeedFieldStatus.DROPPED }
        return GateCheck(
            gate = id,
            verdict = Verdict.GO,
            rule = null,
            message = "Feed valid: $mapped mapped, $dropped dropped",
        )
    }
}
