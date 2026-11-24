package com.fmna.zebraqln420

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.IOException

/** Produces the existing upload format without decoding the camera's full-resolution bitmap. */
internal object PhotoImageEncoder {
    fun dataUrl(context: Context, uri: Uri, maxSide: Int = 1280, jpegQuality: Int = 75): String {
        fun imageStream() = context.contentResolver.openInputStream(uri)
            ?: throw IOException("The photo could not be opened.")

        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        imageStream().use { BitmapFactory.decodeStream(it, null, options) }
        if (options.outWidth <= 0 || options.outHeight <= 0) {
            throw IOException("The selected file is not a readable image.")
        }
        options.inSampleSize = 1
        while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > maxSide * 2) {
            options.inSampleSize *= 2
        }
        options.inJustDecodeBounds = false

        // Images with no EXIF (including some gallery formats) retain their normal orientation.
        val orientation = try {
            imageStream().use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }
        } catch (_: IOException) {
            1
        } catch (_: IllegalArgumentException) {
            1
        }

        val ownedBitmaps = mutableListOf<Bitmap>()
        fun own(bitmap: Bitmap): Bitmap = bitmap.also {
            if (ownedBitmaps.none { owned -> owned === bitmap }) ownedBitmaps.add(bitmap)
        }
        try {
            var bitmap = own(imageStream().use { BitmapFactory.decodeStream(it, null, options) }
                ?: throw IOException("The photo could not be decoded."))
            val ratio = minOf(1.0, maxSide.toDouble() / maxOf(bitmap.width, bitmap.height))
            if (ratio < 1.0) {
                bitmap = own(Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * ratio).toInt().coerceAtLeast(1),
                    (bitmap.height * ratio).toInt().coerceAtLeast(1),
                    true
                ))
            }

            val transform = ExifOrientation.transform(orientation)
            if (!transform.isIdentity) {
                val matrix = Matrix().apply {
                    setValues(floatArrayOf(
                        transform.xx.toFloat(), transform.xy.toFloat(), 0f,
                        transform.yx.toFloat(), transform.yy.toFloat(), 0f,
                        0f, 0f, 1f
                    ))
                }
                // createBitmap translates the transformed bounds back to a positive origin.
                bitmap = own(Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true))
            }

            return ByteArrayOutputStream().use { bytes ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, bytes)) {
                    throw IOException("The photo could not be encoded.")
                }
                "data:image/jpeg;base64," + Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
            }
        } finally {
            ownedBitmaps.asReversed().forEach { it.recycle() }
        }
    }
}
