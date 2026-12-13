package com.fmna.zebraqln420

/** Lossless ASCII-hex compression from Zebra's ZPL programming guide (^GF / graphic commands). */
internal object ZplRasterEncoder {
    private const val HEX = "0123456789ABCDEF"
    private const val MAX_FIELD_BYTES = 99_999

    data class PreparedRaster(private val fields: String) {
        fun zpl(copies: Int = 1) = fields + "^PQ${copies.coerceIn(1, 20)}\r\n^XZ\r\n"
    }

    fun label(pixels: IntArray, width: Int, height: Int, copies: Int = 1): String =
        prepare(pixels, width, height).zpl(copies)

    fun prepare(pixels: IntArray, width: Int, height: Int): PreparedRaster {
        // Offsets remain active between jobs; retain the full 4 x 6 sheet origin.
        val header = "^XA\r\n^PW$width\r\n^LL$height\r\n^LH0,0\r\n^LT0\r\n^LS0\r\n"
        return PreparedRaster(header + graphicFields(pixels, width, height))
    }

    /** ROLL comparisons need the same graphic data without a label-length command. */
    fun graphicFields(pixels: IntArray, width: Int, height: Int): String {
        val data = pack(pixels, width, height)
        val bytesPerRow = (width + 7) / 8
        val rowsPerField = MAX_FIELD_BYTES / bytesPerRow
        require(rowsPerField > 0) { "Label is too wide" }
        return buildString {
            var firstRow = 0
            while (firstRow < height) {
                val rowCount = minOf(rowsPerField, height - firstRow)
                val fieldBytes = bytesPerRow * rowCount
                append("^FO0,$firstRow^GFA,$fieldBytes,$fieldBytes,$bytesPerRow,")
                append(encodeRows(data, bytesPerRow, firstRow, rowCount))
                append("^FS\r\n")
                firstRow += rowCount
            }
        }
    }

    fun pack(pixels: IntArray, width: Int, height: Int): ByteArray {
        require(width > 0 && height > 0 && width.toLong() * height == pixels.size.toLong())
        val bytesPerRow = ((width.toLong() + 7) / 8).toInt()
        val data = ByteArray(bytesPerRow * height)
        var pixelIndex = 0
        for (y in 0 until height) {
            val rowOffset = y * bytesPerRow
            for (x in 0 until width) {
                val pixel = pixels[pixelIndex++]
                val luminance = (((pixel ushr 16) and 255) * 299 +
                    ((pixel ushr 8) and 255) * 587 + (pixel and 255) * 114) / 1000
                if (luminance < 170) {
                    val index = rowOffset + x / 8
                    data[index] = (data[index].toInt() or (0x80 ushr (x % 8))).toByte()
                }
            }
        }
        return data
    }

    fun encodeRows(data: ByteArray, bytesPerRow: Int, firstRow: Int = 0, rowCount: Int = data.size / bytesPerRow): String {
        require(bytesPerRow > 0 && data.size % bytesPerRow == 0)
        require(firstRow >= 0 && rowCount > 0 && firstRow.toLong() + rowCount <= data.size / bytesPerRow)
        val rowHex = CharArray(bytesPerRow * 2)
        return buildString {
            for (row in firstRow until firstRow + rowCount) {
                val offset = row * bytesPerRow
                if (row > firstRow && (0 until bytesPerRow).all { data[offset + it] == data[offset - bytesPerRow + it] }) {
                    append(':')
                    continue
                }
                for (index in 0 until bytesPerRow) {
                    val value = data[offset + index].toInt() and 255
                    rowHex[index * 2] = HEX[value ushr 4]
                    rowHex[index * 2 + 1] = HEX[value and 15]
                }
                var start = 0
                while (start < rowHex.size) {
                    val value = rowHex[start]
                    var end = start + 1
                    while (end < rowHex.size && rowHex[end] == value) end++
                    val count = end - start
                    // A comma pads a row with complete zero bytes; keep odd nibble tails explicit.
                    if (value == '0' && end == rowHex.size && start % 2 == 0) {
                        append(',')
                    } else if (count < 3) {
                        repeat(count) { append(value) }
                    } else {
                        var remaining = count
                        while (remaining >= 400) { append('z'); remaining -= 400 }
                        if (remaining >= 20) { append('g' + (remaining / 20 - 1)); remaining %= 20 }
                        if (remaining > 0) append('G' + (remaining - 1))
                        append(value)
                    }
                    start = end
                }
            }
        }
    }
}
