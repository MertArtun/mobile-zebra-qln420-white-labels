package com.fmna.zebraqln420

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View

/** Draw only the alignment marks. No warehouse photos or customer labels ship in the APK. */
@SuppressLint("ViewConstructor")
internal class StripGuide(context: Context, private val series: String) : View(context) {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val examples = listOf(series + "1 TOP", series + "1 END", series + "2 TOP", series + "2 END")

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val scale = minOf(width / 304f, height / 126f)
        canvas.translate((width - 304 * scale) / 2, 0f)
        canvas.scale(scale, scale)
        for (i in 0..2) {
            val x = 52f + 100f * i
            val color = if (i == 0) Color.rgb(4, 120, 87) else Color.rgb(185, 28, 28)
            ink.color = color
            ink.textSize = 20f
            ink.isFakeBoldText = true
            canvas.drawText(if (i == 0) "✓" else "×", x, 20f, ink)
            ink.isFakeBoldText = false
            ink.textSize = 12f
            for (row in 0..1) {
                val y = 25f + row * 50
                ink.color = color
                canvas.drawRoundRect(x - 43, y, x + 43, y + 46, 5f, 5f, ink)
                ink.color = Color.WHITE
                canvas.drawRoundRect(x - 41, y + 2, x + 41, y + 44, 4f, 4f, ink)
                if (i == 2 && row == 1) continue
                ink.color = Color.BLACK
                canvas.drawRect(x - 35, y + 5, x + 35, y + 6.5f, ink)
                canvas.drawText(examples[if (i == 1) row else row * 2], x, y + 18, ink)
                if (i == 1) continue
                canvas.drawText(examples[row * 2 + 1], x, y + 36, ink)
                canvas.drawRect(x - 35, y + 39, x + 35, y + 40.5f, ink)
            }
        }
    }
}
