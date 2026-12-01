package com.fmna.zebraqln420

import org.junit.Assert.*
import org.junit.Test
import java.util.Random

class ZplRasterEncoderTest {
    @Test fun preservesLuminanceThresholdAndBitOrder() {
        val pixels = intArrayOf(0xffff0000.toInt(), 0xff00ff00.toInt(), 0xff0000ff.toInt(), -1,
            0xffaaaaaa.toInt(), 0xffa9a9a9.toInt(), 0xff000000.toInt(), -1)
        assertArrayEquals(byteArrayOf(0xe6.toByte()), ZplRasterEncoder.pack(pixels, 8, 1))
    }

    @Test fun partialBytesHaveWhitePaddingAndRowsDoNotOverlap() {
        val pixels = IntArray(18) { -1 }.apply { this[0] = 0; this[8] = 0; this[10] = 0 }
        assertArrayEquals(byteArrayOf(0x80.toByte(), 0x80.toByte(), 0x40, 0), ZplRasterEncoder.pack(pixels, 9, 2))
    }

    @Test fun documentedFortyNibbleRepeatUsesLowercaseH() {
        assertEquals("hB", ZplRasterEncoder.encodeRows(ByteArray(20) { 0xbb.toByte() }, 20))
    }

    @Test fun runLengthsCrossBothCountAlphabetsAndFourHundredWithoutLoss() {
        listOf(3, 19, 20, 21, 39, 40, 399, 400, 401, 419, 420, 800, 801).forEach { count ->
            val raw = ByteArray((count + 1) / 2) { 0xbb.toByte() }
            if (count % 2 != 0) raw[raw.lastIndex] = 0xb0.toByte()
            val encoded = ZplRasterEncoder.encodeRows(raw, raw.size)
            assertArrayEquals("count=$count, encoded=$encoded", raw, decode(encoded, raw.size, 1))
        }
    }

    @Test fun zeroPaddingStartsOnlyOnByteBoundary() {
        assertEquals("12,", ZplRasterEncoder.encodeRows(byteArrayOf(0x12, 0, 0), 3))
        assertEquals("1I0", ZplRasterEncoder.encodeRows(byteArrayOf(0x10, 0), 2))
        assertEquals(",", ZplRasterEncoder.encodeRows(ByteArray(102), 102))
    }

    @Test fun repeatedRowsAndWhiteRowsExpandExactly() {
        val raw = byteArrayOf(0xab.toByte(), 0xcd.toByte(), 0xab.toByte(), 0xcd.toByte(), 0, 0, 0, 0)
        val encoded = ZplRasterEncoder.encodeRows(raw, 2)
        assertEquals("ABCD:,:", encoded)
        assertArrayEquals(raw, decode(encoded, 2, 4))
    }

    @Test fun firstRowOfNewFieldNeverReferencesThePreviousField() {
        val raw = ByteArray(20) { 0x55 }
        val secondField = ZplRasterEncoder.encodeRows(raw, 2, 5, 5)
        assertFalse(secondField.startsWith(':'))
        assertArrayEquals(raw.copyOfRange(10, 20), decode(secondField, 2, 5))
    }

    @Test fun randomImagesRoundTripIncludingAllPossibleByteValues() {
        val random = Random(7)
        for (bytesPerRow in listOf(1, 2, 3, 17, 102, 257)) {
            repeat(12) {
                val raw = ByteArray(bytesPerRow * 31).also(random::nextBytes)
                val encoded = ZplRasterEncoder.encodeRows(raw, bytesPerRow)
                assertArrayEquals(raw, decode(encoded, bytesPerRow, 31))
                assertTrue("Compression must not expand random data", encoded.length <= raw.size * 2)
            }
        }
        val allValues = ByteArray(256) { it.toByte() }
        assertArrayEquals(allValues, decode(ZplRasterEncoder.encodeRows(allValues, 256), 256, 1))
    }

    @Test fun fullFourBySixLabelFitsDocumentedFieldLimitWithoutLosingBottomRows() {
        val width = 812
        val height = 1218
        val pixels = IntArray(width * height) { index ->
            if ((index / width) % 11 == 0 || (index % width) % 7 == 0) 0xff000000.toInt() else -1
        }
        val zpl = ZplRasterEncoder.label(pixels, width, height)
        val fields = Regex("\\^FO0,(\\d+)\\^GFA,(\\d+),(\\d+),(\\d+),([^\\^]+)\\^FS").findAll(zpl).toList()
        assertEquals(2, fields.size)
        val restored = ArrayList<Byte>()
        fields.forEach { field ->
            val y = field.groupValues[1].toInt()
            val byteCount = field.groupValues[2].toInt()
            val bytesPerRow = field.groupValues[4].toInt()
            assertTrue(byteCount in 1..99_999)
            assertEquals(byteCount, field.groupValues[3].toInt())
            assertEquals(102, bytesPerRow)
            assertEquals(restored.size / bytesPerRow, y)
            restored.addAll(decode(field.groupValues[5], bytesPerRow, byteCount / bytesPerRow).toList())
        }
        assertEquals(124_236, restored.size)
        assertArrayEquals(referencePack(pixels, width, height), restored.toByteArray())
        assertTrue(zpl.contains("^PW812\r\n^LL1218\r\n^LH0,0\r\n^LT0\r\n^LS0\r\n"))
    }

    @Test fun preparingOnceStillAllowsDifferentCopyCounts() {
        val prepared = ZplRasterEncoder.prepare(intArrayOf(-1, 0, -1), 3, 1)
        val once = prepared.zpl(0)
        val many = prepared.zpl(99)
        assertTrue(once.endsWith("^PQ1\r\n^XZ\r\n"))
        assertTrue(many.endsWith("^PQ20\r\n^XZ\r\n"))
        assertEquals(once.substringBefore("^PQ"), many.substringBefore("^PQ"))
    }

    @Test fun barcodeLikeFourBySixLabelTransfersLessDataWithIdenticalPixels() {
        val width = 812
        val height = 1218
        val pixels = IntArray(width * height) { index ->
            val x = index % width
            val y = index / width
            val black = x in 70..740 && ((y in 170..340 && x % 11 < 4) ||
                (y in 800..1000 && x % 17 < 6) || (y in 440..740 && y % 24 < 5 && x % 9 < 6))
            if (black) 0xff000000.toInt() else -1
        }
        val raw = referencePack(pixels, width, height)
        val compressed = ZplRasterEncoder.encodeRows(raw, 102)
        assertArrayEquals(raw, decode(compressed, 102, height))
        assertTrue(compressed.length < raw.size * 2 / 4)
        println("Synthetic 4x6 raster: ASCII hex=${raw.size * 2} bytes, lossless compressed=${compressed.length} bytes")
    }

    /** Independent decoder implementing the printer's ASCII-hex byte stream, including row operators. */
    private fun decode(encoded: String, bytesPerRow: Int, rows: Int): ByteArray {
        val hex = StringBuilder()
        val rowWidth = bytesPerRow * 2
        var count = 0
        for (character in encoded) {
            when (character) {
                in 'G'..'Y' -> count += character - 'G' + 1
                in 'g'..'z' -> count += (character - 'g' + 1) * 20
                in '0'..'9', in 'A'..'F' -> {
                    repeat(if (count == 0) 1 else count) { hex.append(character) }
                    count = 0
                }
                ',' -> {
                    assertEquals(0, count)
                    repeat(rowWidth - hex.length % rowWidth) { hex.append('0') }
                }
                ':' -> {
                    assertEquals(0, count)
                    assertTrue(hex.length >= rowWidth && hex.length % rowWidth == 0)
                    hex.append(hex.substring(hex.length - rowWidth))
                }
                else -> fail("Unexpected compressed character $character")
            }
        }
        assertEquals(0, count)
        assertEquals(rowWidth * rows, hex.length)
        return ByteArray(hex.length / 2) { index -> hex.substring(index * 2, index * 2 + 2).toInt(16).toByte() }
    }

    /** Previous pixel/byte algorithm, used as a regression oracle for the resulting printed dots. */
    private fun referencePack(pixels: IntArray, width: Int, height: Int): ByteArray {
        val data = ByteArray((width + 7) / 8 * height)
        for (y in 0 until height) for (x in 0 until width) {
            val pixel = pixels[y * width + x]
            val red = (pixel shr 16) and 255
            val green = (pixel shr 8) and 255
            val blue = pixel and 255
            if ((red * 299 + green * 587 + blue * 114) / 1000 < 170) {
                val index = y * ((width + 7) / 8) + x / 8
                data[index] = (data[index].toInt() or (0x80 shr (x % 8))).toByte()
            }
        }
        return data
    }
}
