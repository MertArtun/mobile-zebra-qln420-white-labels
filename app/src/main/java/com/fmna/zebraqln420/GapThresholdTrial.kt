package com.fmna.zebraqln420

/** One printer, one serialized job at a time. The durable backup survives a lost socket or app restart. */
internal class GapThresholdTrial(
    private val session: PrinterConnectionSession,
    private val address: String,
    private val create: () -> PrinterConnectionSession.Connection,
    private val backup: () -> Int?,
    private val savedOriginal: () -> Int?,
    private val persistUndo: (Int?) -> Boolean,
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
            // A lost response can follow a successful change. Read back without replaying the write.
            runCatching { read(required.keys.toList() + threshold)[threshold]?.toIntOrNull() }
                .getOrNull() ?: throw Failure("GAP $value → ?", error)
        }
        if (actual != value) throw Failure("GAP $value → " + (actual ?: "?"))
    }

    fun start(test: RollDiagnostic = RollDiagnostic.D, guided: Boolean = false): PrinterReadout {
        require(test.gapTrial)
        if (backup() != null || savedOriginal() != null) throw Failure("GAP restore pending")
        val keys = required.keys + RollDiagnostic.readings
        val values = read(if (guided) (keys + SetupPolicy.keys).toList() else keys.toList())
        if (guided && SetupPolicy.inspect(PrinterReadout(values.toList(), null), false, false) != SetupPolicy.Status.CHECK)
            throw Failure("Setup preflight changed")
        val original = values[threshold]?.toIntOrNull()
        val paper = values["sensor.gap.cur"]?.toIntOrNull()
        if (original == null || original !in 30 until TEST || paper == null || paper !in (TEST + 1)..255) {
            throw Failure("sensor.gap.thold=$original, sensor.gap.cur=$paper")
        }
        if (test == RollDiagnostic.E && (values["zpl.label_length"] != "1218" ||
                marker(values) == null)) throw Failure("E: invalid length or counter")
        if (!persist(original)) throw Failure("GAP backup failed")
        try {
            // Prove the round trip on this firmware before committing any paper.
            verify(TEST)
            verify(original)
            verify(TEST)
            session.print(test.commands().toByteArray(Charsets.US_ASCII))
        } catch (error: Exception) {
            val recovery = runCatching { restore() }.getOrNull()
            val detail = (error as? Failure)?.details ?: (test.name + ": ?")
            throw Failure(detail + ", GAP $original → " + (recovery ?: "?"), error)
        }
        return PrinterReadout(RollDiagnostic.readings.map { it to values.getValue(it) }, null)
    }

    fun restore(): Int {
        if (savedOriginal() != null) throw Failure("Permanent undo requires confirmation")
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

    /** Generated only for this printer's successful E run. Never inferred from a previous log. */
    class Approval private constructor(val address: String, val original: Int, val count: Long) {
        companion object {
            fun assess(address: String, test: RollDiagnostic, aligned: Boolean,
                before: PrinterReadout, after: PrinterReadout): Approval? {
                if (test != RollDiagnostic.E || !aligned || before.missing != null || after.missing != null) return null
                val start = before.values.toMap()
                val end = after.values.toMap()
                val original = start[threshold]?.toIntOrNull() ?: return null
                val from = marker(start) ?: return null
                val to = marker(end) ?: return null
                if (original !in 30 until TEST || end[threshold] != TEST.toString() || to - from != 10L) return null
                if (listOf(start, end).any { it["media.sense_mode"] != "gap" || it["zpl.label_length"] != "1218" }) return null
                return Approval(address, original, to)
            }
        }
    }

    /** The operator explicitly confirmed the save. Keep an undo record even on an ambiguous write. */
    fun save(approval: Approval) {
        if (approval.address != address || backup() != approval.original || savedOriginal() != null)
            throw Failure("Expired GAP approval")
        val current = read(required.keys.toList() + listOf(threshold, "zpl.label_length", counter))
        if (current[threshold] != TEST.toString() || current["zpl.label_length"] != "1218" ||
            marker(current) != approval.count) throw Failure("GAP or counter changed")
        if (!persistUndo(approval.original)) throw Failure("GAP undo backup failed")
        saveAndReadBack(TEST)
        check(persist(null))
    }

    fun undo(): Int {
        val original = savedOriginal() ?: throw Failure("No saved GAP backup")
        if (original !in 30 until TEST) throw Failure("Invalid GAP backup")
        val current = read(required.keys.toList() + threshold)[threshold]?.toIntOrNull()
        if (current != TEST && current != original) throw Failure("Unexpected GAP: $current")
        if (!persist(original)) throw Failure("GAP backup failed")
        verify(original)
        saveAndReadBack(original)
        check(persistUndo(null))
        check(persist(null))
        return original
    }

    private fun saveAndReadBack(expected: Int) {
        // CPCL for Link-OS §9.8. Never retry this write. A power cycle is still needed to prove persistence.
        session.print("! U1 SETVAR \"zpl.save\" \"\"\r\n".toByteArray(Charsets.US_ASCII))
        val result = read(required.keys.toList() + threshold)
        if (result[threshold] != expected.toString()) throw Failure("GAP save unconfirmed")
    }

    companion object {
        const val TEST = 90
        private const val threshold = "sensor.gap.thold"
        private const val counter = "odometer.media_marker_count"
        private fun marker(values: Map<String, String>) = values[counter]?.toLongOrNull()?.takeIf { it in 0L..4294967295L }
        private val required = mapOf("appl.name" to "V68.20.15", "media.type" to "label", "media.sense_mode" to "gap")
    }
}
