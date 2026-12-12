package com.fmna.zebraqln420

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrinterDiagnosticsTest {
    @Test fun numberedRasterExercisesBothFieldsOfAFullSizeShippingLabel() {
        val settings = PrinterSettings(media = MediaTracking.GAP, calibratedLengthDots = 1246)
        val zpl = settings.printCommands(PrinterDiagnostics.rasterLabel(settings, 10))
        assertEquals(2, zpl.split("^GFA").size - 1)
        assertTrue(zpl.contains("^LL1246"))
        assertTrue(zpl.contains("^FDTEST 10^FS"))
        assertTrue(zpl.contains("^PQ1"))
    }

    @Test fun missingBaselineIsNotReportedAsAValidDifference() {
        val before = PrinterReadout(emptyList(), "marker")
        val after = PrinterReadout(listOf("marker" to "99"), null)
        assertEquals(listOf("marker: 99", "no reply before: marker"), PrinterDiagnostics.counterChanges(before, after))
    }

    @Test fun counterChangesShowHowManyGapsTheSensorFound() {
        val before = PrinterReadout(listOf("odometer.media_marker_count" to "120", "odometer.label_dot_length" to "1218"), null)
        val after = PrinterReadout(listOf("odometer.media_marker_count" to "122", "odometer.label_dot_length" to "1246"), null)

        assertEquals(listOf("odometer.media_marker_count: 120 → 122 (+2)", "odometer.label_dot_length: 1218 → 1246 (+28)"),
            PrinterDiagnostics.counterChanges(before, after))
    }

    @Test fun unknownOrMissingCountersAreShownAsTheyAre() {
        val before = PrinterReadout(listOf("odometer.media_marker_count" to "?"), null)
        val after = PrinterReadout(listOf("odometer.media_marker_count" to "?"), "odometer.label_dot_length")

        assertEquals(listOf("odometer.media_marker_count: ? → ?", "no reply: odometer.label_dot_length"),
            PrinterDiagnostics.counterChanges(before, after))
    }

    @Test fun logKeepsEntriesInOrderAndDropsTheOldestTextPastTheLimit() {
        var stored = ""
        val log = DiagnosticLog({ stored }, { stored = it })
        log.append("first", listOf("a"))
        log.append("second")
        assertEquals("— first\n  a\n— second\n", log.text())

        log.append("big", listOf("x".repeat(DiagnosticLog.MAX_CHARS)))
        assertEquals(DiagnosticLog.MAX_CHARS, log.text().length)
        assertTrue(log.text().endsWith("x\n"))

        log.clear()
        assertEquals("", log.text())
    }
}
