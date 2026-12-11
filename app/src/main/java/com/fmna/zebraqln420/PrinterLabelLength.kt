package com.fmna.zebraqln420

import java.io.EOFException
import java.io.IOException
import java.io.InputStream

internal class PrinterLabelLengthMismatch(val expectedDots: Int, val actualDots: Int) :
    IOException("Zebra label length is $actualDots dots; expected $expectedDots dots")

/** One bounded SGD value, not a printable label or a printer configuration dump. */
internal object PrinterLabelLength {
    const val QUERY = "! U1 getvar \"zpl.label_length\"\r\n"
    const val SAVE = "^XA\r\n^JUS\r\n^XZ\r\n"

    fun verify(response: String, expectedDots: Int) {
        val actual = parse(response)
        if (actual != expectedDots) throw PrinterLabelLengthMismatch(expectedDots, actual)
    }

    fun parse(response: String): Int {
        val match = Regex("\"([0-9]+)\"|([0-9]+)").matchEntire(response.trim())
        return match?.let { it.groupValues[1].ifEmpty { it.groupValues[2] }.toIntOrNull() }
            ?: throw IOException("Zebra did not return a valid label length")
    }

    /** The socket watchdog provides the time limit; this bounds memory and accepts CR/LF framing. */
    fun readValue(input: InputStream): String {
        val value = StringBuilder()
        var quoted = false
        repeat(256) {
            val next = input.read()
            if (next < 0) throw EOFException("Zebra label-length response was incomplete")
            val char = next.toChar()
            if (value.isEmpty()) {
                if (char == '\r' || char == '\n' || char == ' ' || char == '\t') return@repeat
                quoted = char == '"'
            } else {
                if (quoted && char == '"') return value.append(char).toString()
                if (!quoted && (char == '\r' || char == '\n')) return value.toString()
                if (char == '\r' || char == '\n') throw IOException("Invalid quoted SGD response")
            }
            if (next !in 32..126) throw IOException("Invalid SGD response byte")
            value.append(char)
        }
        throw IOException("Zebra label-length response was too long")
    }
}
