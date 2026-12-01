package com.fmna.zebraqln420

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlin.math.roundToInt

/** Package QR placement in printer dots, based on 4 x 6 inch stock at 203 dpi. */
internal object PackageQrLayout {
    const val WIDTH = 812
    const val HEIGHT = 1218
    const val QR_SIZE = 784
    const val QR_LEFT = (WIDTH - QR_SIZE) / 2
    const val QR_TOP = 40
    const val QUIET_ZONE = 4
    const val TEXT_LEFT = 35
    const val TEXT_TOP = 840
    const val TEXT_WIDTH = 742
    const val TEXT_HEIGHT = 160
    private const val MIN_QR_SIZE = 128

    data class Geometry(
        val width: Int,
        val height: Int,
        val qrSize: Int,
        val qrLeft: Int,
        val qrTop: Int,
        val textLeft: Int,
        val textTop: Int,
        val textWidth: Int,
        val textHeight: Int
    )

    fun geometry(width: Int = WIDTH, height: Int = HEIGHT): Geometry {
        require(width > 0 && height > 0) { "Etiket kağıdı boyutları geçersiz." }
        val scale = minOf(1.0, width.toDouble() / WIDTH, height.toDouble() / HEIGHT)
        // A byte-aligned square prevents extra padding columns in the printer graphic.
        val qrSize = (QR_SIZE * scale).toInt() / 8 * 8
        require(qrSize >= MIN_QR_SIZE) { "Etiket kağıdı okunabilir QR için çok küçük." }
        val top = (height - HEIGHT * scale) / 2
        val textWidth = (TEXT_WIDTH * scale).toInt().coerceAtLeast(1)
        return Geometry(
            width = width,
            height = height,
            qrSize = qrSize,
            qrLeft = (width - qrSize) / 2,
            qrTop = (top + QR_TOP * scale).roundToInt(),
            textLeft = (width - textWidth) / 2,
            textTop = (top + TEXT_TOP * scale).roundToInt(),
            textWidth = textWidth,
            textHeight = (TEXT_HEIGHT * scale).toInt().coerceAtLeast(1)
        )
    }

    fun safeBoxId(boxId: String): String = boxId.replace('^', ' ').replace('~', ' ').take(80)

    fun matrix(boxId: String, size: Int = QR_SIZE): BitMatrix {
        require(size >= MIN_QR_SIZE) { "QR boyutu çok küçük." }
        return QRCodeWriter().encode(
            safeBoxId(boxId), BarcodeFormat.QR_CODE, size, size,
            mapOf(
                EncodeHintType.MARGIN to QUIET_ZONE,
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
        )
    }

    fun packed(matrix: BitMatrix): ByteArray {
        val bytesPerRow = (matrix.width + 7) / 8
        val data = ByteArray(bytesPerRow * matrix.height)
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
            if (matrix[x, y]) {
                val index = y * bytesPerRow + x / 8
                data[index] = (data[index].toInt() or (0x80 ushr (x % 8))).toByte()
            }
        }
        return data
    }

    // Font 0 digits are narrower than their nominal width. Keep ordinary numeric IDs large;
    // longer or nonnumeric identifiers use a conservative character width to fit the field.
    fun textSize(boxId: String, geometry: Geometry = geometry()): Int = if (boxId.length <= 6 && boxId.all(Char::isDigit)) {
        geometry.textHeight
    } else {
        minOf(geometry.textHeight, geometry.textWidth / boxId.length.coerceAtLeast(1)).coerceAtLeast(1)
    }
}
