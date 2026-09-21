package auditor.adapter.outbound.report

import java.util.Locale

object PercentFormat {
    fun format(rate: Double): String = String.format(Locale.ROOT, "%.1f%%", rate * 100)
}
