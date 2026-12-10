package com.fmna.zebraqln420

import java.io.ByteArrayInputStream
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class PrinterPrintModeTest {
    @Test fun tearOffRepliesAreVerifiedThroughTheBluetoothValueReader() {
        for (reply in listOf("\"tear off\"\r\n", "\r\n\"tear off\"\r\n", "tear off\r\n", "TEAR OFF\n")) {
            val response = PrinterLabelLength.readValue(ByteArrayInputStream(reply.toByteArray()))
            PrinterPrintMode.verifyTearOff(response)
        }
    }

    @Test fun cutterAndOtherModesDoNotCountAsSuccess() {
        for (mode in listOf("cutter", "peel off", "rewind", "not tear off", "tear off cutter")) {
            val error = assertThrows(PrinterPrintModeMismatch::class.java) {
                PrinterPrintMode.verifyTearOff("\"$mode\"")
            }
            assertEquals(mode, error.actualMode)
        }
    }

    @Test fun unsupportedMalformedOrMultipleRepliesAreRejected() {
        for (reply in listOf("", "?", "\"?\"", "\"\"", "1218", "\"tear off", "tear off\"",
            "\"tear off\"\r\n\"cutter\"", "\"tear\noff\"", "x".repeat(256))) {
            assertThrows("Must reject $reply", IOException::class.java) {
                PrinterPrintMode.verifyTearOff(reply)
            }
        }
    }
}
