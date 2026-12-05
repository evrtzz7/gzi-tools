package com.gzitools.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import com.gzitools.ui.Pal
import com.gzitools.ui.dp
import com.gzitools.ui.head

/**
 * Hexagonal tactical action tile used in the floating game panel.
 */
class HexTile(
    ctx: Context,
    var glyph: String,
    var sub: String
) : View(ctx) {
    var lit: Boolean = false
        set(v) {
            field = v
            invalidate()
        }

    var locked: Boolean = false
        set(v) {
            field = v
            alpha = if (v) 0.45f else 1.0f
        }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val ln = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Pal.GREEN
    }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.argb(90, 57, 255, 136)
    }
    private val gp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = ctx.dp(16).toFloat()
        color = Pal.TEXT
        typeface = ctx.head()
    }
    private val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = ctx.dp(8).toFloat()
        color = Pal.MUTED
        typeface = ctx.head()
    }
    private val path = Path()

    init {
        isClickable = true
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val r = (w / 2f) - context.dp(3)
        if (r <= 0f) return
        val hh = 0.866f * r
        val cx = w / 2f
        val cy = context.dp(3) + hh

        path.reset()
        path.moveTo(cx - r, cy)
        path.lineTo(cx - r / 2f, cy - hh)
        path.lineTo(cx + r / 2f, cy - hh)
        path.lineTo(cx + r, cy)
        path.lineTo(cx + r / 2f, cy + hh)
        path.lineTo(cx - r / 2f, cy + hh)
        path.close()

        fill.color = if (lit) Color.argb(255, 15, 107, 58) else Pal.CARD2
        c.drawPath(path, fill)

        if (lit) {
            glow.strokeWidth = context.dp(5).toFloat()
            c.drawPath(path, glow)
        }

        ln.strokeWidth = context.dp(if (lit) 2 else 1).toFloat()
        c.drawPath(path, ln)

        c.drawText(glyph, cx, cy + gp.textSize * 0.35f, gp)
        c.drawText(sub, cx, cy + hh + context.dp(12), sp)
    }
}
