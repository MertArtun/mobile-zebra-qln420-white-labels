package com.fmna.zebraqln420

import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.Locale

/** Checks both a fresh download and a cached APK before Android receives it. */
internal object UpdateArtifactValidation {
    const val MAX_BYTES = 64L * 1024 * 1024

    class ChecksumMismatchException : IllegalArgumentException("APK checksum does not match")

    data class Identity(val packageName: String, val versionCode: Long, val signers: Set<String>)

    fun requireCompatible(installed: Identity, archive: Identity, expectedVersion: Long) {
        require(expectedVersion > installed.versionCode) { "Update must be newer than the installed app" }
        require(archive.packageName == installed.packageName) { "Unexpected application package" }
        require(archive.versionCode == expectedVersion) { "Unexpected APK version" }
        require(installed.signers.isNotEmpty() && archive.signers == installed.signers) {
            "APK signing certificate does not match the installed application"
        }
    }

    fun normalizeSha256(value: String): String = value.trim().lowercase(Locale.ROOT).also {
        require(Regex("[0-9a-f]{64}").matches(it)) { "Missing or invalid APK checksum" }
    }

    fun copyAndVerify(
        input: InputStream,
        output: OutputStream?,
        expectedSha256: String,
        expectedLength: Long? = null,
        maxBytes: Long = MAX_BYTES,
        checkCancelled: () -> Unit = {},
        onProgress: (Long, Long?) -> Unit = { _, _ -> }
    ) {
        val expectedHash = normalizeSha256(expectedSha256)
        require(maxBytes > 0 && (expectedLength == null || expectedLength in 1..maxBytes)) {
            "Invalid APK size"
        }
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(32768)
        var total = 0L
        while (true) {
            checkCancelled()
            val count = input.read(buffer)
            if (count < 0) break
            if (count == 0) continue
            total += count
            require(total <= maxBytes) { "APK is too large" }
            output?.write(buffer, 0, count)
            digest.update(buffer, 0, count)
            onProgress(total, expectedLength)
        }
        checkCancelled()
        require(total > 0 && (expectedLength == null || total == expectedLength)) { "Incomplete APK download" }
        if (hex(digest.digest()) != expectedHash) throw ChecksumMismatchException()
    }

    fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it.toInt() and 0xff) }
}
