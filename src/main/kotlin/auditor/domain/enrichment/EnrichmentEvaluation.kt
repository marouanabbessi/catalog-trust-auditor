package auditor.domain.enrichment

data class EnrichmentEvaluation(
    val entries: List<EvidenceEntry>,
) {
    fun acceptedFor(productId: String, attribute: String): List<EvidenceEntry> =
        entries.filter {
            it.productId == productId &&
                it.attribute.equals(attribute, ignoreCase = true) &&
                it.status == EvidenceStatus.ACCEPTED
        }

    fun rejectedFor(productId: String): List<EvidenceEntry> =
        entries.filter { it.productId == productId && it.status == EvidenceStatus.REJECTED }
}
