package auditor.adapter

import auditor.adapter.outbound.feed.JsonFeedWriter
import auditor.domain.feed.BuiltFeed
import auditor.domain.feed.BuiltFeedField
import auditor.domain.feed.FeedFieldStatus
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertTrue

class JsonFeedWriterTest {
    @Test
    fun `writes mapped and dropped feed fields`(@TempDir dir: Path) {
        val feeds = listOf(
            BuiltFeed(
                productId = "BP-42",
                channelId = "google",
                fields = listOf(
                    BuiltFeedField("title", FeedFieldStatus.MAPPED, value = "Brake pad BP-42", source = "catalog"),
                    BuiltFeedField("weight", FeedFieldStatus.DROPPED, reason = "unbacked"),
                ),
                missingRequired = emptyList(),
                valid = true,
            ),
        )
        val file = dir.resolve("feed.json")
        JsonFeedWriter().write(feeds, file)
        val text = Files.readString(file)
        assertTrue(text.contains("\"productId\": \"BP-42\""))
        assertTrue(text.contains("\"status\": \"mapped\""))
        assertTrue(text.contains("\"status\": \"dropped\""))
        assertTrue(text.contains("\"reason\": \"unbacked\""))
        assertTrue(text.contains("\"valid\": true"))
    }
}
