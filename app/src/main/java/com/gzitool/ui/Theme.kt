package com.gzitools.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import com.gzitools.R

object Pal {
    val BG = Color.parseColor("#040907")
    val CARD = Color.parseColor("#0A1510")
    val CARD2 = Color.parseColor("#102119")
    val LINE = Color.parseColor("#1B392B")
    val GREEN = Color.parseColor("#39FF88")
    val GREEN_SOFT = Color.argb(28, 57, 255, 136)
    val GREEN_D = Color.parseColor("#12703E")
    val ON_GREEN = Color.parseColor("#02160B")
    val TEXT = Color.parseColor("#ECFDF3")
    val MUTED = Color.parseColor("#85A996")
    val WARN = Color.parseColor("#FFC24D")
    val BAD = Color.parseColor("#FF6B6B")
    val CYAN = Color.parseColor("#38E8FF")
}

const val MATCH = -1
const val WRAP = -2

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun Context.head(): Typeface = resources.getFont(R.font.oxanium_bold)

fun Context.body(): Typeface = resources.getFont(R.font.chakra_petch_medium)

fun chamferPath(l: Float, t: Float, r: Float, b: Float, cut: Float, diag: Boolean): Path {
    val p = Path()
    if (diag) {
        p.moveTo(l + cut, t)
        p.lineTo(r, t)
        p.lineTo(r, b - cut)
        p.lineTo(r - cut, b)
        p.lineTo(l, b)
        p.lineTo(l, t + cut)
    } else {
        p.moveTo(l + cut, t)
        p.lineTo(r - cut, t)
        p.lineTo(r, t + cut)
        p.lineTo(r, b - cut)
        p.lineTo(r - cut, b)
        p.lineTo(l + cut, b)
        p.lineTo(l, b - cut)
        p.lineTo(l, t + cut)
    }
    p.close()
    return p
}

fun chamferOutline(cut: Float, diag: Boolean): ViewOutlineProvider =
    object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            if (view.width > 0 && view.height > 0) {
                outline.setConvexPath(
                    chamferPath(0f, 0f, view.width.toFloat(), view.height.toFloat(), cut, diag)
                )
            }
        }
    }

class ChamferBg(
    private val cut: Float,
    private val sw: Float,
    fillColor: Int = Color.argb(236, 5, 16, 11),
    private val strokeColor: Int = Pal.GREEN,
    private val glowOn: Boolean = true,
    private val diag: Boolean = false
) : Drawable() {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        style = Paint.Style.FILL
    }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(68, 57, 255, 136)
        style = Paint.Style.STROKE
        strokeWidth = sw * 4f
    }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = strokeColor
        style = Paint.Style.STROKE
        strokeWidth = sw
    }

    override fun draw(c: Canvas) {
        val ins = if (glowOn) sw * 2f else sw / 2f
        val b = bounds
        val p = chamferPath(b.left + ins, b.top + ins, b.right - ins, b.bottom - ins, cut, diag)
        if (Color.alpha(fill.color) > 0) c.drawPath(p, fill)
        if (glowOn) c.drawPath(p, glow)
        if (strokeColor != 0 && sw > 0f) c.drawPath(p, line)
    }

    override fun getOutline(outline: Outline) {
        val b = bounds
        if (b.width() > 0 && b.height() > 0) {
            outline.setConvexPath(
                chamferPath(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat(), cut, diag)
            )
        }
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(cf: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

class GridBg(ctx: Context) : View(ctx) {
    private val gp = Paint().apply {
        color = Color.argb(16, 57, 255, 136)
        strokeWidth = 1f
    }
    private val glow1 = Paint()
    private val glow2 = Paint()
    private val step = ctx.dp(32).toFloat()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        val wf = w.toFloat()
        val hf = h.toFloat()
        glow1.shader = RadialGradient(
            wf * 0.92f, 0f, wf * 0.95f,
            Color.argb(72, 57, 255, 136), 0, Shader.TileMode.CLAMP
        )
        glow2.shader = RadialGradient(
            0f, hf, wf * 0.72f,
            Color.argb(38, 56, 232, 255), 0, Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(c: Canvas) {
        val wf = width.toFloat()
        val hf = height.toFloat()
        c.drawColor(Pal.BG)
        var x = 0f
        while (x < wf) {
            c.drawLine(x, 0f, x, hf, gp)
            x += step
        }
        var y = 0f
        while (y < hf) {
            c.drawLine(0f, y, wf, y, gp)
            y += step
        }
        c.drawRect(0f, 0f, wf, hf, glow1)
        c.drawRect(0f, 0f, wf, hf, glow2)
    }
}

class Stripes(ctx: Context) : View(ctx) {
    private val p = Paint().apply {
        color = Color.argb(22, 57, 255, 136)
        strokeWidth = ctx.dp(2).toFloat()
    }
    private val step = ctx.dp(16).toFloat()

    override fun onDraw(c: Canvas) {
        val wf = width.toFloat()
        val hf = height.toFloat()
        var x = -hf
        while (x < wf) {
            c.drawLine(x, hf, x + hf, 0f, p)
            x += step
        }
    }
}

fun shape(fill: Int, radius: Float, stroke: Int = 0, sw: Int = 0): Drawable =
    ChamferBg(radius * 0.5f, sw.toFloat(), fill, stroke, glowOn = false, diag = true)

fun Context.tx(
    s: String,
    sp: Float,
    color: Int = Pal.TEXT,
    heading: Boolean = false
): TextView = TextView(this).apply {
    text = s
    textSize = sp
    setTextColor(color)
    typeface = if (heading) head() else body()
}

fun Context.btn(
    label: String,
    primary: Boolean = true,
    onClick: () -> Unit
): TextView = TextView(this).apply {
    text = label
    textSize = 13f
    typeface = head()
    letterSpacing = 0.06f
    gravity = Gravity.CENTER
    setTextColor(if (primary) Pal.ON_GREEN else Pal.TEXT)
    background = ChamferBg(
        dp(9).toFloat(),
        dp(1).toFloat(),
        if (primary) Pal.GREEN else Pal.CARD2,
        if (primary) 0 else Pal.GREEN_D,
        glowOn = primary,
        diag = true
    )
    setPadding(dp(18), dp(11), dp(18), dp(11))
    isClickable = true
    setOnClickListener { onClick() }
}

fun Context.pill(label: String, color: Int = Pal.GREEN, fill: Int = Pal.GREEN_SOFT): TextView =
    tx(label, 10f, color, true).apply {
        letterSpacing = 0.08f
        background = shape(fill, dp(10).toFloat(), color, dp(1))
        setPadding(dp(8), dp(3), dp(8), dp(3))
    }

fun Context.card(accent: Boolean = false): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    background = ChamferBg(
        dp(14).toFloat(),
        dp(1).toFloat(),
        Pal.CARD,
        if (accent) Pal.GREEN_D else Pal.LINE,
        glowOn = false,
        diag = true
    )
    setPadding(dp(16), dp(14), dp(16), dp(14))
}

fun Context.styledSwitch(checked: Boolean = false, onChanged: (Boolean) -> Unit): Switch =
    Switch(this).apply {
        isChecked = checked
        thumbTintList = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(Pal.GREEN, Pal.MUTED)
        )
        trackTintList = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(Pal.GREEN_D, Pal.LINE)
        )
        setOnCheckedChangeListener { _, isChecked -> onChanged(isChecked) }
    }

fun Context.tintSeek(sb: SeekBar) {
    val g = ColorStateList.valueOf(Pal.GREEN)
    sb.progressTintList = g
    sb.thumbTintList = g
    sb.progressBackgroundTintList = ColorStateList.valueOf(Pal.LINE)
}

fun LinearLayout.add(
    v: View,
    w: Int = MATCH,
    h: Int = WRAP,
    weight: Float = 0f,
    l: Int = 0,
    t: Int = 0,
    r: Int = 0,
    b: Int = 0
) {
    val lp = LinearLayout.LayoutParams(w, h, weight).apply {
        setMargins(context.dp(l), context.dp(t), context.dp(r), context.dp(b))
    }
    addView(v, lp)
}

fun drawableToBitmap(d: Drawable, size: Int = 256): Bitmap {
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    d.setBounds(0, 0, size, size)
    d.draw(c)
    return bmp
}

fun FrameLayout.banner(msg: String, isWarn: Boolean = false) {
    val ctx = context
    val bgCol = if (isWarn) Pal.WARN else Pal.GREEN
    val prefix = if (isWarn) "⚠  AVISO  ·  " else "✔  SUCESSO  ·  "
    val t = ctx.tx(prefix + msg, 12f, Pal.ON_GREEN, true).apply {
        gravity = Gravity.CENTER
        background = ChamferBg(ctx.dp(8).toFloat(), 0f, bgCol, 0, glowOn = false, diag = true)
        setPadding(ctx.dp(16), ctx.dp(10), ctx.dp(16), ctx.dp(10))
        alpha = 0f
    }
    val lp = FrameLayout.LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
        topMargin = ctx.dp(14)
    }
    addView(t, lp)
    t.animate().alpha(1f).setDuration(150L).withEndAction {
        t.animate().alpha(0f).setStartDelay(2100L).setDuration(260L).withEndAction {
            removeView(t)
        }.start()
    }.start()
}
