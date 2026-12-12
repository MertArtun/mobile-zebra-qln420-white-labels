package com.fmna.zebraqln420

import org.junit.Assert.*
import org.junit.Test

class PrinterProfilesTest {
    @Test
    fun missingPrinterUsesDefaultsWithoutReadingStorage() {
        val fixture = Fixture()
        assertEquals(PrinterSettings(), fixture.profiles.get(null))
        assertEquals(PrinterSettings(), fixture.profiles.get("  "))
        assertTrue(fixture.reads.isEmpty())
        assertTrue(fixture.writes.isEmpty())
        assertThrows(IllegalArgumentException::class.java) {
            fixture.profiles.begin(" ", PrinterSettings())
        }
    }

    @Test
    fun pendingSettingsAreImmediatelyVisibleAndIsolatedByPrinterAddress() {
        val fixture = Fixture()
        val originalA = PrinterSettings(darkness = 8)
        val originalB = PrinterSettings(darkness = 19)
        val nextA = originalA.copy(darkness = 12)
        fixture.saved[A] = originalA
        fixture.saved[B] = originalB

        fixture.profiles.begin(A, nextA)

        assertEquals(nextA, fixture.profiles.get(A))
        assertEquals(originalB, fixture.profiles.get(B))
        assertEquals(originalA, fixture.saved[A])
        assertTrue(fixture.writes.isEmpty())
    }

    @Test
    fun addressNormalizationMatchesPendingAndPersistedProfiles() {
        val fixture = Fixture()
        fixture.saved[A] = PrinterSettings(darkness = 4)
        assertEquals(4, fixture.profiles.get("  ${A.lowercase()}  ").darkness)
        assertEquals(listOf(A), fixture.reads)
        val settings = PrinterSettings(darkness = 16)
        val attempt = fixture.profiles.begin(" ${A.lowercase()} ", settings)
        assertEquals(settings, fixture.profiles.get(A))
        fixture.profiles.finish(attempt, true)
        assertEquals(listOf(A to settings), fixture.writes)
        assertEquals(settings, fixture.profiles.get(A.lowercase()))
    }

    @Test
    fun successfulCompletionPersistsTheProfileAndReleasesPendingState() {
        val fixture = Fixture()
        val settings = PrinterSettings(widthDots = 609, heightDots = 1015)
        val attempt = fixture.profiles.begin(A, settings)

        fixture.profiles.finish(attempt, true)

        assertEquals(listOf(A to settings), fixture.writes)
        assertEquals(settings, fixture.profiles.get(A))
        val changedOnDisk = settings.copy(darkness = 3)
        fixture.saved[A] = changedOnDisk
        assertEquals(changedOnDisk, fixture.profiles.get(A))
    }

    @Test
    fun failedCompletionReturnsToPersistedSettingsWithoutWritingTheFailure() {
        val fixture = Fixture()
        val original = PrinterSettings(darkness = 8)
        fixture.saved[A] = original
        val attempt = fixture.profiles.begin(A, original.copy(darkness = 25))

        fixture.profiles.finish(attempt, false)

        assertEquals(original, fixture.profiles.get(A))
        assertTrue(fixture.writes.isEmpty())
    }

    @Test
    fun completingAnEarlierApplyDoesNotEraseALaterPendingApply() {
        val fixture = Fixture()
        val firstSettings = PrinterSettings(darkness = 8)
        val nextSettings = PrinterSettings(darkness = 18)
        val first = fixture.profiles.begin(A, firstSettings)
        val next = fixture.profiles.begin(A, nextSettings)

        fixture.profiles.finish(first, true)

        assertEquals(firstSettings, fixture.saved[A])
        assertEquals(nextSettings, fixture.profiles.get(A))
        fixture.profiles.finish(next, false)
        assertEquals(firstSettings, fixture.profiles.get(A))
        assertEquals(listOf(A to firstSettings), fixture.writes)
    }

    @Test
    fun failedEarlierApplyDoesNotClearLaterApplyOrAnotherPrintersApply() {
        val fixture = Fixture()
        val originalA = PrinterSettings(darkness = 5)
        fixture.saved[A] = originalA
        val first = fixture.profiles.begin(A, PrinterSettings(darkness = 10))
        val nextSettings = PrinterSettings(darkness = 20)
        val next = fixture.profiles.begin(A, nextSettings)
        val settingsB = PrinterSettings(darkness = 15)
        fixture.profiles.begin(B, settingsB)

        fixture.profiles.finish(first, false)

        assertEquals(nextSettings, fixture.profiles.get(A))
        assertEquals(settingsB, fixture.profiles.get(B))
        fixture.profiles.finish(next, true)
        assertEquals(nextSettings, fixture.saved[A])
        assertEquals(settingsB, fixture.profiles.get(B))
    }

    @Test
    fun equalSettingsStillHaveDifferentAttemptIdentities() {
        val fixture = Fixture()
        val settings = PrinterSettings(darkness = 10)
        val first = fixture.profiles.begin(A, settings)
        val next = fixture.profiles.begin(A, settings.copy())
        assertNotSame(first, next)

        fixture.profiles.finish(first, false)

        assertEquals(settings, fixture.profiles.get(A))
        assertTrue(fixture.reads.isEmpty())
        fixture.profiles.finish(next, true)
        assertEquals(settings, fixture.profiles.get(A))
        assertEquals(listOf(A), fixture.reads)
    }

    @Test
    fun aCapturedPrintSnapshotDoesNotChangeWhenSettingsAreAppliedAgain() {
        val fixture = Fixture()
        val firstSettings = PrinterSettings(darkness = 7)
        val first = fixture.profiles.begin(A, firstSettings)
        val snapshot = fixture.profiles.get(A)
        val nextSettings = firstSettings.copy(darkness = 22, labelTopDots = -7)
        val next = fixture.profiles.begin(A, nextSettings)
        fixture.profiles.finish(first, true)
        fixture.profiles.finish(next, true)

        assertEquals(firstSettings, snapshot)
        assertEquals(nextSettings, fixture.profiles.get(A))
        assertNotEquals(snapshot, fixture.profiles.get(A))
    }

    @Test
    fun calibrationUpdatesThePhysicalLengthForExistingArtworkWithoutChangingItsLayout() {
        val fixture = Fixture()
        val artwork = PrinterSettings(darkness = 7)
        fixture.saved[A] = artwork
        val form = artwork.copy(media = MediaTracking.GAP, darkness = 22)
        val label = ZplLabelBuilder.qrLabel("0000", settings = artwork)
        val body = label.substring(label.indexOf("^FO"))

        fixture.profiles.saveCalibration(A, form, 1246)

        val saved = fixture.profiles.get(A)
        val print = fixture.profiles.forPrint(A, artwork).printCommands(label)
        assertEquals(1218, saved.heightDots)
        assertEquals(1246, saved.labelLengthDots)
        assertEquals(7, saved.darkness)
        assertEquals(saved, fixture.profiles.forPrint(A))
        assertEquals(1218, fixture.profiles.forPrint(B).labelLengthDots)
        assertTrue(print.startsWith(form.mediaCommands() + saved.labelLengthCommand()))
        assertTrue(print.contains("^LL1246\r\n"))
        assertFalse(print.contains(artwork.labelLengthCommand()))
        assertEquals(body, print.substring(print.indexOf("^FO")))
    }

    @Test
    fun printRejectsArtworkPreparedForADifferentHeightAfterCalibration() {
        val fixture = Fixture()
        val previous = PrinterSettings(heightDots = 1218)
        val form = PrinterSettings(heightDots = 800, media = MediaTracking.GAP)
        fixture.profiles.saveCalibration(A, form, 816)

        assertThrows(IllegalStateException::class.java) { fixture.profiles.forPrint(A, previous) }
        assertEquals(816, fixture.profiles.forPrint(A, form).labelLengthDots)
    }

    @Test
    fun duplicateCallbacksDoNotWriteOrRollBackACompletedAttemptAgain() {
        val fixture = Fixture()
        val first = fixture.profiles.begin(A, PrinterSettings(darkness = 7))
        fixture.profiles.finish(first, true)
        val nextSettings = PrinterSettings(darkness = 22)
        val next = fixture.profiles.begin(A, nextSettings)
        fixture.profiles.finish(next, true)

        fixture.profiles.finish(first, true)
        fixture.profiles.finish(first, false)

        assertEquals(2, fixture.writes.size)
        assertEquals(nextSettings, fixture.profiles.get(A))
    }

    @Test
    fun anotherRegistryCannotFinishOrPersistAnAttempt() {
        val fixture = Fixture()
        val other = Fixture()
        val attempt = fixture.profiles.begin(A, PrinterSettings(darkness = 7))

        assertThrows(IllegalArgumentException::class.java) { other.profiles.finish(attempt, true) }

        assertTrue(other.writes.isEmpty())
        assertEquals(7, fixture.profiles.get(A).darkness)
        fixture.profiles.finish(attempt, true)
        assertEquals(1, fixture.writes.size)
    }

    private class Fixture {
        val saved = mutableMapOf<String, PrinterSettings>()
        val reads = mutableListOf<String>()
        val writes = mutableListOf<Pair<String, PrinterSettings>>()
        val profiles = PrinterProfiles(
            read = { address ->
                reads.add(address)
                saved[address] ?: PrinterSettings()
            },
            write = { address, settings ->
                writes.add(address to settings)
                saved[address] = settings
            }
        )
    }

    companion object {
        private const val A = "AA:BB:CC:DD:EE:01"
        private const val B = "AA:BB:CC:DD:EE:02"
    }
}
