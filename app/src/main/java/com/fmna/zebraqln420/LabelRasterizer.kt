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
        pageIndex: Int? = null,
        width: Int = LabelLayout.WIDTH,
        height: Int = LabelLayout.HEIGHT,
        boxId: String? = null
    ): Bitmap {
        require(width > 0 && height > 0) { "Etiket kağıdı boyutları geçersiz." }
        val overlay = LabelBoxIdOverlay.create(boxId, width, height)
        val isPdf = contentType?.contains("pdf", true) == true ||
            (bytes.size >= 4 && bytes.copyOfRange(0, 4).toString(Charsets.US_ASCII) == "%PDF")
        if (isPdf) return renderPdf(context, bytes, pageIndex, width, height, overlay)
        val source = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: throw IllegalArgumentException("Etiket görseli okunamadı.")
        try {
            val output = newLabelBitmap(width, height)
            Canvas(output).drawBitmap(source, fitMatrix(source.width, source.height, width, height), Paint(Paint.FILTER_BITMAP_FLAG))
            drawBoxId(output, overlay)
            return output
        } finally {
            source.recycle()
        }
    }

    private fun newLabelBitmap(width: Int, height: Int): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
        }

    private fun fitMatrix(sourceWidth: Int, sourceHeight: Int, targetWidth: Int, targetHeight: Int): Matrix {
        val placement = LabelLayout.fit(sourceWidth, sourceHeight, targetWidth, targetHeight)
        return Matrix().apply {
            setValues(placement.matrixValues())
        }
    }

    private fun drawBoxId(bitmap: Bitmap, overlay: LabelBoxIdOverlay?) {
        if (overlay == null) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.RIGHT
            textSize = overlay.textSize
        }
        val metrics = paint.fontMetrics
        val scale = minOf(
            1f,
            overlay.maxTextWidth / paint.measureText(overlay.text),
            overlay.maxTextHeight / (metrics.bottom - metrics.top)
        )
        paint.textSize *= scale
        val baseline = overlay.bottom - paint.fontMetrics.bottom
        Canvas(bitmap).drawText(overlay.text, overlay.right, baseline, paint)
    }

    private fun renderPdf(context: Context, bytes: ByteArray, requestedPage: Int?, width: Int, height: Int, overlay: LabelBoxIdOverlay?): Bitmap {
        val file = File.createTempFile("fmna-label-", ".pdf", context.cacheDir)
        try {
            file.writeBytes(bytes)
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    if (renderer.pageCount == 0) throw IllegalArgumentException("Etiket PDF'i boş.")
                    val index = (requestedPage ?: (renderer.pageCount - 1)).coerceIn(0, renderer.pageCount - 1)
                    renderer.openPage(index).use { page ->
                        val bitmap = newLabelBitmap(width, height)
                        page.render(bitmap, null, fitMatrix(page.width, page.height, width, height), PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                        drawBoxId(bitmap, overlay)
                        return bitmap
                    }
                }
            }
        } finally {
            file.delete()
        }
    }
}
