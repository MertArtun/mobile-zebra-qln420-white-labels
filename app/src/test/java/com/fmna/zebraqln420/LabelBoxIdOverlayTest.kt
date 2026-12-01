package com.fmna.zebraqln420

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelBoxIdOverlayTest {
    @Test
    fun missingOrBlankBoxIdDoesNotCreateOverlay() {
        for (boxId in listOf(null, "", " ", "\t\r\n  ")) {
            assertNull(LabelBoxIdOverlay.create(boxId, 812, 1218))
        }
    }

    @Test
    fun boxIdKeepsLeadingZerosAndFitsOnOneLogicalLine() {
        val overlay = requireNotNull(LabelBoxIdOverlay.create(" \t00123\r\n\t 00456  ", 812, 1218))
        assertEquals("Box ID: 00123 00456", overlay.text)
    }

    @Test
    fun fullBoxIdIsRetainedForRendering() {
        val boxId = "000" + "1234567890".repeat(10)
        val overlay = requireNotNull(LabelBoxIdOverlay.create(boxId, 203, 203))
        assertEquals("Box ID: $boxId", overlay.text)
    }

    @Test
    fun standardPaperPlacesBoxIdAtLowerRight() {
        val overlay = requireNotNull(LabelBoxIdOverlay.create("00123", 812, 1218))
        assertEquals(796f, overlay.right, 0f)
        assertEquals(1208f, overlay.bottom, 0f)
        assertEquals(26f, overlay.textSize, 0f)
        assertEquals(780f, overlay.maxTextWidth, 0f)
        assertEquals(32f, overlay.maxTextHeight, 0f)
        assertOverlayInsidePaper(overlay, 812, 1218)
    }

    @Test
    fun minimumPrinterStockAndTinyPreviewTargetsKeepTextInsidePaper() {
        for ((width, height) in listOf(203 to 203, 203 to 2436, 812 to 203, 40 to 40, 1 to 4)) {
            val overlay = requireNotNull(LabelBoxIdOverlay.create("00123", width, height))
            assertOverlayInsidePaper(overlay, width, height)
        }
    }

    private fun assertOverlayInsidePaper(overlay: LabelBoxIdOverlay, width: Int, height: Int) {
        assertTrue(overlay.right > 0 && overlay.right <= width)
        assertTrue(overlay.bottom > 0 && overlay.bottom <= height)
        assertTrue(overlay.textSize > 0)
        assertTrue(overlay.maxTextWidth > 0 && overlay.maxTextWidth <= overlay.right)
        assertTrue(overlay.maxTextHeight > 0 && overlay.maxTextHeight <= overlay.bottom)
    }
}
