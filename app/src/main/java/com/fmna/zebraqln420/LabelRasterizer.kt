package com.fmna.zebraqln420

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File

object LabelRasterizer {
    fun render(
        context: Context,
        bytes: ByteArray,
        contentType: String?,
        boxId: String,
        pageIndex: Int? = null,
        stampBoxId: Boolean = true
    ): Bitmap {
        val isPdf = contentType?.contains("pdf", true) == true ||
            (bytes.size >= 4 && bytes.copyOfRange(0, 4).toString(Charsets.US_ASCII) == "%PDF")
        val source = if (isPdf) renderPdf(context, bytes, pageIndex) else
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: throw IllegalArgumentException("Etiket görseli okunamadı.")
        val scaledHeight = (source.height * (812f / source.width.coerceAtLeast(1))).toInt().coerceIn(240, 1500)
        val scaled = Bitmap.createScaledBitmap(source, 812, scaledHeight, true)
        if (scaled !== source) source.recycle()
        if (!stampBoxId || boxId.isBlank()) return scaled

        val bandHeight = 86
        val output = Bitmap.createBitmap(812, scaled.height + bandHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(scaled, 0f, bandHeight.toFloat(), null)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
            textSize = 62f
        }
        canvas.drawText(boxId, 406f, 65f, paint)
        scaled.recycle()
        return output
    }

    private fun renderPdf(context: Context, bytes: ByteArray, requestedPage: Int?): Bitmap {
        val file = File.createTempFile("fmna-label-", ".pdf", context.cacheDir)
        file.writeBytes(bytes)
        try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    if (renderer.pageCount == 0) throw IllegalArgumentException("Etiket PDF'i boş.")
                    val index = (requestedPage ?: (renderer.pageCount - 1)).coerceIn(0, renderer.pageCount - 1)
                    renderer.openPage(index).use { page ->
                        val scale = 812f / page.width.coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(812, (page.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, Matrix().apply { setScale(scale, scale) }, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                        return bitmap
                    }
                }
            }
        } finally {
            file.delete()
        }
    }
}
