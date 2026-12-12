package com.fmna.zebraqln420

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** Write-only device credentials stay on the phone. A repeated upload returns the same receipt. */
internal object RollReports {
    private const val ENDPOINT = "https://zebra-roll-raporlar-420.halitmert.chatgpt.site/api/send"

    class PairingRequired : IOException()

    fun send(report: String, device: String, code: String?): String {
        require(report.isNotBlank() && report.length <= DiagnosticLog.MAX_CHARS)
        val data = report.toByteArray(Charsets.UTF_8)
        val connection = URL(ENDPOINT).openConnection() as HttpsURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 10_000
            connection.readTimeout = 20_000
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.doOutput = true
            connection.setFixedLengthStreamingMode(data.size)
            connection.setRequestProperty("Content-Type", "text/plain; charset=utf-8")
            connection.setRequestProperty("X-Roll-Device", device)
            if (code != null) connection.setRequestProperty("X-Roll-Code", code)
            connection.outputStream.use { it.write(data) }
            when (connection.responseCode) {
                HttpURLConnection.HTTP_UNAUTHORIZED -> throw PairingRequired()
                HttpURLConnection.HTTP_OK -> return connection.inputStream.use { input ->
                    val receipt = String(input.readBytesLimited(24), Charsets.US_ASCII)
                    check(receipt.matches(Regex("ROLL-[1-9][0-9]{0,18}")))
                    receipt
                }
                else -> throw IOException("Report delivery failed")
            }
        } finally {
            connection.disconnect()
        }
    }
}
