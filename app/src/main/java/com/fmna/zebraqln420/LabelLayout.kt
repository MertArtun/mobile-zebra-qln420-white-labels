package com.fmna.zebraqln420

/** Carrier label placement, defaulting to 4 x 6 inch stock at the QLn420's 203 dpi. */
internal object LabelLayout {
    const val WIDTH = 812
    const val HEIGHT = 1218

    data class Placement(
        val scale: Double,
        val left: Double,
        val top: Double,
        val rotationDegrees: Int = 0,
        private val sourceHeight: Int = 0
    ) {
        /** Android Matrix values, mapping the original source directly onto the label. */
        fun matrixValues(): FloatArray = if (rotationDegrees == 90) {
            floatArrayOf(
                0f, -scale.toFloat(), (left + sourceHeight * scale).toFloat(),
                scale.toFloat(), 0f, top.toFloat(),
                0f, 0f, 1f
            )
        } else {
            floatArrayOf(
                scale.toFloat(), 0f, left.toFloat(),
                0f, scale.toFloat(), top.toFloat(),
                0f, 0f, 1f
            )
        }
    }

    /** Fit the complete carrier label; normalize landscape pages for portrait label stock. */
    fun fit(
        sourceWidth: Int,
        sourceHeight: Int,
        targetWidth: Int = WIDTH,
        targetHeight: Int = HEIGHT
    ): Placement {
        require(sourceWidth > 0 && sourceHeight > 0) { "Etiket boyutları geçersiz." }
        require(targetWidth > 0 && targetHeight > 0) { "Etiket kağıdı boyutları geçersiz." }
        val rotate = sourceWidth > sourceHeight && targetHeight > targetWidth
        val placedWidth = if (rotate) sourceHeight else sourceWidth
        val placedHeight = if (rotate) sourceWidth else sourceHeight
        val scale = minOf(targetWidth.toDouble() / placedWidth, targetHeight.toDouble() / placedHeight)
        return Placement(
            scale = scale,
            left = (targetWidth - placedWidth * scale) / 2,
            top = (targetHeight - placedHeight * scale) / 2,
            rotationDegrees = if (rotate) 90 else 0,
            sourceHeight = sourceHeight
        )
    }
}
