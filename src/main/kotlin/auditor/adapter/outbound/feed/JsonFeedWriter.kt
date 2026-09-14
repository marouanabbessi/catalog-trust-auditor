package auditor.adapter.outbound.feed

import auditor.application.port.FeedWriter
import auditor.domain.feed.BuiltFeed
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path

class JsonFeedWriter : FeedWriter {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    override fun write(feeds: List<BuiltFeed>, path: Path) {
        Files.writeString(path, json.encodeToString(FeedReportDto(feeds.map { it.toDto() })) + "\n")
    }
}
