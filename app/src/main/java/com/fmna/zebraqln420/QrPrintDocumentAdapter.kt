package com.fmna.zebraqln420

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.pdf.PrintedPdfDocument
import java.io.FileOutputStream

internal class QrPrintDocumentAdapter(
    private val context: Context,
    private val boxId: String,
    private val qrBitmap: Bitmap,
    private val settings: PrinterSettings = PrinterSettings()
) : PrintDocumentAdapter() {
    private var attributes: PrintAttributes? = null

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes,
        cancellationSignal: CancellationSignal,
        callback: LayoutResultCallback,
        extras: Bundle?
    ) {
        attributes = newAttributes
        if (cancellationSignal.isCanceled) return callback.onLayoutCancelled()
        callback.onLayoutFinished(
            PrintDocumentInfo.Builder("FMNA-$boxId-QR.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(1)
                .build(),
            oldAttributes != newAttributes
        )
    }

    override fun onWrite(
        pages: Array<out PageRange>,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal,
        callback: WriteResultCallback
    ) {
        val document = PrintedPdfDocument(context, attributes ?: PrintAttributes.Builder().build())
        try {
            val page = document.startPage(0)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            val geometry = PackageQrLayout.geometry(settings.widthDots, settings.heightDots)
            val content = page.info.contentRect
            val scale = minOf(content.width().toFloat() / geometry.width,
                content.height().toFloat() / geometry.height)
            canvas.save()
            canvas.translate(content.left + (content.width() - geometry.width * scale) / 2f,
                content.top + (content.height() - geometry.height * scale) / 2f)
            canvas.scale(scale, scale)
            canvas.clipRect(0, 0, geometry.width, geometry.height)
            if (settings.orientation == PrintOrientation.INVERTED) canvas.rotate(180f, geometry.width / 2f, geometry.height / 2f)
            canvas.translate(-settings.labelShiftDots.toFloat(), settings.labelTopDots.toFloat())
            val left = geometry.qrLeft.toFloat()
            val top = geometry.qrTop.toFloat()
            canvas.drawBitmap(qrBitmap, null, android.graphics.RectF(left, top,
                left + geometry.qrSize, top + geometry.qrSize), Paint())
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textAlign = Paint.Align.CENTER
                typeface = Typeface.DEFAULT_BOLD
                textSize = PackageQrLayout.textSize(boxId, geometry).toFloat()
            }
            while (textPaint.measureText(boxId) > geometry.textWidth && textPaint.textSize > 1f) {
                textPaint.textSize -= 1f
            }
            canvas.drawText(boxId, geometry.width / 2f,
                geometry.textTop - textPaint.fontMetrics.ascent, textPaint)
            canvas.restore()
            document.finishPage(page)
            if (cancellationSignal.isCanceled) return callback.onWriteCancelled()
            FileOutputStream(destination.fileDescriptor).use(document::writeTo)
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (error: Throwable) {
            callback.onWriteFailed(error.message)
        } finally {
            document.close()
        }
    }
}
