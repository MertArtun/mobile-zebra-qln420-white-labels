package com.fmna.zebraqln420

/** The linear part of the transform from stored pixels to their EXIF display orientation. */
internal object ExifOrientation {
    data class Transform(val xx: Int, val xy: Int, val yx: Int, val yy: Int) {
        val isIdentity: Boolean get() = xx == 1 && xy == 0 && yx == 0 && yy == 1
    }

    fun transform(orientation: Int): Transform = when (orientation) {
        2 -> Transform(-1, 0, 0, 1) // Mirror horizontally.
        3 -> Transform(-1, 0, 0, -1) // Rotate 180 degrees.
        4 -> Transform(1, 0, 0, -1) // Mirror vertically.
        5 -> Transform(0, 1, 1, 0) // Transpose.
        6 -> Transform(0, -1, 1, 0) // Rotate 90 degrees clockwise.
        7 -> Transform(0, -1, -1, 0) // Transverse.
        8 -> Transform(0, 1, -1, 0) // Rotate 270 degrees clockwise.
        else -> Transform(1, 0, 0, 1)
    }
}
