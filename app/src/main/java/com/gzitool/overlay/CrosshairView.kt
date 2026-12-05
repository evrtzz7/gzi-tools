package com.gzitools.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.RectF
import android.view.View
import com.gzitools.core.XhAssets
import com.gzitools.ui.dp

/**
 * Draws either built-in vector crosshairs (styles 0..7) or custom image crosshairs (style >= 100).
 */
class CrosshairView(ctx: Context) : View(ctx) {
    var style: Int = 0
    var sizeDp: Int = 60
    var colorIdx: Int = 0
    var alphaPct: Int = 100

    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val bp = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    override fun onDraw(c: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val half = minOf(context.dp(sizeDp) / 2f, (minOf(width, height) / 2f) - 2f)
        val col = COLORS[colorIdx.coerceIn(0, COLORS.lastIndex)]
        val a = ((alphaPct.coerceIn(25, 100) / 100f) * 255).toInt()

        if (style >= 100) {
            val bmp = XhAssets.all(context)[style] ?: return
            val scale = (half * 2f) / maxOf(bmp.width, bmp.height)
            val hw = (bmp.width * scale) / 2f
            val hh = (bmp.height * scale) / 2f
            bp.alpha = a
            bp.colorFilter = PorterDuffColorFilter(col, PorterDuff.Mode.SRC_IN)
            c.drawBitmap(bmp, null as Rect?, RectF(cx - hw, cy - hh, cx + hw, cy + hh), bp)
            return
        }

        val sw = context.dp(2).toFloat()
        for (pass in 0..1) {
            if (pass == 0) {
                p.color = Color.argb((a * 0.78f).toInt(), 0, 0, 0)
                p.strokeWidth = sw + context.dp(2)
            } else {
                p.color = Color.argb(a, Color.red(col), Color.green(col), Color.blue(col))
                p.strokeWidth = sw
            }
            p.style = Paint.Style.STROKE
            when (style) {
                0 -> {
                    val g = half * 0.25f
                    c.drawLine(cx - half, cy, cx - g, cy, p)
                    c.drawLine(cx + g, cy, cx + half, cy, p)
                    c.drawLine(cx, cy - half, cx, cy - g, p)
                    c.drawLine(cx, cy + g, cx, cy + half, p)
                }
                1 -> {
                    p.style = Paint.Style.FILL
                    c.drawCircle(cx, cy, maxOf(context.dp(3).toFloat(), half * 0.14f), p)
                }
                2 -> {
                    c.drawCircle(cx, cy, half * 0.7f, p)
                    p.style = Paint.Style.FILL
                    c.drawCircle(cx, cy, context.dp(2).toFloat(), p)
                }
                3 -> {
                    val arm = half * 0.6f
                    c.drawLine(cx - arm, cy + arm * 0.5f, cx, cy - arm * 0.5f, p)
                    c.drawLine(cx + arm, cy + arm * 0.5f, cx, cy - arm * 0.5f, p)
                    p.style = Paint.Style.FILL
                    c.drawCircle(cx, cy + arm * 0.7f, context.dp(2).toFloat(), p)
                }
                4 -> {
                    val arm = half * 0.6f
                    val d = Path().apply {
                        moveTo(cx, cy - arm)
                        lineTo(cx + arm, cy)
                        lineTo(cx, cy + arm)
                        lineTo(cx - arm, cy)
                        close()
                    }
                    c.drawPath(d, p)
                    p.style = Paint.Style.FILL
                    c.drawCircle(cx, cy, context.dp(2).toFloat(), p)
                }
                5 -> {
                    val r = half * 0.55f
                    c.drawCircle(cx, cy, r, p)
                    c.drawLine(cx - half, cy, cx - r - half * 0.1f, cy, p)
                    c.drawLine(cx + r + half * 0.1f, cy, cx + half, cy, p)
                    c.drawLine(cx, cy - half, cx, cy - r - half * 0.1f, p)
                    c.drawLine(cx, cy + r + half * 0.1f, cx, cy + half, p)
                }
                6 -> {
                    val g = half * 0.2f
                    c.drawLine(cx - half, cy, cx - g, cy, p)
                    c.drawLine(cx + g, cy, cx + half, cy, p)
                    c.drawLine(cx, cy + g, cx, cy + half, p)
                    p.style = Paint.Style.FILL
                    c.drawCircle(cx, cy, context.dp(2).toFloat(), p)
                }
                else -> {
                    val arm = half * 0.55f
                    val g = half * 0.15f
                    c.drawLine(cx - arm, cy - arm, cx - g, cy - g, p)
                    c.drawLine(cx + arm, cy + arm, cx + g, cy + g, p)
                    c.drawLine(cx + arm, cy - arm, cx + g, cy - g, p)
                    c.drawLine(cx - arm, cy + arm, cx - g, cy + g, p)
                }
            }
        }
    }

    companion object {
        const val BUILTIN = 8
        val COLORS = intArrayOf(
            Color.parseColor("#39FF88"),
            Color.parseColor("#FF3B3B"),
            Color.WHITE,
            Color.parseColor("#FFE24D"),
            Color.parseColor("#38E8FF")
        )
    }
}
