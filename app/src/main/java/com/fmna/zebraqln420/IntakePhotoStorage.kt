package com.fmna.zebraqln420

import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Properties

/** Camera files are shareable; saved form photos remain in a separate private directory. */
internal class IntakePhotoStorage(private val cache: File) {
    fun createCapture(): File {
        val directory = File(cache, "intake-camera").apply { mkdirs() }
        return File.createTempFile("capture-", ".jpg", directory)
    }

    fun capture(name: String?): File? = ownedFile("intake-camera", name, "capture-", ".jpg")
    fun deleteCapture(name: String?) { capture(name)?.delete() }

    fun savePhotos(photos: Map<String, String>, name: String?): String? {
        val filtered = photos.filterKeys { it in TARGETS }
        if (filtered.isEmpty()) { deletePhotos(name); return null }
        val directory = File(cache, "intake-drafts").apply { mkdirs() }
        val target = ownedFile("intake-drafts", name, "draft-", ".properties")
            ?: File.createTempFile("draft-", ".properties", directory)
        val pending = File.createTempFile("pending-", ".tmp", directory)
        try {
            val values = Properties().apply { filtered.forEach { (key, value) -> setProperty(key, value) } }
            pending.outputStream().use { values.store(it, null) }
            try {
                Files.move(pending.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(pending.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            return target.name
        } finally { pending.delete() }
    }

    fun loadPhotos(name: String?): Map<String, String> {
        val file = ownedFile("intake-drafts", name, "draft-", ".properties")?.takeIf { it.isFile } ?: return emptyMap()
        return runCatching {
            val values = Properties().apply { file.inputStream().use { load(it) } }
            TARGETS.mapNotNull { key -> values.getProperty(key)?.let { key to it } }.toMap()
        }.getOrDefault(emptyMap())
    }

    fun deletePhotos(name: String?) { ownedFile("intake-drafts", name, "draft-", ".properties")?.delete() }

    private fun ownedFile(directoryName: String, name: String?, prefix: String, suffix: String): File? {
        if (name == null || !name.startsWith(prefix) || !name.endsWith(suffix) ||
            !name.matches(Regex("[A-Za-z0-9._-]+"))) return null
        val directory = File(cache, directoryName).canonicalFile
        val file = File(directory, name).canonicalFile
        return file.takeIf { it.parentFile == directory }
    }

    companion object {
        val TARGETS = setOf("labelPhoto", "packagePhoto", "damagePhoto") + WarehouseIntakeInput.PHOTO_KEYS
    }
}
