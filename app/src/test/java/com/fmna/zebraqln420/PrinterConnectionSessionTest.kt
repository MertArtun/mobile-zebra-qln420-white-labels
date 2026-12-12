package com.fmna.zebraqln420

import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class PrinterConnectionSessionTest {
    @Test fun consecutiveLabelsUseTheExistingConnectionAndPreservePayloadOrder() {
        val session = PrinterConnectionSession()
        val connection = FakeConnection()
        var creations = 0
        val factory = { creations++; connection }

        session.printTo("AA:01", "first".toByteArray(), factory)
        session.printTo("aa:01", "second".toByteArray(), factory)
        session.print("third".toByteArray())

        assertEquals(1, creations)
        assertEquals(1, connection.connects)
        assertEquals(0, connection.closes)
        assertEquals(listOf("first", "second", "third"), connection.writes)
        assertEquals("AA:01", session.connectedAddress)
    }

    @Test fun firstLabelAfterManualConnectionDoesNotConnectAgain() {
        val session = PrinterConnectionSession()
        val connection = FakeConnection()
        session.connect("AA:01", forceFresh = true) { connection }
        session.printTo("AA:01", "label".toByteArray()) { error("Unexpected reconnect") }

        assertEquals(1, connection.connects)
        assertEquals(listOf("label"), connection.writes)
    }

    @Test fun changingTargetClosesThePreviousPrinterBeforeOpeningTheNewOne() {
        val session = PrinterConnectionSession()
        val first = FakeConnection()
        val second = FakeConnection()
        session.printTo("AA:01", "first".toByteArray()) { first }
        session.printTo("AA:02", "second".toByteArray()) {
            assertFalse(first.isConnected)
            assertEquals(1, first.closes)
            second
        }

        assertEquals(listOf("first"), first.writes)
        assertEquals(listOf("second"), second.writes)
        assertEquals("AA:02", session.connectedAddress)
    }

    @Test fun aKnownClosedConnectionIsReplacedBeforeWriting() {
        val session = PrinterConnectionSession()
        val first = FakeConnection()
        val second = FakeConnection()
        session.connect("AA:01") { first }
        first.isConnected = false
        session.printTo("AA:01", "label".toByteArray()) { second }

        assertEquals(1, first.closes)
        assertTrue(first.writes.isEmpty())
        assertEquals(listOf("label"), second.writes)
    }

    @Test fun explicitConnectReplacesEvenAnApparentlyLiveConnection() {
        val session = PrinterConnectionSession()
        val first = FakeConnection()
        val second = FakeConnection()
        session.connect("AA:01") { first }
        session.connect("AA:01", forceFresh = true) { second }

        assertEquals(1, first.closes)
        assertEquals(1, second.connects)
        assertTrue(second.isConnected)
    }

    @Test fun aPartialWriteIsNeverReplayedAndTheNextUserJobOpensAFreshConnection() {
        val session = PrinterConnectionSession()
        val broken = FakeConnection().apply { writeError = IOException("Lost after sending bytes") }
        var creations = 0
        val result = runCatching {
            session.printTo("AA:01", "possibly printed".toByteArray()) { creations++; broken }
        }

        assertEquals(1, creations)
        assertEquals(listOf("possibly printed"), broken.writes)
        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertTrue(result.exceptionOrNull()?.cause is IOException)
        assertEquals(1, broken.closes)
        assertNull(session.connectedAddress)

        val next = FakeConnection()
        session.printTo("AA:01", "next user job".toByteArray()) { next }
        assertEquals(listOf("next user job"), next.writes)
    }

    @Test fun aFailedConnectClosesItsSocketWithoutWritingOrRetrying() {
        val session = PrinterConnectionSession()
        val connection = FakeConnection().apply { connectError = IOException("Printer off") }
        var creations = 0
        val result = runCatching {
            session.printTo("AA:01", "label".toByteArray()) { creations++; connection }
        }

        assertTrue(result.exceptionOrNull() is IOException)
        assertEquals(1, creations)
        assertEquals(1, connection.connects)
        assertEquals(1, connection.closes)
        assertTrue(connection.writes.isEmpty())
        assertNull(session.connectedAddress)
    }

    @Test fun shutdownClosesAConnectingSocketAndDoesNotPublishOrWriteAfterConnectReturns() {
        val session = PrinterConnectionSession()
        val enteredConnect = CountDownLatch(1)
        val finishConnect = CountDownLatch(1)
        val connection = FakeConnection().apply {
            onConnect = {
                enteredConnect.countDown()
                check(finishConnect.await(3, TimeUnit.SECONDS))
            }
        }
        val executor = Executors.newSingleThreadExecutor()
        try {
            val job = executor.submit<Boolean> {
                runCatching { session.printTo("AA:01", "label".toByteArray()) { connection } }.isFailure
            }
            assertTrue(enteredConnect.await(3, TimeUnit.SECONDS))
            session.shutdown()
            assertEquals(1, connection.closes)
            finishConnect.countDown()
            assertTrue(job.get(3, TimeUnit.SECONDS))
            assertFalse(connection.isConnected)
            assertTrue(connection.writes.isEmpty())
            assertNull(session.connectedAddress)
            assertTrue(runCatching { session.connect("AA:01") { fail("Created after shutdown"); connection } }.isFailure)
        } finally {
            finishConnect.countDown()
            executor.shutdownNow()
        }
    }

    @Test fun shutdownDuringSocketCreationClosesTheUnpublishedSocket() {
        val session = PrinterConnectionSession()
        val connection = FakeConnection()
        val result = runCatching {
            session.printTo("AA:01", "label".toByteArray()) {
                session.shutdown()
                connection
            }
        }

        assertTrue(result.isFailure)
        assertEquals(0, connection.connects)
        assertEquals(1, connection.closes)
        assertTrue(connection.writes.isEmpty())
        assertNull(session.connectedAddress)
    }

    @Test fun applyingSettingsReconnectsThenVerifiesLengthBeforeSavingOnTheSelectedPrinter() {
        val session = PrinterConnectionSession()
        val old = FakeConnection()
        session.connect("AA:01") { old }
        val selected = FakeConnection().apply { response = "\"1246\"" }
        val settings = PrinterSettings(media = MediaTracking.GAP, calibratedLengthDots = 1246)

        session.configureTo("AA:02", settings) { selected }

        assertEquals(1, old.closes)
        assertTrue(old.writes.isEmpty())
        assertEquals(listOf(settings.configurationZpl(), PrinterLabelLength.QUERY, PrinterLabelLength.SAVE), selected.writes)
        assertEquals(1, selected.reads)
        assertEquals(2, selected.writesAtRead)
        assertEquals("AA:02", session.connectedAddress)
    }

    @Test fun explicitApplyUsesAFreshConnectionEvenForTheSameAddress() {
        val session = PrinterConnectionSession()
        val old = FakeConnection().apply { response = "\"212\"" }
        session.connect("AA:01") { old }
        val fresh = FakeConnection()
        session.configureTo("AA:01", PrinterSettings()) { fresh }
        assertEquals(1, old.closes)
        assertEquals(0, old.reads)
        assertEquals(1, fresh.connects)
        assertEquals(1, fresh.reads)
    }

    @Test fun wrongMeasuredLengthIsNotSavedOrRetried() {
        val session = PrinterConnectionSession()
        val connection = FakeConnection().apply { response = "\"212\"" }
        var creations = 0
        val settings = PrinterSettings(media = MediaTracking.GAP)
        val result = runCatching { session.configureTo("AA:01", settings) { creations++; connection } }

        assertTrue(result.exceptionOrNull() is PrinterLabelLengthMismatch)
        assertEquals(1, creations)
        assertEquals(listOf(settings.configurationZpl(), PrinterLabelLength.QUERY), connection.writes)
        assertEquals(1, connection.closes)
        assertNull(session.connectedAddress)
    }

    @Test fun missingReplyClosesTheSocketWithoutSavingOrSendingATestLabel() {
        val session = PrinterConnectionSession()
        val connection = FakeConnection().apply { readError = IOException("Read timed out") }
        val settings = PrinterSettings()
        val result = runCatching { session.configureTo("AA:01", settings) { connection } }
        assertTrue(result.isFailure)
        assertEquals(listOf(settings.configurationZpl(), PrinterLabelLength.QUERY), connection.writes)
        assertEquals(1, connection.reads)
        assertEquals(1, connection.closes)
        assertNull(session.connectedAddress)
    }

    @Test fun tearOffIsAppliedToTheSelectedPrinterAndSavedOnlyAfterReadingItsMode() {
        val session = PrinterConnectionSession()
        val previous = FakeConnection()
        session.connect("AA:01") { previous }
        val selected = FakeConnection().apply { response = "\"tear off\"" }

        session.enableTearOffTo("AA:02") { selected }

        assertEquals(1, previous.closes)
        assertTrue(previous.writes.isEmpty())
        assertEquals(listOf("^XA\r\n^MMT\r\n^XZ\r\n",
            "! U1 getvar \"ezpl.print_mode\"\r\n", "^XA\r\n^JUS\r\n^XZ\r\n"), selected.writes)
        assertEquals(1, selected.reads)
        assertEquals(2, selected.writesAtRead)
        assertEquals("AA:02", session.connectedAddress)
    }

    @Test fun staleModeReplyCannotConfirmTheNewModeAndARejectedModeIsNotSavedOrRetried() {
        val session = PrinterConnectionSession()
        val stale = FakeConnection().apply { response = "\"tear off\"" }
        session.connect("AA:01") { stale }
        val fresh = FakeConnection().apply { response = "\"cutter\"" }
        var creations = 0

        val result = runCatching { session.enableTearOffTo("AA:01") { creations++; fresh } }

        assertTrue(result.exceptionOrNull() is PrinterPrintModeMismatch)
        assertEquals(1, creations)
        assertEquals(1, stale.closes)
        assertEquals(0, stale.reads)
        assertEquals(listOf(PrinterPrintMode.TEAR_OFF, PrinterPrintMode.QUERY), fresh.writes)
        assertEquals(1, fresh.closes)
        assertNull(session.connectedAddress)
    }

    @Test fun anUnsupportedModeQueryOrTimeoutCannotSaveSettingsOrSendALabel() {
        for (failure in listOf(null, IOException("Read timed out"))) {
            val session = PrinterConnectionSession()
            val connection = FakeConnection().apply { response = "\"?\""; readError = failure }
            val result = runCatching { session.enableTearOffTo("AA:01") { connection } }

            assertTrue(result.exceptionOrNull() is IOException)
            assertEquals(listOf(PrinterPrintMode.TEAR_OFF, PrinterPrintMode.QUERY), connection.writes)
            assertEquals(1, connection.reads)
            assertEquals(1, connection.closes)
            assertNull(session.connectedAddress)
        }
    }

    @Test fun aFailedModeWriteIsNotQueriedSavedOrReplayed() {
        val session = PrinterConnectionSession()
        val connection = FakeConnection().apply { writeError = IOException("Partial write") }
        var creations = 0
        val result = runCatching { session.enableTearOffTo("AA:01") { creations++; connection } }

        assertTrue(result.isFailure)
        assertEquals(1, creations)
        assertEquals(listOf(PrinterPrintMode.TEAR_OFF), connection.writes)
        assertEquals(0, connection.reads)
        assertNull(session.connectedAddress)
    }

    @Test fun aFailedSaveDoesNotReportSuccessOrRetryEvenAfterModeWasVerified() {
        val session = PrinterConnectionSession()
        val connection = FakeConnection().apply {
            response = "\"tear off\""
            onWrite = { if (it.contains("^JUS")) throw IOException("Save send failed") }
        }
        val result = runCatching { session.enableTearOffTo("AA:01") { connection } }

        assertTrue(result.isFailure)
        assertEquals(3, connection.writes.size)
        assertEquals(1, connection.reads)
        assertNull(session.connectedAddress)
    }

    @Test fun shutdownWhileReadingTheModeCannotSaveOrConfirmThePrinter() {
        val session = PrinterConnectionSession()
        val connection = FakeConnection().apply {
            response = "\"tear off\""
            onRead = { session.shutdown() }
        }
        val result = runCatching { session.enableTearOffTo("AA:01") { connection } }

        assertTrue(result.isFailure)
        assertEquals(listOf(PrinterPrintMode.TEAR_OFF, PrinterPrintMode.QUERY), connection.writes)
        assertNull(session.connectedAddress)
    }

    @Test fun calibrationReadsTheStoredLengthMeasuresAndSavesAPlausibleNewLengthOnAFreshSocket() {
        val session = PrinterConnectionSession()
        val old = FakeConnection()
        session.connect("AA:01") { old }
        val fresh = FakeConnection().apply { responses.addAll(listOf("\"1218\"", "\"1218\"", "\"1246\"")) }
        val settings = PrinterSettings(media = MediaTracking.GAP)
        val pauses = mutableListOf<Long>()

        val result = session.calibrateTo("AA:01", settings, { fresh }) { pauses.add(it) }

        assertEquals(PrinterCalibrationResult(1218, 1246), result)
        assertTrue(result.changed)
        assertEquals(1, old.closes)
        assertEquals(listOf(PrinterLabelLength.QUERY, settings.calibrationCommands(), PrinterLabelLength.QUERY,
            PrinterLabelLength.QUERY, PrinterLabelLength.SAVE), fresh.writes)
        assertEquals(listOf(8L, PrinterCalibration.READ_SECONDS, PrinterCalibration.READ_SECONDS), fresh.readTimeouts)
        assertEquals(2, pauses.size)
        assertEquals("AA:01", session.connectedAddress)
    }

    @Test fun aMeasurementShorterThanTheArtworkIsNeverSavedAndTheSocketIsClosed() {
        for (tooShort in listOf(212, 1217)) {
            val session = PrinterConnectionSession()
            val connection = FakeConnection().apply { responses.addAll(listOf("\"1218\"", "\"$tooShort\"")) }
            val settings = PrinterSettings(media = MediaTracking.GAP)

            val error = runCatching { session.calibrateTo("AA:01", settings, { connection }) {} }.exceptionOrNull()

            assertTrue(error is PrinterCalibrationRejected)
            error as PrinterCalibrationRejected
            assertEquals(1218, error.beforeDots)
            assertEquals(tooShort, error.measuredDots)
            assertFalse(connection.writes.contains(PrinterLabelLength.SAVE))
            assertEquals(1, connection.closes)
            assertNull(session.connectedAddress)
        }
    }

    @Test fun anUnchangedLengthIsNotConfirmedOrSavedAfterAllPolls() {
        val session = PrinterConnectionSession()
        val connection = FakeConnection().apply { response = "\"1230\"" }
        val settings = PrinterSettings(media = MediaTracking.MARK)
        var pauses = 0
        val result = runCatching { session.calibrateTo("AA:01", settings, { connection }) { pauses++ } }

        assertEquals(1230, (result.exceptionOrNull() as PrinterCalibrationUnconfirmed).measuredDots)
        assertEquals(PrinterCalibration.POLLS, pauses)
        assertEquals(1 + PrinterCalibration.POLLS, connection.reads)
        assertFalse(connection.writes.contains(PrinterLabelLength.SAVE))
        assertEquals(1, connection.writes.count { it == settings.calibrationCommands() })
        assertNull(session.connectedAddress)
    }

    @Test fun calibrationWithoutAReplyIsNotSavedOrRetried() {
        val session = PrinterConnectionSession()
        val connection = FakeConnection().apply { readError = IOException("Read timed out") }
        var creations = 0
        val result = runCatching {
            session.calibrateTo("AA:01", PrinterSettings(media = MediaTracking.GAP), { creations++; connection }) {}
        }

        assertTrue(result.isFailure)
        assertEquals(1, creations)
        assertEquals(listOf(PrinterLabelLength.QUERY), connection.writes)
        assertNull(session.connectedAddress)
    }

    @Test fun aReadFailureAfterCalibrationStartsDoesNotSaveOrReplayCalibration() {
        val session = PrinterConnectionSession()
        val connection = FakeConnection().apply { onRead = { if (reads == 2) throw IOException("Read timed out") } }
        val settings = PrinterSettings(media = MediaTracking.GAP)

        val result = runCatching { session.calibrateTo("AA:01", settings, { connection }) {} }

        assertTrue(result.exceptionOrNull() is IOException)
        assertEquals(listOf(PrinterLabelLength.QUERY, settings.calibrationCommands(), PrinterLabelLength.QUERY), connection.writes)
        assertEquals(1, connection.connects)
        assertEquals(1, connection.closes)
        assertNull(session.connectedAddress)
    }

    @Test fun calibrationRefusesMediaWithoutASensorBeforeConnecting() {
        val session = PrinterConnectionSession()
        for (media in listOf(MediaTracking.PRINTER_DEFAULT, MediaTracking.CONTINUOUS)) {
            val result = runCatching { session.calibrateTo("AA:01", PrinterSettings(media = media), { fail("Connected"); FakeConnection() }) {} }
            assertTrue(result.exceptionOrNull() is IllegalArgumentException)
        }
    }

    @Test fun readingSettingsOnlyQueriesAndStopsAtTheFirstMissingReply() {
        val session = PrinterConnectionSession()
        val connection = FakeConnection().apply {
            responses.addAll(listOf("\"V68.20.15Z\"", "\"gap/notch\""))
            onRead = { if (reads == 3) readError = IOException("Read timed out") }
        }
        val names = listOf("appl.name", "ezpl.media_type", "zpl.label_length", "media.printmode")

        val readout = session.readSettingsFrom("AA:01", names) { connection }

        assertEquals(listOf("appl.name" to "V68.20.15Z", "ezpl.media_type" to "gap/notch"), readout.values)
        assertEquals("zpl.label_length", readout.missing)
        assertEquals(names.take(3).map(PrinterReadback::query), connection.writes)
        assertFalse(connection.writes.any { it.contains("setvar") || it.contains("^JUS") || it.contains("~JC") })
        assertEquals(1, connection.closes)
        assertNull(session.connectedAddress)
    }

    @Test fun aCompleteReadoutKeepsTheConnectionForTheNextJob() {
        val session = PrinterConnectionSession()
        val connection = FakeConnection().apply { response = "\"?\"" }
        val readout = session.readSettingsFrom("AA:01", PrinterReadback.NAMES) { connection }

        assertNull(readout.missing)
        assertEquals(PrinterReadback.NAMES.size, readout.values.size)
        assertTrue(readout.values.all { it.second == "?" })
        assertEquals("AA:01", session.connectedAddress)
    }

    private class FakeConnection : PrinterConnectionSession.Connection {
        @Volatile override var isConnected = false
        var connects = 0
        var closes = 0
        val writes = mutableListOf<String>()
        var connectError: Exception? = null
        var writeError: Exception? = null
        var onConnect: (() -> Unit)? = null
        var onWrite: ((String) -> Unit)? = null
        var onRead: (() -> Unit)? = null
        var response = "\"1218\""
        val responses = ArrayDeque<String>()
        var readError: Exception? = null
        var reads = 0
        var writesAtRead = 0
        val readTimeouts = mutableListOf<Long>()

        override fun connect() {
            connects++
            onConnect?.invoke()
            connectError?.let { throw it }
            isConnected = true
        }

        override fun write(bytes: ByteArray) {
            check(isConnected)
            writes.add(bytes.toString(Charsets.UTF_8))
            onWrite?.invoke(bytes.toString(Charsets.UTF_8))
            writeError?.let { throw it }
        }

        override fun close() {
            closes++
            isConnected = false
        }

        override fun readSgdValue(timeoutSeconds: Long): String {
            reads++
            writesAtRead = writes.size
            readTimeouts.add(timeoutSeconds)
            onRead?.invoke()
            readError?.let { throw it }
            return responses.removeFirstOrNull() ?: response
        }
    }
}
