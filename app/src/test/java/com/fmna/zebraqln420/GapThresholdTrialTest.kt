package com.fmna.zebraqln420

import org.junit.Assert.*
import org.junit.Test

class GapThresholdTrialTest {
    private var reconnects = 0
    private val session = PrinterConnectionSession { reconnects++ }
    private val settings = mutableMapOf(
        "appl.name" to "V68.20.15", "media.type" to "label", "media.sense_mode" to "gap",
        "sensor.gap.thold" to "50", "sensor.gap.cur" to "148", "zpl.label_length" to "1218",
        "odometer.media_marker_count" to "8912"
    )
    private val backups = mutableMapOf<String, Int>()
    private val undo = mutableMapOf<String, Int>()
    private var connectFailures = 0
    private var missedReads = 0
    private var saveFailure = false
    private val events = mutableListOf<String>()
    private var ignore: Int? = null
    private var dropReply = false
    private var loseNextThresholdReply = false
    private var paperJam = false
    private var diskFull = false

    private inner class Socket : PrinterConnectionSession.Connection {
        override var isConnected = false
        private var key = ""
        override fun connect() {
            if (connectFailures-- > 0) throw java.io.IOException("socket closed")
            isConnected = true
        }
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
                command == "! U1 SETVAR \"zpl.save\" \"\"\r\n" -> {
                    events.add("save " + settings["sensor.gap.thold"])
                    if (saveFailure) throw java.io.IOException("timeout")
                }
                command == RollDiagnostic.E.commands() -> {
                    events.add("E")
                    if (paperJam) error("partial write")
                    settings["odometer.media_marker_count"] = "8922"
                }
                command == RollDiagnostic.D.commands() -> {
                    events.add("print")
                    if (paperJam) error("partial write")
                }
                else -> fail("Unexpected write")
            }
        }

        override fun readSgdValue(timeoutSeconds: Long): String {
            if (missedReads-- > 0) throw java.io.IOException("no reply")
            if (key == "sensor.gap.thold") {
                if (loseNextThresholdReply && settings[key] == "90") {
                    loseNextThresholdReply = false
                    throw java.io.IOException("socket closed after set")
                }
                if (dropReply && settings[key] == "90") error("timeout")
                events.add("read " + settings[key])
            }
            return "\"" + (settings[key] ?: "0") + "\""
        }
    }

    private fun trial(address: String = "A") = GapThresholdTrial(session, address, { Socket() }, { backups[address] },
        { undo[address] }, { value ->
            if (!diskFull) {
                if (value == null) undo.remove(address) else undo[address] = value
            }
            !diskFull
        }) {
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

    private fun after() = PrinterReadout(RollDiagnostic.readings.map { it to (settings[it] ?: "0") }, null)

    private fun passed() = GapThresholdTrial.Approval.assess(
        "A", RollDiagnostic.E, true, trial().start(RollDiagnostic.E), after())!!

    @Test fun onlyAlignedTenWithCompleteUnchangedReadingsQualify() {
        val before = trial().start(RollDiagnostic.E)
        val end = after()
        fun assess(test: RollDiagnostic = RollDiagnostic.E, aligned: Boolean = true, result: PrinterReadout = end) =
            GapThresholdTrial.Approval.assess("A", test, aligned, before, result)
        assertNotNull(assess())
        assertNull(assess(RollDiagnostic.D))
        assertNull(assess(aligned = false))
        assertNull(assess(result = end.copy(missing = "media.tof")))
        for ((key, value) in listOf("sensor.gap.thold" to "50", "media.sense_mode" to "bar",
            "zpl.label_length" to "800", "odometer.media_marker_count" to "8921",
            "odometer.media_marker_count" to "8923", "odometer.media_marker_count" to "?")) {
            assertNull(assess(result = PrinterReadout((end.values.toMap() + (key to value)).toList(), null)))
        }
        assertEquals(50, trial().restore())
        assertFalse(events.any { it.startsWith("save") })
    }

    @Test fun approvedSaveThenUndoSurvivesRecreationAndUsesActualBackup() {
        settings["sensor.gap.thold"] = "55"
        val approval = passed()
        assertFalse(events.any { it.startsWith("save") })
        trial().save(approval)
        assertEquals(55, undo["A"])
        assertNull(backups["A"])
        assertThrows(GapThresholdTrial.Failure::class.java) { trial("B").undo() }
        assertThrows(GapThresholdTrial.Failure::class.java) { trial().start() }
        assertEquals(55, trial().undo())
        assertEquals(listOf("save 90", "save 55"), events.filter { it.startsWith("save") })
        assertTrue(undo.isEmpty())
        assertTrue(backups.isEmpty())
        assertThrows(GapThresholdTrial.Failure::class.java) { trial().save(approval) }
    }

    @Test fun expiredOrWrongPrinterOrFailedBackupCannotSave() {
        val approval = passed()
        backups["B"] = 50
        assertThrows(GapThresholdTrial.Failure::class.java) { trial("B").save(approval) }
        diskFull = true
        assertThrows(GapThresholdTrial.Failure::class.java) { trial().save(approval) }
        diskFull = false
        settings["odometer.media_marker_count"] = "8923"
        assertThrows(GapThresholdTrial.Failure::class.java) { trial().save(approval) }
        assertFalse(events.any { it.startsWith("save") })
        assertEquals(50, trial().restore())
    }

    @Test fun ambiguousSaveOrUndoKeepsUndoAndDoesNotRetryFlashWrites() {
        val approval = passed()
        saveFailure = true
        assertThrows(IllegalStateException::class.java) { trial().save(approval) }
        assertEquals(50, undo["A"])
        assertThrows(GapThresholdTrial.Failure::class.java) { trial().restore() }
        assertThrows(IllegalStateException::class.java) { trial().undo() }
        assertEquals(50, undo["A"])
        assertEquals(listOf("save 90", "save 50"), events.filter { it.startsWith("save") })
        saveFailure = false
        assertEquals(50, trial().undo())
    }

    @Test fun reconnectsOnceForConnectAndReadWithoutReprinting() {
        connectFailures = 1
        session.connect("A") { Socket() }
        val approval = passed()
        missedReads = 1
        trial().save(approval)
        assertEquals(2, reconnects)
        assertEquals(1, events.count { it == "E" })
        assertEquals(1, events.count { it == "save 90" })
    }

    @Test fun boundedRetryAndInterruptedTenPrintsNeverReplay() {
        connectFailures = 2
        assertThrows(java.io.IOException::class.java) { trial().start(RollDiagnostic.E) }
        assertEquals(1, reconnects)
        paperJam = true
        assertThrows(GapThresholdTrial.Failure::class.java) { trial().start(RollDiagnostic.E) }
        assertEquals(1, events.count { it == "E" })
        assertTrue(backups.isEmpty())
        assertEquals("50", settings["sensor.gap.thold"])
    }

    @Test fun lostThresholdReplyIsCheckedWithoutResendingTheChange() {
        loseNextThresholdReply = true
        passed()
        assertEquals(2, events.count { it == "set 90" })
        assertEquals(1, events.count { it == "E" })
        assertEquals(50, trial().restore())
    }

    @Test fun interruptedUndoBlocksNewJobsUntilConfirmedRecovery() {
        trial().save(passed())
        saveFailure = true
        assertThrows(IllegalStateException::class.java) { trial().undo() }
        assertEquals(50, backups["A"])
        assertEquals(50, undo["A"])
        saveFailure = false
        assertEquals(50, trial().undo())
        assertTrue(undo.isEmpty() && backups.isEmpty())
    }

    @Test fun guidedTrialRechecksBeforeWritingAndDoesNotTrustAnEarlierScreen() {
        settings["device.product_name"] = "QLn420"
        settings["head.latch"] = "open"
        assertThrows(GapThresholdTrial.Failure::class.java) { trial().start(guided = true) }
        settings["head.latch"] = "ok"
        settings["device.product_name"] = "QLn320"
        assertThrows(GapThresholdTrial.Failure::class.java) { trial().start(RollDiagnostic.E, guided = true) }
        assertTrue(events.none { it.startsWith("set ") || it.startsWith("backup ") || it == "print" || it == "E" })
        settings["device.product_name"] = "ZTC QLn420"
        trial().start(guided = true)
        assertEquals(1, events.count { it == "print" })
        assertEquals(50, trial().restore())
    }
}
