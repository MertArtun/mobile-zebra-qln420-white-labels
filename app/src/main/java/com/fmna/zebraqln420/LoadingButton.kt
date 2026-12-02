package com.fmna.zebraqln420

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.animation.LinearInterpolator
import androidx.appcompat.widget.AppCompatButton

/** A real button: disabled while busy, with an animated indicator inside it. */
class LoadingButton(context: Context) : AppCompatButton(context) {
    private val indicator = object : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f * resources.displayMetrics.density
            strokeCap = Paint.Cap.ROUND
        }
        var angle = 0f
        override fun draw(canvas: Canvas) {
            paint.color = currentTextColor
            val rect = RectF(bounds)
            rect.inset(paint.strokeWidth, paint.strokeWidth)
            canvas.drawArc(rect, angle, 270f, false, paint)
        }
        override fun setAlpha(alpha: Int) { paint.alpha = alpha }
        override fun setColorFilter(filter: ColorFilter?) { paint.colorFilter = filter }
        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }
    private val animation = ValueAnimator.ofFloat(0f, 360f).apply {
        duration = 900
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            indicator.angle = it.animatedValue as Float
            indicator.invalidateSelf()
        }
    }
    private var loading = false

    fun setLoading(value: Boolean, label: String) {
        loading = value
        isEnabled = !value
        text = label
        compoundDrawablePadding = (8 * resources.displayMetrics.density).toInt()
        val size = (18 * resources.displayMetrics.density).toInt()
        indicator.setBounds(0, 0, size, size)
        setCompoundDrawablesRelative(if (value) indicator else null, null, null, null)
        if (value && isAttachedToWindow) {
            if (!animation.isStarted) animation.start()
        } else animation.cancel()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (loading && !animation.isStarted) animation.start()
    }

    override fun onDetachedFromWindow() {
        animation.cancel()
        super.onDetachedFromWindow()
    }
}
