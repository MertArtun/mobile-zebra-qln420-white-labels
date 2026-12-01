package com.fmna.zebraqln420

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

object QrCodeGenerator {
    internal fun createPackageQr(boxId: String, settings: PrinterSettings = PrinterSettings()): Bitmap {
        val geometry = PackageQrLayout.geometry(settings.widthDots, settings.heightDots)
        val matrix = PackageQrLayout.matrix(boxId, geometry.qrSize)
        val pixels = IntArray(matrix.width * matrix.height) { index ->
            if (matrix[index % matrix.width, index / matrix.width]) Color.BLACK else Color.WHITE
        }
        return Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
    }

    fun create(value: String, size: Int, margin: Int = 1): Bitmap {
        require(value.isNotBlank()) { "QR içeriği boş olamaz." }
        val matrix = MultiFormatWriter().encode(
            value,
            BarcodeFormat.QR_CODE,
            size,
            size,
            mapOf(
                EncodeHintType.MARGIN to margin,
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
        )
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                pixels[y * size + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    fun createLabel(value: String): Bitmap {
        val qr = create(value, 680, margin = 4)
        val label = Bitmap.createBitmap(812, 1218, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(label)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(qr, 66f, 40f, null)
        qr.recycle()
        val title = runCatching { org.json.JSONObject(value).optString("boxId", value) }.getOrDefault(value)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            textSize = 160f
        }
        while (paint.measureText(title) > 740 && paint.textSize > 18) paint.textSize -= 2
        canvas.drawText(title.take(100), 406f, 900f, paint)
        return label
    }
}
