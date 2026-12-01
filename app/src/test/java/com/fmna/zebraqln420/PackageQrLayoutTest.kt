package com.fmna.zebraqln420

import org.junit.Assert.*
import org.junit.Test

class PackageQrLayoutTest {
    @Test
    fun defaultGeometryPreservesTheLargeFourBySixQr() {
        val geometry = PackageQrLayout.geometry()
        assertEquals(812, geometry.width)
        assertEquals(1218, geometry.height)
        assertEquals(784, geometry.qrSize)
        assertEquals(14, geometry.qrLeft)
        assertEquals(40, geometry.qrTop)
        assertEquals(35, geometry.textLeft)
        assertEquals(840, geometry.textTop)
        assertEquals(742, geometry.textWidth)
        assertEquals(160, geometry.textHeight)
    }

    @Test
    fun smallerProfilesUseByteAlignedQrSquares() {
        assertEquals(392, PackageQrLayout.geometry(406, 609).qrSize)
        assertEquals(520, PackageQrLayout.geometry(812, 812).qrSize)
        for (width in listOf(203, 406, 812, 832)) {
            for (height in listOf(203, 609, 812, 1218, 2436)) {
                val geometry = PackageQrLayout.geometry(width, height)
                assertEquals(0, geometry.qrSize % 8)
                assertTrue(geometry.qrSize >= 128)
                assertTrue(geometry.qrLeft >= 0 && geometry.qrTop >= 0)
                assertTrue(geometry.qrLeft + geometry.qrSize <= width)
                assertTrue(geometry.qrTop + geometry.qrSize <= height)
                assertTrue(geometry.textTop >= geometry.qrTop + geometry.qrSize)
                assertTrue(geometry.textLeft >= 0 && geometry.textLeft + geometry.textWidth <= width)
                assertTrue(geometry.textTop + geometry.textHeight <= height)
            }
        }
    }

    @Test
    fun dynamicPackingPreservesEveryQrPixelIncludingPartialFinalBytes() {
        for (size in listOf(157, 392, 520, 784)) {
            val matrix = PackageQrLayout.matrix("000123", size)
            val bytes = PackageQrLayout.packed(matrix)
            val bytesPerRow = (size + 7) / 8
            assertEquals(bytesPerRow * size, bytes.size)
            for (y in 0 until size) for (x in 0 until bytesPerRow * 8) {
                val packedPixel = bytes[y * bytesPerRow + x / 8].toInt() and (0x80 ushr (x % 8)) != 0
                assertEquals(x < size && matrix[x, y], packedPixel)
            }
        }
    }

    @Test
    fun invalidOrUnreadablySmallPaperIsRejected() {
        for ((width, height) in listOf(0 to 1218, 812 to 0, -1 to 1218, 812 to -1, 50 to 50)) {
            assertThrows(IllegalArgumentException::class.java) { PackageQrLayout.geometry(width, height) }
        }
        assertThrows(IllegalArgumentException::class.java) { PackageQrLayout.matrix("123", 0) }
    }
}
