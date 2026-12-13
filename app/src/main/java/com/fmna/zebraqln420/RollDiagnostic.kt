package com.fmna.zebraqln420

/** Fixed 4 × 6 in stock at 203 dpi. Never pass these formats through the normal profile decorator. */
internal enum class RollDiagnostic {
    A, B, C, D, E, SENSOR_GRAPH;

    val gapTrial get() = this == D || this == E
    val count get() = if (this == E) 10 else 2

    fun commands(): String {
        if (this == SENSOR_GRAPH) return "~JG\r\n"
        val width = 812
        val height = if (this == C) 256 else 1218
        val marks = PrinterDiagnostics.alignmentMarks(width, height)
        val graphic = ZplRasterEncoder.graphicFields(marks, width, height)
        return buildString {
            for (index in 1..count) {
                append("^XA\r\n")
                if (this@RollDiagnostic == B || this@RollDiagnostic == C) append("^MNY\r\n")
                append("^PW$width\r\n^LH0,0\r\n^PON\r\n^LT0\r\n^LS0\r\n")
                append(graphic)
                // Match both ends of a print even when they land on different labels.
                val id = "${this@RollDiagnostic.name}$index"
                append("^FO24,56^A0N,32,26^FD$id TOP^FS\r\n")
                append("^FO24,${height - 88}^A0N,32,26^FD$id END^FS\r\n")
                append("^PQ1\r\n^XZ\r\n")
            }
        }
    }

    companion object {
        val position = listOf("media.tof", "ezpl.tear_off")
        val readings = PrinterDiagnostics.COUNTERS + listOf(
            "zpl.label_length", "media.sense_mode", "sensor.gap.cur", "sensor.gap.thold"
        ) + position

        /** Keep the baseline even if the printer stops responding immediately after printing. */
        fun compare(before: PrinterReadout, after: PrinterReadout): List<String> {
            val received = after.values.map { it.first }.toSet()
            val baselineOnly = before.values.filterNot { it.first in received }
                .map { (name, value) -> "$name: $value → ?" }
            return PrinterDiagnostics.counterChanges(before, after) + baselineOnly
        }
    }
}
