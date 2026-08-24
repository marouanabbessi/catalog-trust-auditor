package auditor.application.port

import auditor.domain.feed.FeedSchema
import java.nio.file.Path

interface FeedSchemaReader {
    fun read(path: Path): Map<String, FeedSchema>
}
