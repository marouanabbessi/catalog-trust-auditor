package auditor.application.port

import auditor.domain.model.ChannelRule
import java.nio.file.Path

interface ChannelRulesReader {
    fun read(path: Path): List<ChannelRule>
}
