package com.fmna.zebraqln420

/** Field test record kept on the phone until cleared by the operator. */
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
    /** Full-height shipping raster with two alignment marks and no customer data. */
    fun rasterLabel(settings: PrinterSettings, index: Int): String {
        require(index in 1..10)
        val width = settings.widthDots
        val height = settings.heightDots
        val raster = ZplRasterEncoder.label(alignmentMarks(width, height), width, height)
        return raster.replace("^PQ1", "^FO24,56^A0N,24,20^FDTEST $index^FS\r\n^PQ1")
    }

    fun alignmentMarks(width: Int, height: Int): IntArray {
        val pixels = IntArray(width * height) { -1 }
        for (top in listOf(24, height - 28)) {
            for (y in top until top + 4) pixels.fill(0xff000000.toInt(), y * width + 20, (y + 1) * width - 20)
        }
        return pixels
    }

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
        } + listOfNotNull(before.missing?.let { "no reply before: $it" }, after.missing?.let { "no reply: $it" })
    }
}
