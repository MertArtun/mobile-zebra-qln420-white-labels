package com.fmna.zebraqln420

/** Text drawn directly on the carrier label, without reserving space or changing its placement. */
internal data class LabelBoxIdOverlay(
    val text: String,
    val right: Float,
    val bottom: Float,
    val textSize: Float,
    val maxTextWidth: Float,
    val maxTextHeight: Float
) {
    companion object {
        fun create(boxId: String?, paperWidth: Int, paperHeight: Int): LabelBoxIdOverlay? {
            require(paperWidth > 0 && paperHeight > 0)
            val id = boxId?.trim()?.replace(Regex("\\s+"), " ").orEmpty()
            if (id.isBlank()) return null
            // Profiles are at least 203 dots; scale text down only for smaller preview targets.
            val scale = minOf(1f, paperWidth / 203f, paperHeight / 203f)
            val sideMargin = minOf(16f * scale, paperWidth / 8f)
            return LabelBoxIdOverlay(
                text = "Box ID: $id",
                right = paperWidth - sideMargin,
                bottom = paperHeight - 10f * scale,
                textSize = 26f * scale,
                maxTextWidth = paperWidth - sideMargin * 2,
                maxTextHeight = 32f * scale
            )
        }
    }
}
