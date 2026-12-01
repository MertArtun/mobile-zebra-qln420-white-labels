package com.fmna.zebraqln420

import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class IntakePhotoStorageTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun captureCanBeRecoveredByANewActivityUsingItsSavedFilename() {
        val first = IntakePhotoStorage(temporary.root)
        val file = first.createCapture().apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val restored = IntakePhotoStorage(temporary.root).capture(file.name)
        assertEquals(file.canonicalFile, restored)
        assertArrayEquals(byteArrayOf(1, 2, 3), restored!!.readBytes())
    }

    @Test fun cancelingARetakeDoesNotRemoveThePreviousPhotoOrAnotherCapture() {
        val store = IntakePhotoStorage(temporary.root)
        val photos = mapOf("labelPhoto" to "data:image/jpeg;base64,previous")
        val draft = store.savePhotos(photos, null)
        val abandoned = store.createCapture()
        val other = store.createCapture()
        store.deleteCapture(abandoned.name)
        assertFalse(abandoned.exists())
        assertTrue(other.exists())
        assertEquals(photos, store.loadPhotos(draft))
    }

    @Test fun allPhotoTargetsSurviveRecreationWithoutPuttingBytesInSavedState() {
        val store = IntakePhotoStorage(temporary.root)
        val photos = IntakePhotoStorage.TARGETS.associateWith { "data:image/jpeg;base64," + it.repeat(30_000) }
        val filename = store.savePhotos(photos, null)
        assertTrue(filename!!.length < 100)
        assertEquals(photos, IntakePhotoStorage(temporary.root).loadPhotos(filename))
        assertFalse(store.capture(filename)?.exists() == true)
    }

    @Test fun updatedDraftReplacesRemovedPhotosAndResetClearsIt() {
        val store = IntakePhotoStorage(temporary.root)
        val filename = store.savePhotos(mapOf("labelPhoto" to "one", "packagePhoto" to "two"), null)
        assertEquals(filename, store.savePhotos(mapOf("packagePhoto" to "three"), filename))
        assertEquals(mapOf("packagePhoto" to "three"), store.loadPhotos(filename))
        assertNull(store.savePhotos(emptyMap(), filename))
        assertTrue(store.loadPhotos(filename).isEmpty())
    }

    @Test fun onlyOwnedCaptureAndDraftFilesCanBeAccessedOrDeleted() {
        val store = IntakePhotoStorage(temporary.root)
        val sentinel = File(temporary.root, "capture-do-not-delete.jpg").apply { writeText("private") }
        listOf("../capture-do-not-delete.jpg", "..\\capture-do-not-delete.jpg", sentinel.absolutePath).forEach { name ->
            assertNull(store.capture(name))
            store.deleteCapture(name)
            store.deletePhotos(name)
        }
        assertEquals("private", sentinel.readText())
    }
}
