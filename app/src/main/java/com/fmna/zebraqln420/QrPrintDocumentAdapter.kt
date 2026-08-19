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

class QrPrintDocumentAdapter(
    private val context: Context,
    private val boxId: String,
    private val qrBitmap: Bitmap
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
            val side = minOf(canvas.width * 0.72f, canvas.height * 0.62f)
            val left = (canvas.width - side) / 2f
            val top = canvas.height * 0.10f
            canvas.drawBitmap(qrBitmap, null, android.graphics.RectF(left, top, left + side, top + side), Paint(Paint.ANTI_ALIAS_FLAG))
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textAlign = Paint.Align.CENTER
                typeface = Typeface.DEFAULT_BOLD
                textSize = minOf(canvas.width * 0.12f, 92f)
            }
            canvas.drawText(boxId, canvas.width / 2f, top + side + textPaint.textSize * 1.25f, textPaint)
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
