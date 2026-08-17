package auditor.domain.service

import auditor.domain.model.ChannelRule

class ChannelRuleValidator {
    fun validate(rules: List<ChannelRule>) {
        require(rules.isNotEmpty()) { "Channel rules must contain at least one channel" }
        val ids = mutableSetOf<String>()
        rules.forEach { rule ->
            val id = rule.id.trim()
            require(id.isNotEmpty()) { "Channel id must not be blank" }
            require(rule.name.isNotBlank()) { "Channel '$id' must have a name" }
            require(ids.add(id)) { "Duplicate channel id: $id" }
            require(!(rule.requireGtin && rule.allowMissingGtin)) {
                "Channel '$id' cannot both require a GTIN and allow a missing GTIN"
            }
            val attributes = mutableSetOf<String>()
            rule.requiredAttributes.forEach { attribute ->
                require(attribute.isNotBlank()) { "Channel '$id' has a blank required attribute" }
                require(attributes.add(attribute.trim().lowercase())) {
                    "Channel '$id' has duplicate required attribute: $attribute"
                }
            }
        }
    }
}
