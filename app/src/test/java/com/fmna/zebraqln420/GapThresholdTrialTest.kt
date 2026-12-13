package com.fmna.zebraqln420

import org.junit.Assert.*
import org.junit.Test

class GapThresholdTrialTest {
    private val session = PrinterConnectionSession()
    private val settings = mutableMapOf(
        "appl.name" to "V68.20.15", "media.type" to "label", "media.sense_mode" to "gap",
        "sensor.gap.thold" to "50", "sensor.gap.cur" to "148", "zpl.label_length" to "1218"
    )
    private val backups = mutableMapOf<String, Int>()
    private val events = mutableListOf<String>()
    private var ignore: Int? = null
    private var dropReply = false
    private var paperJam = false
    private var diskFull = false

    private inner class Socket : PrinterConnectionSession.Connection {
        override var isConnected = false
        private var key = ""
        override fun connect() { isConnected = true }
        override fun close() { isConnected = false }

        override fun write(bytes: ByteArray) {
            check(isConnected)
            val command = String(bytes, Charsets.US_ASCII)
            when {
                command.startsWith("! U1 getvar ") -> key = command.split('"')[1]
                command.startsWith("! U1 GAP-SENSE ") -> {
                    val value = command.removePrefix("! U1 GAP-SENSE ").removeSuffix("\r\n").toInt()
                    events.add("set $value")
                    if (value != ignore) settings["sensor.gap.thold"] = value.toString()
                }
                command == RollDiagnostic.D.commands() -> {
                    events.add("print")
                    if (paperJam) error("partial write")
                }
                else -> fail("Unexpected write")
            }
        }

        override fun readSgdValue(timeoutSeconds: Long): String {
            if (key == "sensor.gap.thold") {
                if (dropReply && settings[key] == "90") error("timeout")
                events.add("read " + settings[key])
            }
            return "\"" + (settings[key] ?: "0") + "\""
        }
    }

    private fun trial(address: String = "A") = GapThresholdTrial(session, address, { Socket() }, { backups[address] }) {
        events.add("backup $it")
        if (!diskFull) {
            if (it == null) backups.remove(address) else backups[address] = it
        }
        !diskFull
    }

    @Test fun provesRoundTripBeforePrintingThenRestoresExactOriginalOnSamePrinter() {
        settings["sensor.gap.thold"] = "55"
        val before = trial().start()
        assertEquals("55", before.values.toMap()["sensor.gap.thold"])
        assertEquals(listOf("read 55", "backup 55", "set 90", "read 90", "set 55", "read 55",
            "set 90", "read 90", "print"), events)
        assertThrows(GapThresholdTrial.Failure::class.java) { trial().start() }
        assertThrows(GapThresholdTrial.Failure::class.java) { trial("B").restore() }
        assertEquals(55, backups["A"])
        assertEquals(55, trial().restore())
        assertEquals(listOf("read 90", "set 55", "read 55", "backup null"), events.takeLast(4))
        assertTrue(backups.isEmpty())
    }

    @Test fun badPreconditionsCannotChangeSettingsOrPrint() {
        for ((key, value) in listOf("media.type" to "journal", "media.sense_mode" to "bar",
            "appl.name" to "other", "sensor.gap.cur" to "87", "sensor.gap.thold" to "?",
            "sensor.gap.thold" to "90", "sensor.gap.thold" to "29")) {
            val original = settings.put(key, value)!!
            assertThrows(GapThresholdTrial.Failure::class.java) { trial().start() }
            settings[key] = original
        }
        diskFull = true
        assertThrows(GapThresholdTrial.Failure::class.java) { trial().start() }
        assertTrue(events.none { it.startsWith("set ") || it == "print" })
    }

    @Test fun ignoredCommandDoesNotPrintOrClaimSuccess() {
        ignore = 90
        val failure = assertThrows(GapThresholdTrial.Failure::class.java) { trial().start() }
        assertTrue(failure.details.contains("90 → 50"))
        assertTrue(backups.isEmpty())
        assertFalse(events.contains("print"))
    }

    @Test fun failedRollbackBeforePrintPreservesBackupForRecovery() {
        ignore = 50
        assertThrows(GapThresholdTrial.Failure::class.java) { trial().start() }
        assertFalse(events.contains("print"))
        assertEquals(50, backups["A"])
        ignore = null
        assertEquals(50, trial().restore())
    }

    @Test fun noReplyOrUnrelatedChangeCannotEraseBackupOrOverwriteOtherValue() {
        dropReply = true
        assertThrows(GapThresholdTrial.Failure::class.java) { trial().start() }
        dropReply = false
        settings["sensor.gap.thold"] = "66"
        assertThrows(GapThresholdTrial.Failure::class.java) { trial().restore() }
        assertEquals(50, backups["A"])
        assertEquals("66", settings["sensor.gap.thold"])
        assertFalse(events.contains("print"))
        settings["sensor.gap.thold"] = "50"
        assertEquals(50, trial().restore())
        assertTrue(backups.isEmpty())
    }

    @Test fun partialPrintIsNeverReplayedAndTriggersVerifiedRecovery() {
        paperJam = true
        assertThrows(GapThresholdTrial.Failure::class.java) { trial().start() }
        assertEquals(1, events.count { it == "print" })
        assertEquals("50", settings["sensor.gap.thold"])
        assertTrue(backups.isEmpty())
    }
}
