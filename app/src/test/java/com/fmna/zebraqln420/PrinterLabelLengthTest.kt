package com.fmna.zebraqln420

import java.io.ByteArrayInputStream
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class PrinterLabelLengthTest {
    @Test fun quotedAndLineDelimitedRepliesBothVerifyTheExpectedLength() {
        for (reply in listOf("\"1218\"\r\n", "\r\n\"1218\"\r\n", "1218\r\n", "1218\n")) {
            val response = PrinterLabelLength.readValue(ByteArrayInputStream(reply.toByteArray()))
            PrinterLabelLength.verify(response, 1218)
        }
    }

    @Test fun theReported212DotFailureIsNotTreatedAsAValidSixInchSetting() {
        val error = assertThrows(PrinterLabelLengthMismatch::class.java) {
            PrinterLabelLength.verify("\"212\"", 1218)
        }
        assertEquals(212, error.actualDots)
        assertEquals(1218, error.expectedDots)
    }

    @Test fun invalidUnknownOrOverflowResponsesNeverPassVerification() {
        for (reply in listOf("", "?", "\"?\"", "\"\"", "\"1218", "1218x", "1218.0", "-1",
            "\"1218\"\r\n\"212\"", "99999999999999999999999")) {
            assertThrows("Must reject $reply", IOException::class.java) {
                PrinterLabelLength.verify(reply, 1218)
            }
        }
    }

    @Test fun incompleteAndUnboundedRepliesAreRejected() {
        for (reply in listOf("", "\"1218", "1218", "\"1218\n", "x".repeat(257), "\r\n".repeat(129))) {
            assertThrows(IOException::class.java) {
                PrinterLabelLength.readValue(ByteArrayInputStream(reply.toByteArray()))
            }
        }
    }

    @Test fun trailingLineEndingsDoNotBecomeTheNextValue() {
        val stream = ByteArrayInputStream("\"1218\"\r\n\"812\"\r\n".toByteArray())
        PrinterLabelLength.verify(PrinterLabelLength.readValue(stream), 1218)
        PrinterLabelLength.verify(PrinterLabelLength.readValue(stream), 812)
    }
}
