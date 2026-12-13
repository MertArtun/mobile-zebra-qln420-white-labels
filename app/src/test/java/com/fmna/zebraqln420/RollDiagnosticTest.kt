package com.fmna.zebraqln420

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RollDiagnosticTest {
    private val runs = listOf(RollDiagnostic.A, RollDiagnostic.B, RollDiagnostic.C, RollDiagnostic.D)

    @Test fun eachComparisonSendsExactlyTwoDistinctSingleCopyFormatsWithoutLengthOrSave() {
        for (test in runs) {
            val payload = test.commands()
            assertEquals(2, payload.split("^XA").size - 1)
            assertEquals(2, payload.split("^XZ").size - 1)
            assertEquals(2, payload.split("^PQ").size - 1)
            for (forbidden in listOf("^LL", "setvar", "^JU", "~JC", "~JG", "~TA", "^PF")) {
                assertFalse(payload.contains(forbidden))
            }
            for ((index, label) in payload.split("^XA").drop(1).withIndex()) {
                val id = "${test.name}${index + 1}"
                assertTrue(label.contains("^FD$id TOP^FS"))
                assertTrue(label.contains("^FD$id END^FS"))
                assertTrue(label.endsWith("^PQ1\r\n^XZ\r\n"))
            }
        }
    }

    @Test fun onlyTheGapChoiceAndIdentifiersChangeBetweenFullSizeRuns() {
        val a = RollDiagnostic.A.commands()
        val b = RollDiagnostic.B.commands()
        assertFalse(a.contains("^MN"))
        assertEquals(a, RollDiagnostic.D.commands().replace("^FDD", "^FDA"))
        assertEquals(2, b.split("^MNY").size - 1)
        assertEquals(a, b.replace("^MNY\r\n", "").replace("^FDB", "^FDA"))
        assertEquals(4, a.split("^GFA").size - 1)
        assertTrue(a.contains("^FO24,1130"))
    }

    @Test fun longTrialSendsTenNumberedFullHeightPatternsInOneJob() {
        val payload = RollDiagnostic.E.commands()
        val formats = payload.split("^XA").drop(1)
        assertEquals(10, formats.size)
        val first = RollDiagnostic.D.commands().split("^XA")[1]
        formats.forEachIndexed { index, format ->
            assertEquals(first.replace("^FDD1 ", "^FDE" + (index + 1) + " "), format)
        }
    }

    @Test fun shortTestReducesArtworkOnlyAndKeepsGapMode() {
        val c = RollDiagnostic.C.commands()
        assertEquals(2, c.split("^MNY").size - 1)
        assertEquals(2, c.split("^GFA,26112,26112,102,").size - 1)
        assertTrue(c.contains("^FO24,168"))
    }

    @Test fun graphCommandIsIsolatedFromReadOnlySensorAndPositionChecks() {
        assertEquals("~JG\r\n", RollDiagnostic.SENSOR_GRAPH.commands())
        assertEquals(listOf("media.tof", "ezpl.tear_off"), RollDiagnostic.position)
        assertTrue(RollDiagnostic.readings.containsAll(PrinterDiagnostics.COUNTERS))
        for (name in RollDiagnostic.readings) {
            assertEquals("! U1 getvar \"$name\"\r\n", PrinterReadback.query(name))
        }
    }

    @Test fun missingAfterReadCannotLookLikeZeroMovement() {
        val marker = PrinterDiagnostics.COUNTERS.first()
        val lines = RollDiagnostic.compare(
            PrinterReadout(listOf(marker to "8907"), null),
            PrinterReadout(emptyList(), marker)
        )
        assertEquals(listOf("no reply: $marker", "$marker: 8907 → ?"), lines)
    }
}
