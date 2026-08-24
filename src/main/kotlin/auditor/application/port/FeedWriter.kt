package auditor.application.port

import auditor.domain.feed.BuiltFeed
import java.nio.file.Path

interface FeedWriter {
    fun write(feeds: List<BuiltFeed>, path: Path)
}
