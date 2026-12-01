package com.fmna.zebraqln420

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.*
import org.junit.Test

class ZplLabelBuilderTest {
    @Test
    fun printedRasterDecodesToTheOriginalPackageIdWithEitherReaderMode() {
        val ids = listOf("109983", "111422", "000123", "64529", "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".repeat(3).take(80))
        for (boxId in ids) {
            val zpl = ZplLabelBuilder.qrLabel(boxId)
            val field = readGraphic(zpl)
            assertEquals(boxId, decodeQr(field, pure = false))
            assertEquals(boxId, decodeQr(field, pure = true))
            assertEquals(boxId, readText(zpl).value)
        }
    }

    @Test
    fun sixDigitQrIsLargeAndHasFourModulesOfQuietSpaceOnEverySide() {
        val field = readGraphic(ZplLabelBuilder.qrLabel("111422"))
        val bounds = field.matrix.enclosingRectangle
        assertNotNull(bounds)
        val left = bounds[0]
        val top = bounds[1]
        val blackWidth = bounds[2]
        val blackHeight = bounds[3]
        // The old 21-module QR at magnification 10 was only 210 dots (26 mm).
        assertTrue("Printed QR should be about 70 mm wide", blackWidth in 550..650)
        assertEquals(blackWidth, blackHeight)

        // The top edge of the first finder pattern contains seven black modules.
        var finderWidth = 0
        while (left + finderWidth < field.width && field.matrix[left + finderWidth, top]) finderWidth++
        assertEquals(0, finderWidth % 7)
        val moduleSize = finderWidth / 7
        assertTrue(moduleSize > 0)
        val quietSpace = 4 * moduleSize
        assertTrue(left >= quietSpace)
        assertTrue(top >= quietSpace)
        assertTrue(field.width - left - blackWidth >= quietSpace)
        assertTrue(field.height - top - blackHeight >= quietSpace)
    }

    @Test
    fun largeQrAndReadableBoxIdStayInsideOneFourBySixLabel() {
        val zpl = ZplLabelBuilder.qrLabel("109983")
        val width = Regex("\\^PW(\\d+)").find(zpl)!!.groupValues[1].toInt()
        val height = Regex("\\^LL(\\d+)").find(zpl)!!.groupValues[1].toInt()
        assertEquals(812, width)
        assertEquals(1218, height)
        val field = readGraphic(zpl)
        assertTrue(field.x >= 0 && field.y >= 0)
        assertTrue(field.x + field.width <= width)
        assertTrue(field.y + field.height <= height)
        assertEquals(width - field.x - field.width, field.x)

        val text = readText(zpl)
        assertEquals("109983", text.value)
        assertTrue("Box ID must stay below the QR quiet zone", text.y >= field.y + field.height)
        assertTrue("Box ID should be readable at a distance", text.fontHeight >= 140)
        assertTrue(text.x >= 0 && text.x + text.width <= width)
        assertTrue(text.y + text.fontHeight <= height)
        assertFalse("Do not rely on printer QR magnification support", zpl.contains("^BQ"))
    }

    @Test
    fun printedGraphicIsCompressedAndWithinThePrinterFieldLimit() {
        val zpl = ZplLabelBuilder.qrLabel("111422")
        val field = readGraphic(zpl)
        assertTrue(field.rawBytes.size in 1..99_999)
        assertTrue("QR should keep Bluetooth transfer compact", field.encoded.length < field.rawBytes.size / 4)
    }

    @Test
    fun unsafeControlCharactersAreSanitizedIdenticallyInQrAndText() {
        val zpl = ZplLabelBuilder.qrLabel("00^12~34" + "A".repeat(100))
        val expected = ("00 12 34" + "A".repeat(100)).take(80)
        assertEquals(expected, decodeQr(readGraphic(zpl), pure = false))
        assertEquals(expected, readText(zpl).value)
    }

    @Test
    fun packageQrResetsPreviousJobOffsetsBeforeDrawing() {
        val zpl = ZplLabelBuilder.qrLabel("64529")
        val firstField = zpl.indexOf("^FO")
        listOf("^LH0,0", "^LT0", "^LS0").forEach { reset ->
            assertTrue(zpl.indexOf(reset) in 0 until firstField)
        }
    }

    @Test
    fun packageQrKeepsCopyCountWithinOneAndTwenty() {
        assertTrue(ZplLabelBuilder.qrLabel("64529", 0).contains("^PQ1\r\n"))
        assertTrue(ZplLabelBuilder.qrLabel("64529", 3).contains("^PQ3\r\n"))
        assertTrue(ZplLabelBuilder.qrLabel("64529", 99).contains("^PQ20\r\n"))
    }

    @Test
    fun customTwoByThreeAndFourByFourLabelsDecodeAndStayOnThePaper() {
        val profiles = listOf(
            PrinterSettings(widthDots = 406, heightDots = 609),
            PrinterSettings(widthDots = 812, heightDots = 812)
        )
        for (settings in profiles) {
            for (boxId in listOf("000123", "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".repeat(3).take(80))) {
                val zpl = ZplLabelBuilder.qrLabel(boxId, settings = settings)
                assertTrue(zpl.contains("^PW${settings.widthDots}\r\n"))
                assertTrue(zpl.contains("^LL${settings.heightDots}\r\n"))
                val field = readGraphic(zpl)
                assertEquals(boxId, decodeQr(field, pure = false))
                assertEquals(boxId, decodeQr(field, pure = true))
                assertTrue(field.x >= 0 && field.y >= 0)
                assertTrue(field.x + field.width <= settings.widthDots)
                assertTrue(field.y + field.height <= settings.heightDots)
                assertTrue(kotlin.math.abs(settings.widthDots - field.x - field.width - field.x) <= 1)
                val text = readText(zpl)
                assertEquals(boxId, text.value)
                assertTrue(text.y >= field.y + field.height)
                assertTrue(text.x >= 0 && text.x + text.width <= settings.widthDots)
                assertTrue(text.fontHeight > 0 && text.y + text.fontHeight <= settings.heightDots)
            }
        }
    }

    @Test
    fun warehouseTestLabelUsesConfiguredPaperAndFitsAllFields() {
        val profiles = listOf(
            PrinterSettings(),
            PrinterSettings(widthDots = 406, heightDots = 609),
            PrinterSettings(widthDots = 812, heightDots = 812),
            PrinterSettings(widthDots = 203, heightDots = 203)
        )
        for (settings in profiles) {
            val zpl = ZplLabelBuilder.testLabel("My Zebra", settings)
            assertTrue(zpl.contains("^PW${settings.widthDots}\r\n"))
            assertTrue(zpl.contains("^LL${settings.heightDots}\r\n"))
            val textFields = Regex("\\^FO(\\d+),(\\d+)\\^A0N,(\\d+),(\\d+)\\^FB(\\d+),1,0,L").findAll(zpl).toList()
            assertEquals(5, textFields.size)
            textFields.forEach { field ->
                val groups = field.groupValues
                assertTrue(groups[1].toInt() + groups[5].toInt() <= settings.widthDots)
                assertTrue(groups[2].toInt() + groups[3].toInt() <= settings.heightDots)
            }
            val barcode = Regex("\\^FO(\\d+),(\\d+)\\^BY(\\d+),2,(\\d+)\\^BCN,(\\d+),Y,N,N\\^FD([^\\^]+)\\^FS").find(zpl)!!.groupValues
            val moduleWidth = barcode[3].toInt()
            // Code 128 subset B: one module sequence per character plus start/check/stop.
            val maximumPatternWidth = (11 * (barcode[6].length + 2) + 13) * moduleWidth
            assertTrue(moduleWidth >= 1)
            assertTrue(barcode[1].toInt() + maximumPatternWidth <= settings.widthDots)
            assertTrue(barcode[2].toInt() + barcode[5].toInt() <= settings.heightDots)
        }
    }

    private data class PrintedGraphic(
        val x: Int,
        val y: Int,
        val width: Int,
        val height: Int,
        val encoded: String,
        val rawBytes: ByteArray,
        val matrix: BitMatrix
    )

    private data class PrintedText(val x: Int, val y: Int, val fontHeight: Int, val width: Int, val value: String)

    private fun readText(zpl: String): PrintedText {
        val match = Regex("\\^FO(\\d+),(\\d+)\\^A0N,(\\d+),(\\d+)\\^FB(\\d+),1,0,C\\^FD([^\\^]*)\\^FS").find(zpl)
        assertNotNull("Expected a centered human-readable Box ID", match)
        val groups = match!!.groupValues
        return PrintedText(groups[1].toInt(), groups[2].toInt(), groups[3].toInt(), groups[5].toInt(), groups[6])
    }

    private fun readGraphic(zpl: String): PrintedGraphic {
        val fields = Regex("\\^FO(\\d+),(\\d+)\\^GFA,(\\d+),(\\d+),(\\d+),([^\\^]+)\\^FS").findAll(zpl).toList()
        assertEquals("Expected one portable QR graphics field", 1, fields.size)
        val groups = fields.single().groupValues
        val byteCount = groups[3].toInt()
        val bytesPerRow = groups[5].toInt()
        assertEquals(byteCount, groups[4].toInt())
        assertEquals(0, byteCount % bytesPerRow)
        val width = bytesPerRow * 8
        val height = byteCount / bytesPerRow
        val raw = decompressGraphic(groups[6], bytesPerRow, height)
        val matrix = BitMatrix(width, height)
        for (y in 0 until height) for (x in 0 until width) {
            if ((raw[y * bytesPerRow + x / 8].toInt() and (0x80 ushr (x % 8))) != 0) matrix.set(x, y)
        }
        return PrintedGraphic(groups[1].toInt(), groups[2].toInt(), width, height, groups[6], raw, matrix)
    }

    private fun decodeQr(field: PrintedGraphic, pure: Boolean): String {
        val pixels = IntArray(field.width * field.height) { index ->
            if (field.matrix[index % field.width, index / field.width]) 0xff000000.toInt() else 0xffffffff.toInt()
        }
        val bitmap = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(field.width, field.height, pixels)))
        val hints = mutableMapOf<DecodeHintType, Any>(DecodeHintType.CHARACTER_SET to "UTF-8")
        if (pure) hints[DecodeHintType.PURE_BARCODE] = true
        return QRCodeReader().decode(bitmap, hints).text
    }

    /** Expand the actual printer command using the documented ASCII-hex row operators. */
    private fun decompressGraphic(encoded: String, bytesPerRow: Int, rows: Int): ByteArray {
        val nibbles = StringBuilder()
        val nibblesPerRow = bytesPerRow * 2
        var repeatCount = 0
        for (character in encoded) {
            when (character) {
                in 'G'..'Y' -> repeatCount += character - 'G' + 1
                in 'g'..'z' -> repeatCount += (character - 'g' + 1) * 20
                in '0'..'9', in 'A'..'F' -> {
                    repeat(if (repeatCount == 0) 1 else repeatCount) { nibbles.append(character) }
                    repeatCount = 0
                }
                ',' -> {
                    assertEquals(0, repeatCount)
                    repeat(nibblesPerRow - nibbles.length % nibblesPerRow) { nibbles.append('0') }
                }
                ':' -> {
                    assertEquals(0, repeatCount)
                    assertTrue(nibbles.length >= nibblesPerRow && nibbles.length % nibblesPerRow == 0)
                    nibbles.append(nibbles.substring(nibbles.length - nibblesPerRow))
                }
                else -> fail("Unexpected graphic character $character")
            }
        }
        assertEquals(0, repeatCount)
        assertEquals(nibblesPerRow * rows, nibbles.length)
        return ByteArray(nibbles.length / 2) { index -> nibbles.substring(index * 2, index * 2 + 2).toInt(16).toByte() }
    }
}
