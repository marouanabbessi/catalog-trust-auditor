package auditor.adapter.outbound.channels

import auditor.application.error.InputException
import auditor.application.port.ChannelRulesReader
import auditor.domain.model.ChannelRule
import auditor.domain.service.ChannelRuleValidator
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path

class JsonChannelRulesReader(
    private val validator: ChannelRuleValidator = ChannelRuleValidator(),
) : ChannelRulesReader {
    private val json = Json

    override fun read(path: Path): List<ChannelRule> {
        if (!Files.exists(path)) throw InputException("Channel rules file not found: $path")
        val text = Files.readString(path).removePrefix("\uFEFF")
        val rules = try {
            json.decodeFromString<ChannelRulesDto>(text).channels.map { it.toDomain() }
        } catch (error: SerializationException) {
            throw InputException("Channel rules JSON is invalid: ${error.message}")
        }
        try {
            validator.validate(rules)
        } catch (error: IllegalArgumentException) {
            throw InputException(error.message ?: "Channel rules are invalid")
        }
        return rules
    }
}
