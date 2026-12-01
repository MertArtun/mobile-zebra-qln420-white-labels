package com.fmna.zebraqln420

import java.util.UUID

internal object UpdateDownloadRequest {
    fun manifestUrl(): String = AppUpdater.MANIFEST_URL + "?check=" + UUID.randomUUID()

    fun <T> download(
        versionCode: Long,
        sha256: String,
        checkCancelled: () -> Unit = {},
        fetch: (String) -> T
    ): T {
        require(versionCode > 0) { "Update version must be positive" }
        val normalizedHash = UpdateArtifactValidation.normalizeSha256(sha256)
        val url = AppUpdater.APK_URL + "?v=$versionCode&sha256=$normalizedHash"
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
