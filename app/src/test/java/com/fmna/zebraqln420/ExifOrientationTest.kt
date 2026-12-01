package com.fmna.zebraqln420

import org.junit.Assert.assertEquals
import org.junit.Test

class ExifOrientationTest {
    @Test
    fun `every orientation displays an asymmetric image with the correct pixel order`() {
        val expected = mapOf(
            1 to listOf("ABC", "DEF"),
            2 to listOf("CBA", "FED"),
            3 to listOf("FED", "CBA"),
            4 to listOf("DEF", "ABC"),
            5 to listOf("AD", "BE", "CF"),
            6 to listOf("DA", "EB", "FC"),
            7 to listOf("FC", "EB", "DA"),
            8 to listOf("CF", "BE", "AD")
        )
        expected.forEach { (orientation, rows) ->
            assertEquals("EXIF orientation $orientation", rows, display(orientation))
        }
    }

    @Test
    fun `missing or unsupported orientation leaves the image unchanged`() {
        listOf(0, -1, 9, Int.MAX_VALUE).forEach { orientation ->
            assertEquals(listOf("ABC", "DEF"), display(orientation))
        }
    }

    private fun display(orientation: Int): List<String> {
        val transform = ExifOrientation.transform(orientation)
        val pixels = listOf("ABC", "DEF").flatMapIndexed { y, row ->
            row.mapIndexed { x, pixel ->
                Triple(transform.xx * x + transform.xy * y, transform.yx * x + transform.yy * y, pixel)
            }
        }
        val left = pixels.minOf { it.first }
        val top = pixels.minOf { it.second }
        val width = pixels.maxOf { it.first } - left + 1
        val height = pixels.maxOf { it.second } - top + 1
        val result = Array(height) { CharArray(width) { '.' } }
        pixels.forEach { (x, y, pixel) ->
            result[y - top][x - left] = pixel
        }
        return result.map { String(it) }
    }
}
