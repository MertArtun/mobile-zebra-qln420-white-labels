package com.fmna.zebraqln420

/** One printer, one serialized job at a time. The durable backup survives a lost socket or app restart. */
internal class GapThresholdTrial(
    private val session: PrinterConnectionSession,
    private val address: String,
    private val create: () -> PrinterConnectionSession.Connection,
    private val backup: () -> Int?,
    private val persist: (Int?) -> Boolean
) {
    class Failure(val details: String, cause: Exception? = null) : Exception(details, cause)

    private fun read(keys: List<String>): Map<String, String> {
        val reply = session.readSettingsFrom(address, keys, create)
        if (reply.missing != null) throw Failure("no reply: " + reply.missing)
        val values = reply.values.toMap()
        for ((key, expected) in required) {
            if (values[key] != expected) throw Failure("$key: " + values[key])
        }
        return values
    }

    private fun verify(value: Int) {
        val actual = try {
            session.tryGapThreshold(address, value)
        } catch (error: Exception) {
            throw Failure("GAP $value → ?", error)
        }
        if (actual != value) throw Failure("GAP $value → " + (actual ?: "?"))
    }

    fun start(): PrinterReadout {
        if (backup() != null) throw Failure("GAP restore pending")
        val values = read((required.keys + RollDiagnostic.readings).toList())
        val original = values[threshold]?.toIntOrNull()
        val paper = values["sensor.gap.cur"]?.toIntOrNull()
        if (original == null || original !in 30 until TEST || paper == null || paper !in (TEST + 1)..255) {
            throw Failure("sensor.gap.thold=$original, sensor.gap.cur=$paper")
        }
        if (!persist(original)) throw Failure("GAP backup failed")
        try {
            // Prove the round trip on this firmware before committing any paper.
            verify(TEST)
            verify(original)
            verify(TEST)
            session.print(RollDiagnostic.D.commands().toByteArray(Charsets.US_ASCII))
        } catch (error: Exception) {
            val recovery = runCatching { restore() }.getOrNull()
            val detail = (error as? Failure)?.details ?: "D1/D2: ?"
            throw Failure(detail + ", GAP $original → " + (recovery ?: "?"), error)
        }
        return PrinterReadout(RollDiagnostic.readings.map { it to values.getValue(it) }, null)
    }

    fun restore(): Int {
        val original = backup() ?: throw Failure("No GAP backup")
        if (original !in 30 until TEST) throw Failure("Invalid GAP backup")
        val actual = read(required.keys.toList() + threshold)[threshold]?.toIntOrNull()
        when (actual) {
            original -> Unit
            TEST -> verify(original)
            else -> throw Failure("Unexpected GAP: $actual")
        }
        check(persist(null))
        return original
    }

    companion object {
        const val TEST = 90
        private const val threshold = "sensor.gap.thold"
        private val required = mapOf("appl.name" to "V68.20.15", "media.type" to "label", "media.sense_mode" to "gap")
    }
}
