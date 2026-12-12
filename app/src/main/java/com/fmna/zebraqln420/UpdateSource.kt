package com.fmna.zebraqln420

import java.net.HttpURLConnection
import java.net.URL

internal enum class UpdateSource(val manifestUrl: String) {
    PRODUCTION(AppUpdater.MANIFEST_URL),
    ROLL("$ROLL_RELEASES/latest/download/roll-update.json");

    fun apkUrl(version: Long): String = when (this) {
        PRODUCTION -> AppUpdater.APK_URL
        ROLL -> "$ROLL_RELEASES/download/roll-$version/FMNA-Zebra-ROLL.apk"
    }

    internal fun redirectTarget(current: URL, location: String): URL {
        val next = URL(current, location)
        require(this == ROLL && next.protocol == "https" && next.host in ROLL_HOSTS &&
            next.userInfo == null && next.port in setOf(-1, 443)) { "Unexpected update redirect" }
        return next
    }

    fun connect(
        address: String,
        readTimeoutMillis: Int,
        onConnection: (HttpURLConnection) -> Unit = {}
    ): HttpURLConnection {
        var url = URL(address)
        repeat(4) { attempt ->
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = readTimeoutMillis
                instanceFollowRedirects = false
                useCaches = false
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("Accept-Encoding", "identity")
            }
            try {
                onConnection(connection)
                val status = connection.responseCode
                if (status == HttpURLConnection.HTTP_OK) return connection
                check(this == ROLL && status in REDIRECT_CODES && attempt < 3) { "Update server HTTP $status" }
                url = redirectTarget(url, requireNotNull(connection.getHeaderField("Location")))
            } catch (error: Exception) {
                connection.disconnect()
                throw error
            }
            connection.disconnect()
        }
        error("Too many update redirects")
    }
}

private const val ROLL_RELEASES = "https://github.com/MertArtun/mobile-zebra-qln420-white-labels/releases"
private val ROLL_HOSTS = setOf("github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com")
private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
