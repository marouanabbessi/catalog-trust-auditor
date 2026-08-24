package auditor.application.port

import auditor.domain.feed.FeedData
import java.nio.file.Path

interface FeedReader {
    fun read(path: Path): FeedData
}
