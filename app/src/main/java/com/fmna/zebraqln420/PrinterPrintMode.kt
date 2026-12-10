package com.fmna.zebraqln420

import java.io.IOException

internal class PrinterPrintModeMismatch(val actualMode: String) :
    IOException("Zebra print mode is $actualMode; expected tear off")

/** Explicit one-time configuration, never prepended to ordinary print jobs. */
internal object PrinterPrintMode {
    const val TEAR_OFF = "^XA\r\n^MMT\r\n^XZ\r\n"
    const val QUERY = "! U1 getvar \"ezpl.print_mode\"\r\n"

    fun verifyTearOff(response: String) {
        val match = Regex("\"([A-Za-z][A-Za-z -]{0,39})\"|([A-Za-z][A-Za-z -]{0,39})")
            .matchEntire(response.trim())
            ?: throw IOException("Zebra did not return a supported print-mode value")
        val actual = match.groupValues[1].ifEmpty { match.groupValues[2] }.trim()
        if (!actual.equals("tear off", ignoreCase = true)) throw PrinterPrintModeMismatch(actual)
    }
}
