package com.fmna.zebraqln420

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.random.Random

class LabelLayoutTest {
    @Test
    fun fourBySixFillsExactlyOneLabel() {
        val fit = LabelLayout.fit(1200, 1800)
        assertEquals(812.0, 1200 * fit.scale, 0.000001)
        assertEquals(1218.0, 1800 * fit.scale, 0.000001)
        assertEquals(0.0, fit.left, 0.000001)
        assertEquals(0.0, fit.top, 0.000001)
    }

    @Test
    fun tallSourceShrinksHorizontallyInsteadOfClippingOrStretching() {
        val fit = LabelLayout.fit(812, 2000)
        assertEquals(1218.0, 2000 * fit.scale, 0.000001)
        assertTrue(812 * fit.scale < LabelLayout.WIDTH)
        assertEquals((812 - 812 * fit.scale) / 2, fit.left, 0.000001)
        assertEquals(0.0, fit.top, 0.000001)
    }

    @Test
    fun landscapeRotatesToFillPortraitStock() {
        val fit = LabelLayout.fit(1800, 1200)
        assertEquals(90, fit.rotationDegrees)
        assertEquals(812.0, 1200 * fit.scale, 0.000001)
        assertEquals(1218.0, 1800 * fit.scale, 0.000001)
        assertEquals(0.0, fit.left, 0.000001)
        assertEquals(0.0, fit.top, 0.000001)
    }

    @Test
    fun customPortraitPaperCentersTheCompleteLabel() {
        val fit = LabelLayout.fit(1200, 1800, targetWidth = 600, targetHeight = 1000)
        assertEquals(0.5, fit.scale, 0.000001)
        assertEquals(600.0, 1200 * fit.scale, 0.000001)
        assertEquals(900.0, 1800 * fit.scale, 0.000001)
        assertEquals(0.0, fit.left, 0.000001)
        assertEquals(50.0, fit.top, 0.000001)
    }

    @Test
    fun customLandscapePaperUsesItsOwnHeightLimit() {
        val fit = LabelLayout.fit(1800, 1200, targetWidth = 400, targetHeight = 240)
        assertEquals(0.2, fit.scale, 0.000001)
        assertEquals(360.0, 1800 * fit.scale, 0.000001)
        assertEquals(240.0, 1200 * fit.scale, 0.000001)
        assertEquals(20.0, fit.left, 0.000001)
        assertEquals(0.0, fit.top, 0.000001)
    }

    @Test
    fun realLandscapeDhlPageFillsPortraitStockWithClockwiseRotation() {
        val fit = LabelLayout.fit(621, 399)
        assertEquals(90, fit.rotationDegrees)
        assertEquals(782.5797101449275, 399 * fit.scale, 0.000001)
        assertEquals(1218.0, 621 * fit.scale, 0.000001)
        assertEquals(14.71014492753625, fit.left, 0.000001)
        assertEquals(0.0, fit.top, 0.000001)

        val matrix = fit.matrixValues()
        // Clockwise: the source's left edge becomes the output's top edge.
        assertPoint(fit.left + 399 * fit.scale, fit.top, transform(matrix, 0, 0))
        assertPoint(fit.left + 399 * fit.scale, fit.top + 621 * fit.scale, transform(matrix, 621, 0))
        assertPoint(fit.left, fit.top + 621 * fit.scale, transform(matrix, 621, 399))
        assertPoint(fit.left, fit.top, transform(matrix, 0, 399))
        assertPlacedInside(621, 399, 812, 1218, fit)
    }

    @Test
    fun portraitPagesAreNotRotatedAgain() {
        val fit = LabelLayout.fit(399, 621)
        assertEquals(0, fit.rotationDegrees)
        assertEquals(1218.0, 621 * fit.scale, 0.000001)
        assertPoint(fit.left, fit.top, transform(fit.matrixValues(), 0, 0))
        assertPoint(fit.left + 399 * fit.scale, fit.top + 621 * fit.scale, transform(fit.matrixValues(), 399, 621))
        assertPlacedInside(399, 621, 812, 1218, fit)
    }

    @Test
    fun landscapeOrSquarePaperAndSquareSourceDoNotTriggerRotation() {
        for ((width, height) in listOf(812 to 600, 812 to 812)) {
            val fit = LabelLayout.fit(621, 399, width, height)
            assertEquals(0, fit.rotationDegrees)
            assertPlacedInside(621, 399, width, height, fit)
        }
        val square = LabelLayout.fit(600, 600)
        assertEquals(0, square.rotationDegrees)
        assertPlacedInside(600, 600, 812, 1218, square)
    }

    @Test
    fun clockwiseRotationUsesConfiguredTargetDimensions() {
        val fit = LabelLayout.fit(621, 399, 406, 609)
        assertEquals(90, fit.rotationDegrees)
        assertEquals(609.0, 621 * fit.scale, 0.000001)
        assertEquals(391.28985507246375, 399 * fit.scale, 0.000001)
        assertPlacedInside(621, 399, 406, 609, fit)
    }

    @Test
    fun productionMatrixPreservesAllCornersAndUniformScaleAcrossDimensions() {
        val random = Random(420)
        repeat(1500) {
            val sourceWidth = random.nextInt(1, 15001)
            val sourceHeight = random.nextInt(1, 15001)
            val targetWidth = random.nextInt(203, 833)
            val targetHeight = random.nextInt(203, 2437)
            val fit = LabelLayout.fit(sourceWidth, sourceHeight, targetWidth, targetHeight)
            val expectedRotation = if (sourceWidth > sourceHeight && targetHeight > targetWidth) 90 else 0
            assertEquals(expectedRotation, fit.rotationDegrees)
            assertPlacedInside(sourceWidth, sourceHeight, targetWidth, targetHeight, fit)
        }
    }

    @Test
    fun allCornersRemainInsidePaperAndScaleIsUniform() {
        for ((targetWidth, targetHeight) in listOf(812 to 1218, 406 to 609, 600 to 400)) {
            for (width in listOf(1, 72, 288, 612, 812, 1800, 10000)) {
                for (height in listOf(1, 240, 432, 792, 1218, 2000, 10000)) {
                    val fit = LabelLayout.fit(width, height, targetWidth, targetHeight)
                    val placedWidth = if (fit.rotationDegrees == 90) height else width
                    val placedHeight = if (fit.rotationDegrees == 90) width else height
                    assertTrue(fit.left >= -0.000001)
                    assertTrue(fit.top >= -0.000001)
                    assertTrue(fit.left + placedWidth * fit.scale <= targetWidth + 0.000001)
                    assertTrue(fit.top + placedHeight * fit.scale <= targetHeight + 0.000001)
                    // Contain-fit must use all available space along at least one axis.
                    assertTrue(fit.left < 0.000001 || fit.top < 0.000001)
                    assertPlacedInside(width, height, targetWidth, targetHeight, fit)
                }
            }
        }
    }

    @Test
    fun rejectsNonPositiveSourceDimensions() {
        for ((width, height) in listOf(0 to 100, 100 to 0, -1 to 100, 100 to -1)) {
            assertThrows(IllegalArgumentException::class.java) { LabelLayout.fit(width, height) }
        }
    }

    @Test
    fun rejectsNonPositivePaperDimensions() {
        for ((width, height) in listOf(0 to 100, 100 to 0, -1 to 100, 100 to -1)) {
            assertThrows(IllegalArgumentException::class.java) { LabelLayout.fit(812, 1218, width, height) }
        }
    }

    private fun transform(matrix: FloatArray, x: Int, y: Int): Pair<Double, Double> =
        (matrix[0].toDouble() * x + matrix[1].toDouble() * y + matrix[2]) to
            (matrix[3].toDouble() * x + matrix[4].toDouble() * y + matrix[5])

    private fun assertPoint(x: Double, y: Double, actual: Pair<Double, Double>) {
        assertEquals(x, actual.first, 0.001)
        assertEquals(y, actual.second, 0.001)
    }

    private fun assertPlacedInside(sourceWidth: Int, sourceHeight: Int, targetWidth: Int, targetHeight: Int, fit: LabelLayout.Placement) {
        val matrix = fit.matrixValues()
        val corners = listOf(0 to 0, sourceWidth to 0, sourceWidth to sourceHeight, 0 to sourceHeight)
            .map { (x, y) -> transform(matrix, x, y) }
        corners.forEach { (x, y) ->
            assertTrue("Corner x=$x exceeds $targetWidth-dot paper", x >= -0.001 && x <= targetWidth + 0.001)
            assertTrue("Corner y=$y exceeds $targetHeight-dot paper", y >= -0.001 && y <= targetHeight + 0.001)
        }
        val minimumX = corners.minOf { it.first }
        val maximumX = corners.maxOf { it.first }
        val minimumY = corners.minOf { it.second }
        val maximumY = corners.maxOf { it.second }
        assertEquals(fit.left, minimumX, 0.001)
        assertEquals(fit.top, minimumY, 0.001)
        assertEquals(minimumX, targetWidth - maximumX, 0.001)
        assertEquals(minimumY, targetHeight - maximumY, 0.001)
        assertTrue(minimumX < 0.001 || minimumY < 0.001)

        val horizontalScale = hypot(matrix[0].toDouble(), matrix[3].toDouble())
        val verticalScale = hypot(matrix[1].toDouble(), matrix[4].toDouble())
        assertEquals(fit.scale, horizontalScale, maxOf(0.000001, fit.scale * 0.0000001))
        assertEquals(horizontalScale, verticalScale, 0.000001)
        // Perpendicular axes and a positive determinant exclude skew and mirror transforms.
        assertEquals(0.0, matrix[0].toDouble() * matrix[1] + matrix[3].toDouble() * matrix[4], 0.000001)
        assertTrue(matrix[0].toDouble() * matrix[4] - matrix[1].toDouble() * matrix[3] > 0)
        assertEquals(0f, matrix[6], 0f)
        assertEquals(0f, matrix[7], 0f)
        assertEquals(1f, matrix[8], 0f)
    }
}
