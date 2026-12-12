package com.fmna.zebraqln420

import android.content.pm.PackageManager
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InterruptedIOException

class UpdateArtifactValidationTest {
    private val bytes = "abc".toByteArray()
    private val sha256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    private val installed = UpdateArtifactValidation.Identity("com.fmna.zebraqln420", 16, setOf("release-certificate"))
    private val update = installed.copy(versionCode = 17)

    @Suppress("DEPRECATION")
    @Test fun android10CollectsArchiveCertificatesAndReturnsCurrentSigners() {
        val flags = archiveSigningFlags(29)
        assertEquals(PackageManager.GET_SIGNATURES, flags and PackageManager.GET_SIGNATURES)
        assertEquals(PackageManager.GET_SIGNING_CERTIFICATES, flags and PackageManager.GET_SIGNING_CERTIFICATES)
        assertEquals(PackageManager.GET_SIGNATURES, archiveSigningFlags(27))
    }

    @Test(expected = IllegalArgumentException::class)
    fun missingArchiveSignersCannotPassVerification() {
        UpdateArtifactValidation.requireCompatible(installed, update.copy(signers = emptySet()), 17)
    }

    @Test fun downloadedAndCachedBytesPassTheSameIntegrityCheck() {
        val output = ByteArrayOutputStream()
        UpdateArtifactValidation.copyAndVerify(ByteArrayInputStream(bytes), output, sha256.uppercase(), 3)
        assertArrayEquals(bytes, output.toByteArray())
        UpdateArtifactValidation.copyAndVerify(ByteArrayInputStream(output.toByteArray()), null, sha256, 3)
        UpdateArtifactValidation.requireCompatible(installed, update, 17)
    }

    @Test(expected = IllegalArgumentException::class)
    fun tamperedCacheCannotBeReused() {
        UpdateArtifactValidation.copyAndVerify(ByteArrayInputStream("abd".toByteArray()), null, sha256)
    }

    @Test(expected = IllegalArgumentException::class)
    fun truncatedDownloadIsRejectedEvenIfItsPartialHashMatches() {
        UpdateArtifactValidation.copyAndVerify(ByteArrayInputStream(bytes), null, sha256, 4)
    }

    @Test(expected = IllegalArgumentException::class)
    fun chunkedDownloadCannotExceedTheSizeLimit() {
        UpdateArtifactValidation.copyAndVerify(ByteArrayInputStream(bytes), null, sha256, maxBytes = 2)
    }

    @Test(expected = InterruptedIOException::class)
    fun cancellationStopsCopyingBeforePublishingTheApk() {
        UpdateArtifactValidation.copyAndVerify(ByteArrayInputStream(bytes), null, sha256,
            checkCancelled = { throw InterruptedIOException("Canceled") })
    }

    @Test(expected = IllegalArgumentException::class)
    fun anotherApplicationCannotBeInstalledAsAnUpdate() {
        UpdateArtifactValidation.requireCompatible(installed, update.copy(packageName = "another.app"), 17)
    }

    @Test(expected = IllegalArgumentException::class)
    fun anUnrelatedSigningKeyCannotReplaceTheApplication() {
        UpdateArtifactValidation.requireCompatible(installed, update.copy(signers = setOf("another-key")), 17)
    }

    @Test(expected = IllegalArgumentException::class)
    fun staleServerApkCannotPassAsTheAdvertisedVersion() {
        UpdateArtifactValidation.requireCompatible(installed, update.copy(versionCode = 16), 17)
    }

    @Test(expected = IllegalArgumentException::class)
    fun sameOrOlderVersionCannotBeReinstalledThroughTheUpdater() {
        UpdateArtifactValidation.requireCompatible(installed, installed, 16)
    }
}
