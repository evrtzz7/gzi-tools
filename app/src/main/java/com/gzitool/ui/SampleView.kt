package com.gzitools.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import java.util.Random

/**
 * Interactive split-view preview comparing original vs filtered/downscaled game textures.
 */
class SampleView(ctx: Context) : View(ctx) {
    private val src: Bitmap = makeSample()
    private var after: Bitmap = src
    private var split: Float = 0.5f
    private var sharp: Boolean = false

    private val paint = Paint()
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        strokeWidth = ctx.dp(2).toFloat()
    }
    private val knob = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Pal.GREEN
    }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = ctx.dp(10).toFloat()
        typeface = ctx.head()
    }
    private val chipBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(165, 2, 12, 8)
    }
    private val clip = Path()

    fun update(level: Int, sharp: Boolean) {
        this.sharp = sharp
        val s = 1 shl level
        after = if (level == 0) {
            src
        } else {
            Bitmap.createScaledBitmap(
                src,
                maxOf(2, src.width / s),
                maxOf(2, src.height / s),
                true
            )
        }
        invalidate()
    }

    fun updateScale(f: Float) {
        sharp = false
        after = if (f >= 0.99f) {
            src
        } else {
            Bitmap.createScaledBitmap(
                src,
                maxOf(2, (src.width * f).toInt()),
                maxOf(2, (src.height * f).toInt()),
                true
            )
        }
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        clip.reset()
        val rad = context.dp(14).toFloat()
        clip.addRoundRect(RectF(0f, 0f, w, h), rad, rad, Path.Direction.CW)

        c.save()
        c.clipPath(clip)

        val dst = RectF(0f, 0f, w, h)
        val x = w * split

        c.save()
        c.clipRect(0f, 0f, x, h)
        paint.isFilterBitmap = true
        c.drawBitmap(src, null as Rect?, dst, paint)
        c.restore()

        c.save()
        c.clipRect(x, 0f, w, h)
        paint.isFilterBitmap = !sharp
        c.drawBitmap(after, null as Rect?, dst, paint)
        c.restore()

        c.drawLine(x, 0f, x, h, line)
        c.drawCircle(x, h / 2f, context.dp(15).toFloat(), knob)
        label.color = Pal.ON_GREEN
        c.drawText("<>", x - context.dp(7), h / 2f + context.dp(4), label)

        label.color = Color.WHITE
        val pad = context.dp(8).toFloat()
        val cw = context.dp(72).toFloat()
        val ch = context.dp(21).toFloat()
        c.drawRoundRect(pad, pad, pad + cw, pad + ch, 10f, 10f, chipBg)
        c.drawText("ORIGINAL", pad + context.dp(8), pad + context.dp(14), label)

        c.drawRoundRect(w - pad - cw, pad, w - pad, pad + ch, 10f, 10f, chipBg)
        c.drawText("RESULTADO", w - pad - cw + context.dp(6), pad + context.dp(14), label)

        c.restore()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true)
        split = (e.x / width).coerceIn(0.05f, 0.95f)
        invalidate()
        return true
    }

    private fun makeSample(): Bitmap {
        val n = 256
        val bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val r = Random(7L)
        val p = Paint()
        c.drawColor(Color.rgb(196, 190, 180))

        val wallH = (n * 0.55f).toInt()
        var row = 0
        var y = 0
        while (y < wallH) {
            var x = if (row % 2 != 0) -16 else 0
            while (x < n) {
                val j = r.nextInt(40) - 20
                p.color = Color.rgb(150 + j, 112 + j, 98 + j)
                c.drawRect((x + 2).toFloat(), (y + 2).toFloat(), (x + 31).toFloat(), (y + 15).toFloat(), p)
                if (r.nextInt(3) == 0) {
                    p.color = Color.argb(150, 80 + r.nextInt(40), 130 + r.nextInt(40), 60)
                    c.drawRect(
                        (x + 2).toFloat(),
                        (y + 2).toFloat(),
                        (x + 31 - r.nextInt(14)).toFloat(),
                        (y + 5 + r.nextInt(12)).toFloat(),
                        p
                    )
                }
                x += 32
            }
            y += 16
            row++
        }

        for (yy in wallH until n step 3) {
            for (xx in 0 until n step 3) {
                p.color = if (r.nextInt(100) < ((yy - wallH) / 6) + 45) {
                    Color.rgb(60 + r.nextInt(40), 110 + r.nextInt(50), 40 + r.nextInt(30))
                } else {
                    Color.rgb(112 + r.nextInt(30), 88 + r.nextInt(25), 62 + r.nextInt(20))
                }
                c.drawRect(xx.toFloat(), yy.toFloat(), (xx + 3).toFloat(), (yy + 3).toFloat(), p)
            }
        }

        p.color = Color.rgb(225, 225, 215)
        for (k in 0 until 4) {
            c.drawRect(
                (k * 3 + 120).toFloat(),
                (wallH + 20 + k * 45).toFloat(),
                (k * 3 + 126).toFloat(),
                (wallH + 34 + k * 45).toFloat(),
                p
            )
        }
        return bmp
    }
}
