package com.gzitools.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import com.gzitools.ui.Pal
import com.gzitools.ui.dp
import com.gzitools.ui.head

/**
 * Circular arc FPS gauge for the in-game overlay panel.
 */
class FpsGauge(ctx: Context) : View(ctx) {
    var fps: Int = -1
    var maxFps: Int = 120
    var note: String = ""

    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Pal.LINE
        strokeWidth = ctx.dp(7).toFloat()
    }
    private val fg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Pal.GREEN
        strokeWidth = ctx.dp(7).toFloat()
    }
    private val big = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Pal.TEXT
        textAlign = Paint.Align.CENTER
        typeface = ctx.head()
        textSize = ctx.dp(32).toFloat()
    }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Pal.MUTED
        textAlign = Paint.Align.CENTER
        typeface = ctx.head()
        textSize = ctx.dp(10).toFloat()
    }

    override fun onDraw(c: Canvas) {
        val pad = context.dp(9).toFloat()
        val size = minOf(width, height) - 2f * pad
        if (size <= 0f) return
        val l = (width - size) / 2f
        val t = (height - size) / 2f
        val rect = RectF(l, t, l + size, t + size)

        c.drawArc(rect, 135f, 270f, false, bg)
        if (fps > 0) {
            val ratio = (fps.toFloat() / maxFps.coerceAtLeast(1)).coerceIn(0f, 1f)
            fg.color = when {
                ratio >= 0.85f -> Pal.GREEN
                ratio >= 0.55f -> Pal.WARN
                else -> Pal.BAD
            }
            c.drawArc(rect, 135f, ratio * 270f, false, fg)
        }

        val cx = width / 2f
        val cy = height / 2f
        c.drawText("FPS", cx, cy - 0.28f * size, small)
        c.drawText(if (fps >= 0) fps.toString() else "--", cx, cy + context.dp(10), big)
        val status = when {
            fps < 0 -> note
            fps >= maxFps * 0.85f -> "ESTÁVEL"
            fps >= maxFps * 0.55f -> "OSCILANDO"
            else -> "QUEDA"
        }
        c.drawText(status, cx, cy + 0.36f * size, small)
    }
}
