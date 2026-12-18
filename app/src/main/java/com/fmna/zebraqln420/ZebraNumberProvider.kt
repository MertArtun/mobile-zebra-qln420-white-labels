package com.fmna.zebraqln420

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri

/** Only the Setup APK registers this provider. Expose sticker numbers, never diagnostics or profiles. */
class ZebraNumberProvider : ContentProvider() {
    override fun onCreate() = true

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        if (callingPackage != "com.fmna.zebraqln420") throw SecurityException("Warehouse only")
        require(uri == directory)
        val numbers = assigned(requireNotNull(context))
        return MatrixCursor(arrayOf("directory"), 1).apply {
            if (numbers.isNotEmpty()) addRow(arrayOf(ZebraNumbers.encode(numbers)))
        }
    }

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri = throw UnsupportedOperationException()
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException()

    companion object {
        private val directory = Uri.parse("content://com.fmna.zebraqln420.rolltest.numbers/printers")

        internal fun assigned(context: Context) = context.getSharedPreferences("zebra_setup", Context.MODE_PRIVATE)
            .all.filterKeys { it.startsWith("id:") }.mapKeys { it.key.removePrefix("id:") }.mapValues { it.value as Int }

        internal fun read(context: Context): Map<String, Int> = runCatching {
            val provider = context.packageManager.resolveContentProvider(requireNotNull(directory.authority), 0)
            if (provider?.packageName != "com.fmna.zebraqln420.rolltest") return emptyMap()
            context.contentResolver.query(directory, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) ZebraNumbers.decode(cursor.getString(0)) else null
            }
        }.getOrNull().orEmpty()
    }
}
