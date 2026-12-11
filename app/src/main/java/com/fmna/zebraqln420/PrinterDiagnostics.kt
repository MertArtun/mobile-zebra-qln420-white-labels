package com.fmna.zebraqln420

/** Field test record kept on the phone until the operator copies it into a message. */
internal class DiagnosticLog(
    private val load: () -> String,
    private val save: (String) -> Unit
) {
    fun text(): String = load()

    fun append(title: String, lines: List<String> = emptyList()) {
        val entry = buildString {
            appendLine("— $title")
            lines.forEach { appendLine("  $it") }
        }
        save((load() + entry).takeLast(MAX_CHARS))
    }

    fun clear() = save("")

    companion object {
        const val MAX_CHARS = 30_000
    }
}

internal object PrinterDiagnostics {
    /** Zebra counts every bar mark or gap it detects, printed or not; the last fed length is in dots. */
    val COUNTERS = listOf("odometer.media_marker_count", "odometer.label_dot_length")

    /** "odometer.media_marker_count: 120 → 122 (+2)" so a reader sees how many gaps the sensor found. */
    fun counterChanges(before: PrinterReadout, after: PrinterReadout): List<String> {
        val old = before.values.toMap()
        return after.values.map { (name, value) ->
            val previous = old[name]
            val delta = previous?.toLongOrNull()?.let { from -> value.toLongOrNull()?.let { it - from } }
            when {
                previous == null -> "$name: $value"
                delta == null -> "$name: $previous → $value"
                else -> "$name: $previous → $value (${if (delta >= 0) "+" else ""}$delta)"
            }
        } + listOfNotNull(after.missing?.let { "no reply: $it" })
    }
}
