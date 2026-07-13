package auditor.domain.gate

import auditor.domain.model.AuditContext
import auditor.domain.model.ChannelRule
import auditor.domain.model.GateCheck
import auditor.domain.model.Product

interface Gate {
    val id: String
    fun evaluate(product: Product, channel: ChannelRule, context: AuditContext = AuditContext()): GateCheck
}
