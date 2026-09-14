package auditor.adapter.outbound.feed

import auditor.application.error.InputException
import auditor.application.port.FeedSchemaReader
import auditor.domain.feed.FeedSchema
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path

class JsonFeedSchemaReader : FeedSchemaReader {
    private val json = Json

    override fun read(path: Path): Map<String, FeedSchema> {
        if (!Files.exists(path)) throw InputException("Feed schema file not found: $path")
        val dto = try {
            json.decodeFromString<FeedSchemasDto>(Files.readString(path).removePrefix("\uFEFF"))
        } catch (error: SerializationException) {
            throw InputException("Feed schema JSON is invalid: ${error.message}")
        }
        val schemas = linkedMapOf<String, FeedSchema>()
        dto.schemas.forEach { schema ->
            if (schema.channelId.isBlank()) throw InputException("Feed schema has a blank channelId")
            val channelId = schema.channelId.trim()
            if (schemas.containsKey(channelId)) {
                throw InputException("Duplicate feed schema for channel: $channelId")
            }
            val required = schema.requiredFields.map { it.trim() }
            if (required.any { it.isBlank() }) {
                throw InputException("Feed schema '$channelId' has a blank required field")
            }
            if (required.size != required.distinct().size) {
                throw InputException("Feed schema '$channelId' has duplicate required fields")
            }
            val allowed = schema.allowedFields?.map { it.trim() }
            if (allowed != null) {
                if (allowed.any { it.isBlank() }) {
                    throw InputException("Feed schema '$channelId' has a blank allowed field")
                }
                if (allowed.size != allowed.distinct().size) {
                    throw InputException("Feed schema '$channelId' has duplicate allowed fields")
                }
                val missing = required.filterNot { it in allowed }
                if (missing.isNotEmpty()) {
                    throw InputException(
                        "Feed schema '$channelId' requires field(s) not in allowedFields: ${missing.joinToString(", ")}",
                    )
                }
            }
            schemas[channelId] = schema.toDomain()
        }
        return schemas
    }
}
