package com.fmna.zebraqln420

import java.util.UUID

internal object UpdateDownloadRequest {
    fun manifestUrl(source: UpdateSource = UpdateSource.PRODUCTION): String = source.manifestUrl + "?check=" + UUID.randomUUID()

    fun <T> download(
        versionCode: Long,
        sha256: String,
        checkCancelled: () -> Unit = {},
        source: UpdateSource = UpdateSource.PRODUCTION,
        fetch: (String) -> T
    ): T {
        require(versionCode > 0) { "Update version must be positive" }
        val normalizedHash = UpdateArtifactValidation.normalizeSha256(sha256)
        val url = source.apkUrl(versionCode) + "?v=$versionCode&sha256=$normalizedHash"
        checkCancelled()
        return try {
            fetch(url)
        } catch (_: UpdateArtifactValidation.ChecksumMismatchException) {
            // One fresh request can recover a stale intermediary cache; other failures are final.
            checkCancelled()
            fetch(url + "&retry=" + UUID.randomUUID())
        }
    }
}
