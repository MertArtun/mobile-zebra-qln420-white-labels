package com.fmna.zebraqln420

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InterruptedIOException
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import java.util.UUID

class UpdateDownloadRequestTest {
    private val currentBytes = "current signed APK bytes".toByteArray()
    private val staleBytes = "previous signed APK bytes".toByteArray()
    private val currentHash = sha256(currentBytes)

    @Test
    fun staleCachedBytesRetryOnceWithAFreshUrlAndReturnVerifiedCurrentBytes() {
        val urls = mutableListOf<String>()
        val result = UpdateDownloadRequest.download(24, "  ${currentHash.uppercase()}  ") { url ->
            urls.add(url)
            verifiedBytes(if (urls.size == 1) staleBytes else currentBytes, currentHash)
        }

        assertArrayEquals(currentBytes, result)
        assertEquals(2, urls.size)
        val firstUrl = AppUpdater.APK_URL + "?v=24&sha256=$currentHash"
        assertEquals(firstUrl, urls[0])
        assertTrue(urls[1].startsWith("$firstUrl&retry="))
        UUID.fromString(urls[1].substringAfter("&retry="))
        assertCanonicalPath(urls[0], AppUpdater.APK_URL)
        assertCanonicalPath(urls[1], AppUpdater.APK_URL)
    }

    @Test
    fun aSecondChecksumMismatchIsFinalAndNeverStartsAThirdRequest() {
        val urls = mutableListOf<String>()
        assertThrows(UpdateArtifactValidation.ChecksumMismatchException::class.java) {
            UpdateDownloadRequest.download(24, currentHash) { url ->
                urls.add(url)
                verifiedBytes(staleBytes, currentHash)
            }
        }
        assertEquals(2, urls.size)
        assertFalse(urls[0].contains("retry="))
        assertTrue(urls[1].contains("retry="))
    }

    @Test
    fun aCorrectFirstDownloadUsesOnlyTheVersionAndFullHashCacheKey() {
        val urls = mutableListOf<String>()
        val result = UpdateDownloadRequest.download(24, currentHash) { url ->
            urls.add(url)
            verifiedBytes(currentBytes, currentHash)
        }
        assertArrayEquals(currentBytes, result)
        assertEquals(listOf(AppUpdater.APK_URL + "?v=24&sha256=$currentHash"), urls)
    }

    @Test
    fun networkAndOrdinaryValidationFailuresAreNotRetriedEvenWithTheSameErrorMessage() {
        for (failure in listOf(IOException("Offline"), IllegalArgumentException("APK checksum does not match"))) {
            var calls = 0
            val actual = assertThrows(failure.javaClass) {
                UpdateDownloadRequest.download<ByteArray>(24, currentHash) {
                    calls++
                    throw failure
                }
            }
            assertSame(failure, actual)
            assertEquals(1, calls)
        }
    }

    @Test
    fun aSigningIdentityFailureAfterVerifiedBytesDoesNotRetry() {
        var calls = 0
        val installed = UpdateArtifactValidation.Identity("com.fmna.zebraqln420", 23, setOf("release-certificate"))
        val archive = installed.copy(versionCode = 24, signers = setOf("unrelated-certificate"))
        assertThrows(IllegalArgumentException::class.java) {
            UpdateDownloadRequest.download(24, currentHash) {
                calls++
                val result = verifiedBytes(currentBytes, currentHash)
                UpdateArtifactValidation.requireCompatible(installed, archive, 24)
                result
            }
        }
        assertEquals(1, calls)
    }

    @Test
    fun cancellationAfterTheFirstMismatchStopsBeforeTheRetry() {
        var calls = 0
        var cancelled = false
        val cancellation = InterruptedIOException("Cancelled")
        val actual = assertThrows(InterruptedIOException::class.java) {
            UpdateDownloadRequest.download(24, currentHash, checkCancelled = {
                if (cancelled) throw cancellation
            }) {
                calls++
                cancelled = true
                verifiedBytes(staleBytes, currentHash)
            }
        }
        assertSame(cancellation, actual)
        assertEquals(1, calls)
    }

    @Test
    fun cancellationDuringFetchIsNotRetriedAndCancellationBeforeFetchStartsNoRequest() {
        var calls = 0
        assertThrows(InterruptedIOException::class.java) {
            UpdateDownloadRequest.download<ByteArray>(24, currentHash) {
                calls++
                throw InterruptedIOException("Cancelled")
            }
        }
        assertEquals(1, calls)
        calls = 0
        assertThrows(InterruptedIOException::class.java) {
            UpdateDownloadRequest.download(24, currentHash, checkCancelled = {
                throw InterruptedIOException("Cancelled")
            }) {
                calls++
                currentBytes
            }
        }
        assertEquals(0, calls)
    }

    @Test
    fun invalidVersionsAndChecksumsNeverReachFetch() {
        var calls = 0
        for (version in listOf(0L, -1L, Long.MIN_VALUE)) {
            assertThrows(IllegalArgumentException::class.java) {
                UpdateDownloadRequest.download(version, currentHash) { calls++ }
            }
        }
        for (hash in listOf("", "abc", "g".repeat(64), currentHash + "&redirect=other", currentHash.dropLast(1))) {
            assertThrows(IllegalArgumentException::class.java) {
                UpdateDownloadRequest.download(24, hash) { calls++ }
            }
        }
        assertEquals(0, calls)
    }

    @Test
    fun differentVersionsAndFullHashesHaveDifferentCacheKeys() {
        val first = UpdateDownloadRequest.download(24, currentHash) { it }
        val nextVersion = UpdateDownloadRequest.download(25, currentHash) { it }
        val differentBytes = UpdateDownloadRequest.download(24, sha256(staleBytes)) { it }
        assertEquals(3, setOf(first, nextVersion, differentBytes).size)
        assertEquals("v=24&sha256=$currentHash", URI(first).query)
        assertEquals("v=25&sha256=$currentHash", URI(nextVersion).query)
        assertEquals("v=24&sha256=${sha256(staleBytes)}", URI(differentBytes).query)
    }

    @Test
    fun eachManifestRequestUsesAFreshCheckValueOnTheCanonicalManifestPath() {
        val first = UpdateDownloadRequest.manifestUrl()
        val second = UpdateDownloadRequest.manifestUrl()
        assertNotEquals(first, second)
        for (url in listOf(first, second)) {
            assertCanonicalPath(url, AppUpdater.MANIFEST_URL)
            val query = URI(url).query
            assertTrue(query.startsWith("check="))
            assertFalse(query.contains('&'))
            UUID.fromString(query.removePrefix("check="))
        }
    }

    @Test
    fun rollUpdatesReadThePublicFeedAndDownloadTheVersionedAsset() {
        val feed = URI(UpdateDownloadRequest.manifestUrl(UpdateSource.ROLL))
        assertEquals("github.com", feed.host)
        assertTrue(feed.path.endsWith("/releases/latest/download/roll-update.json"))
        val apk = URI(UpdateDownloadRequest.download(9140, currentHash, source = UpdateSource.ROLL) { it })
        assertTrue(apk.path.endsWith("/releases/download/roll-9140/FMNA-Zebra-ROLL.apk"))
        assertEquals("v=9140&sha256=$currentHash", apk.query)
    }

    @Test
    fun onlyTheRollChannelCanFollowApprovedHttpsReleaseRedirects() {
        val start = URL(UpdateSource.ROLL.manifestUrl)
        assertEquals("github.com", UpdateSource.ROLL.redirectTarget(start,
            "/MertArtun/mobile-zebra-qln420-white-labels/releases/download/roll-9140/roll-update.json").host)
        assertEquals("release-assets.githubusercontent.com", UpdateSource.ROLL.redirectTarget(start,
            "https://release-assets.githubusercontent.com/asset").host)
        for (target in listOf("http://github.com/file", "https://elsewhere.example/file",
            "https://user@github.com/file", "https://github.com:444/file")) {
            assertThrows(IllegalArgumentException::class.java) { UpdateSource.ROLL.redirectTarget(start, target) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            UpdateSource.PRODUCTION.redirectTarget(start, "https://github.com/file")
        }
    }

    private fun verifiedBytes(bytes: ByteArray, expectedHash: String): ByteArray {
        val output = ByteArrayOutputStream()
        ByteArrayInputStream(bytes).use { input ->
            UpdateArtifactValidation.copyAndVerify(input, output, expectedHash, bytes.size.toLong())
        }
        return output.toByteArray()
    }

    private fun sha256(bytes: ByteArray): String =
        UpdateArtifactValidation.hex(MessageDigest.getInstance("SHA-256").digest(bytes))

    private fun assertCanonicalPath(url: String, canonicalUrl: String) {
        val actual = URI(url)
        val expected = URI(canonicalUrl)
        assertEquals(expected.scheme, actual.scheme)
        assertEquals(expected.rawAuthority, actual.rawAuthority)
        assertEquals(expected.rawPath, actual.rawPath)
        assertNull(actual.rawFragment)
    }
}
