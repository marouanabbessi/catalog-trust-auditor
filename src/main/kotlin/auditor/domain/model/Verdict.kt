package auditor.domain.model

enum class Verdict {
    GO,
    NO_GO;

    val label: String
        get() = if (this == GO) "GO" else "NO-GO"
}
