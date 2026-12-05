package com.gzitools.overlay

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.gzitools.core.Engine
import com.gzitools.core.ShizukuShell
import com.gzitools.core.Store
import com.gzitools.core.XhAssets
import com.gzitools.ui.ChamferBg
import com.gzitools.ui.MATCH
import com.gzitools.ui.Pal
import com.gzitools.ui.WRAP
import com.gzitools.ui.add
import com.gzitools.ui.body
import com.gzitools.ui.dp
import com.gzitools.ui.shape
import com.gzitools.ui.styledSwitch
import com.gzitools.ui.tintSeek
import com.gzitools.ui.tx
import kotlin.math.abs

/**
 * Foreground overlay service providing an in-game HUD panel, crosshair,
 * FPS/CPU/RAM/Battery telemetry, display refresh rate, audio/brightness, resolution, and sensitivity.
 */
class OverlayService : Service() {
    companion object {
        const val AWAY_LIMIT_MS = 300_000L
    }

    private val ui = Handler(Looper.getMainLooper())
    private lateinit var wm: WindowManager
    private lateinit var am: AudioManager
    private lateinit var dm: DisplayManager
    private lateinit var store: Store

    private var pkg = ""
    private var started = false
    private var hasUi = false
    @Volatile private var running = true
    @Volatile private var inGame = false
    private var open = false
    private var panelAdded = false
    private var awaySince = 0L

    private var handle: View? = null
    private var panel: View? = null
    private var panelLp: WindowManager.LayoutParams? = null
    private var xh: CrosshairView? = null

    private lateinit var detail: LinearLayout
    private lateinit var audioRow: View
    private lateinit var brightRow: View
    private lateinit var xhRow: View
    private lateinit var resoRow: View
    private lateinit var sensiRow: View
    private lateinit var notice: TextView

    private lateinit var gauge: FpsGauge
    private lateinit var cpuTv: TextView
    private lateinit var cpuBar: ProgressBar
    private lateinit var sysTv: TextView
    private lateinit var audioValTv: TextView
    private lateinit var brightValTv: TextView
    private lateinit var resoTv: TextView
    private lateinit var edW: EditText
    private lateinit var edH: EditText
    private lateinit var edD: EditText
    private lateinit var sensiValTv: TextView

    private val tiles = mutableListOf<HexTile>()
    private val styleChips = mutableListOf<Pair<Int, View>>()
    private val colorDots = mutableListOf<View>()
    private val hzTiles = mutableListOf<Pair<Int, HexTile>>()

    private var sel = -1
    private var rates: Set<Int> = emptySet()
    private var curHz = 60
    private var resoLabel = ""
    private var layer = ""
    private var focusMiss = 0
    private var fpsMiss = 0
    private var prevIdle = 0L
    private var prevTotal = 0L

    private val hideNotice = Runnable {
        if (::notice.isInitialized) notice.visibility = View.GONE
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        am = getSystemService(AUDIO_SERVICE) as AudioManager
        dm = getSystemService(DISPLAY_SERVICE) as DisplayManager
        store = Store(this)
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        startFg()
        if (started) return START_STICKY_COMPATIBILITY
        started = true
        pkg = i?.getStringExtra("pkg") ?: ""
        val wantUi = i?.getBooleanExtra("ov", true) ?: true

        if (wantUi && Settings.canDrawOverlays(this)) {
            try {
                buildHandle()
                buildPanel()
                hasUi = true
                refreshCrosshair()
            } catch (_: Throwable) {
                hasUi = handle != null && panel != null
            }
        }
        awaySince = System.currentTimeMillis()
        startLoop()
        return START_STICKY_COMPATIBILITY
    }

    override fun onDestroy() {
        running = false
        try {
            handle?.let { wm.removeView(it) }
        } catch (_: Exception) {
        }
        try {
            if (panelAdded) wm.removeView(panel)
        } catch (_: Exception) {
        }
        try {
            xh?.let { wm.removeView(it) }
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    private fun startFg() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("gzi", "GZI Painel", NotificationManager.IMPORTANCE_MIN)
        )
        val n = Notification.Builder(this, "gzi")
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .setContentTitle("GZI TOOLS")
            .setContentText("Painel flutuante ativo")
            .build()
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(1, n, 1073741824) // FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                startForeground(1, n)
            }
        } catch (_: Throwable) {
        }
    }

    private fun screen(): Point = Point().also {
        @Suppress("DEPRECATION")
        dm.getDisplay(0).getRealSize(it)
    }

    @Suppress("DEPRECATION")
    private fun lp(w: Int, h: Int, flags: Int, gravity: Int): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            w,
            h,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            this.gravity = gravity
            if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun buildHandle() {
        val hH = dp(76)
        val r = dp(7).toFloat()
        val isRight = store.handleSide == 1
        val radii = if (isRight) {
            floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r)
        } else {
            floatArrayOf(0f, 0f, r, r, r, r, 0f, 0f)
        }
        val hView = View(this).apply {
            background = GradientDrawable().apply {
                setColor(Pal.GREEN)
                cornerRadii = radii
            }
            alpha = 0.4f
            visibility = View.GONE
        }

        val grav = Gravity.TOP or if (isRight) Gravity.END else Gravity.START
        val hp = lp(dp(14), hH, 0, grav).apply {
            x = 0
            y = if (store.hy >= 0) store.hy else (screen().y * 0.16f).toInt()
        }

        var downX = 0f
        var downY = 0f
        var startY = 0
        var moving = false

        hView.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX
                    downY = e.rawY
                    startY = hp.y
                    moving = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    val pulledInward = if (isRight) dx < -dp(26) else dx > dp(26)
                    if (pulledInward && abs(dy) < dp(40) && !moving) {
                        openPanel()
                    } else if (abs(dy) > dp(12) && abs(dx) < dp(26)) {
                        moving = true
                        hp.y = (startY + dy).toInt().coerceIn(0, maxOf(0, screen().y - hH))
                        try {
                            wm.updateViewLayout(hView, hp)
                        } catch (_: Exception) {
                        }
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (moving) {
                        store.hy = hp.y
                    } else if (abs(e.rawX - downX) < dp(8) && abs(e.rawY - downY) < dp(8)) {
                        openPanel()
                    }
                }
            }
            true
        }

        handle = hView
        wm.addView(hView, hp)
    }

    private fun label(s: String): TextView = tx(s, 10f, Pal.MUTED, true).apply {
        letterSpacing = 0.15f
    }

    private fun seek(maxV: Int, cur: Int, done: (Int) -> Unit = {}, on: (Int) -> Unit): SeekBar =
        SeekBar(this).apply {
            max = maxV
            progress = cur.coerceIn(0, maxV)
            tintSeek(this)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) {
                    if (user) on(p)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {
                    done(s?.progress ?: 0)
                }
            })
        }

    private fun ok(msg: String) {
        ui.post {
            Toast.makeText(this, "✔ $msg", Toast.LENGTH_SHORT).show()
            if (::notice.isInitialized) {
                notice.text = "✔  SUCESSO  ·  $msg"
                notice.visibility = View.VISIBLE
                ui.removeCallbacks(hideNotice)
                ui.postDelayed(hideNotice, 2200L)
            }
        }
    }

    private fun toast(s: String) {
        ui.post { Toast.makeText(this, s, Toast.LENGTH_SHORT).show() }
    }

    private fun rowBox(vertical: Boolean = false): LinearLayout = LinearLayout(this).apply {
        orientation = if (vertical) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = shape(Pal.CARD2, dp(14).toFloat(), Pal.LINE, dp(1))
        setPadding(dp(12), dp(8), dp(12), dp(8))
        visibility = View.GONE
    }

    private fun chipBtn(text: String, primary: Boolean = false, onClick: () -> Unit): TextView =
        tx(text, 11f, if (primary) Pal.ON_GREEN else Pal.GREEN, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = if (primary) {
                shape(Pal.GREEN, dp(10).toFloat())
            } else {
                shape(Pal.CARD, dp(10).toFloat(), Pal.GREEN_D, dp(1))
            }
            setOnClickListener { onClick() }
        }

    private fun buildPanel() {
        val disp = dm.getDisplay(0)
        val cm = disp.mode
        val sameRes = disp.supportedModes.filter {
            it.physicalWidth == cm.physicalWidth && it.physicalHeight == cm.physicalHeight
        }
        val modeList = if (sameRes.isEmpty()) disp.supportedModes.toList() else sameRes
        rates = modeList.map { Math.round(it.refreshRate) }.toSet()

        val tw = dp(52)
        val th = dp(68)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(34), dp(24), dp(14))
        }

        // Top row: Left action tiles + Center FPS/CPU/Sys + Right Hz tiles
        val rowA = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }

        val leftTiles = LinearLayout(this)
        val defs = listOf(
            "🔊" to "ÁUDIO",
            "☀" to "BRILHO",
            "⊕" to "MIRA",
            "📐" to "RESO",
            "⚡" to "SENSI"
        )
        defs.forEachIndexed { idx, (g, s) ->
            val t = HexTile(this, g, s).apply {
                setOnClickListener {
                    sel = if (sel == idx) -1 else idx
                    renderSel()
                }
            }
            tiles.add(t)
            leftTiles.add(t, w = tw, h = th, r = 3)
        }
        rowA.add(leftTiles, w = WRAP, h = WRAP)
        rowA.add(View(this), w = 0, h = 1, weight = 1f)

        // Center gauge + telemetry
        val center = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        gauge = FpsGauge(this).apply {
            maxFps = maxOf(60, rates.maxOrNull() ?: 60)
        }
        center.add(gauge, w = dp(128), h = dp(84))

        cpuTv = tx("CPU --%", 11f, Pal.TEXT, true)
        center.add(cpuTv, w = WRAP, h = WRAP)

        cpuBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            tintSeekCompat(this)
        }
        center.add(cpuBar, w = dp(112), h = dp(4), t = 3)

        sysTv = tx("RAM --  ·  --°C", 9f, Pal.MUTED, true)
        center.add(sysTv, w = WRAP, h = WRAP, t = 3)

        rowA.add(center, w = WRAP, h = WRAP, l = 6, r = 6)
        rowA.add(View(this), w = 0, h = 1, weight = 1f)

        // Right Hz tiles
        val rightTiles = LinearLayout(this)
        listOf(60, 90, 120, 144).forEach { hz ->
            val supported = rates.any { abs(it - hz) <= 1 }
            val t = HexTile(this, if (supported) hz.toString() else "🔒", if (supported) "Hz" else "$hz Hz").apply {
                locked = !supported
                setOnClickListener {
                    if (!supported) toast("$hz Hz não é suportado por esta tela")
                    else setRate(hz)
                }
            }
            hzTiles.add(hz to t)
            rightTiles.add(t, w = tw, h = th, l = 3)
        }
        rowA.add(rightTiles, w = WRAP, h = WRAP)
        root.add(rowA)

        // Detail container
        detail = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }

        // 0: Audio
        val ar = rowBox()
        ar.add(tx("🔊", 15f), w = WRAP, r = 8)
        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        audioValTv = tx("${(curVol * 100) / maxVol}%", 12f, Pal.GREEN, true)
        ar.add(seek(maxVol, curVol, done = { v ->
            ok("Volume ${(v * 100) / maxVol}%")
        }) { v ->
            try {
                am.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0)
                audioValTv.text = "${(v * 100) / maxVol}%"
            } catch (_: Exception) {
            }
        }, w = 0, weight = 1f)
        ar.add(audioValTv, w = WRAP, l = 10)
        audioRow = ar
        detail.add(ar)

        // 1: Brightness
        val br = rowBox()
        br.add(tx("☀", 15f), w = WRAP, r = 8)
        val curBright = try {
            Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        } catch (_: Exception) {
            128
        }
        brightValTv = tx("${(curBright * 100) / 255}%", 12f, Pal.GREEN, true)
        br.add(seek(255, curBright, done = { v ->
            ok("Brilho ${(v * 100) / 255}%")
        }) { v ->
            try {
                Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 0)
                Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, maxOf(1, v))
                brightValTv.text = "${(v * 100) / 255}%"
            } catch (_: Exception) {
            }
        }, w = 0, weight = 1f)
        br.add(brightValTv, w = WRAP, l = 8, r = 8)
        br.add(chipBtn("AUTO") {
            try {
                Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 1)
                ok("Brilho automático ativado")
            } catch (_: Exception) {
                toast("Sem permissão")
            }
        }, w = WRAP)
        brightRow = br
        detail.add(br)

        // 2: Crosshair
        val xr = rowBox(vertical = true)
        val xTop = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        xTop.add(label("MIRA"), w = WRAP, r = 8)
        xTop.add(styledSwitch(store.xhOn) { on ->
            store.xhOn = on
            refreshCrosshair()
            ok(if (on) "Mira ativada" else "Mira desativada")
        }, w = WRAP, r = 10)

        val strip = LinearLayout(this)
        val ids = (0 until CrosshairView.BUILTIN).toList() + XhAssets.all(this).keys.toList()
        ids.forEach { id ->
            val preview = CrosshairView(this).apply {
                style = id
                sizeDp = 24
                colorIdx = 0
            }
            val chip = FrameLayout(this).apply {
                addView(preview, FrameLayout.LayoutParams(MATCH, MATCH))
                setOnClickListener {
                    store.xhStyle = id
                    renderXh()
                    refreshCrosshair()
                    ok(if (id >= 100) "Mira imagem ${id - 100}" else "Mira estilo ${id + 1}")
                }
            }
            styleChips.add(id to chip)
            strip.add(chip, w = dp(40), h = dp(32), r = 6)
        }
        val hs = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(strip)
        }
        xTop.add(hs, w = 0, weight = 1f)
        xr.add(xTop)

        val xMid = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        xMid.add(label("TAM"), w = WRAP, r = 6)
        xMid.add(seek(200, store.xhSize - 20, done = {
            ok("Tamanho da mira ${store.xhSize}")
        }) { p ->
            store.xhSize = p + 20
            refreshCrosshair()
        }, w = 0, weight = 1f)

        xMid.add(label("OPAC"), w = WRAP, l = 8, r = 6)
        xMid.add(seek(75, store.xhAlpha - 25, done = {
            ok("Opacidade ${store.xhAlpha}%")
        }) { p ->
            store.xhAlpha = p + 25
            refreshCrosshair()
        }, w = 0, weight = 0.8f)

        CrosshairView.COLORS.forEachIndexed { idx, col ->
            val dot = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(col)
                }
                setOnClickListener {
                    store.xhColor = idx
                    renderXh()
                    refreshCrosshair()
                    ok("Cor da mira atualizada")
                }
            }
            colorDots.add(dot)
            xMid.add(dot, w = dp(22), h = dp(22), l = if (idx == 0) 10 else 6)
        }
        xr.add(xMid, t = 6)

        val xPos = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        xPos.add(label("AJUSTE FINO"), w = WRAP, r = 8)
        fun nudge(dx: Int, dy: Int) {
            store.xhOffX += dx
            store.xhOffY += dy
            refreshCrosshair()
        }
        xPos.add(chipBtn("←") { nudge(-2, 0) }, w = WRAP, r = 4)
        xPos.add(chipBtn("↑") { nudge(0, -2) }, w = WRAP, r = 4)
        xPos.add(chipBtn("↓") { nudge(0, 2) }, w = WRAP, r = 4)
        xPos.add(chipBtn("→") { nudge(2, 0) }, w = WRAP, r = 8)
        xPos.add(chipBtn("CENTRALIZAR") {
            store.xhOffX = 0
            store.xhOffY = 0
            refreshCrosshair()
            ok("Mira centralizada")
        }, w = WRAP)
        xr.add(xPos, t = 6)

        xhRow = xr
        detail.add(xr)

        // 3: Resolution & DPI
        val sr = rowBox(vertical = true)
        val rTop = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        rTop.add(label("RESOLUÇÃO"), w = WRAP, r = 8)
        resoTv = tx("", 12f, Pal.GREEN, true)
        rTop.add(resoTv, w = 0, weight = 1f)
        rTop.add(chipBtn("75%") { applyPresetReso(75) }, w = WRAP, r = 5)
        rTop.add(chipBtn("85%") { applyPresetReso(85) }, w = WRAP, r = 5)
        rTop.add(chipBtn("↺ RESET") { undoReso() }, w = WRAP)
        sr.add(rTop)

        edW = numField("Larg.")
        edH = numField("Alt.")
        edD = numField("DPI")
        val rInputs = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        rInputs.add(edW, w = dp(78), h = dp(36))
        rInputs.add(tx("×", 15f, Pal.GREEN, true), w = WRAP, l = 6, r = 6)
        rInputs.add(edH, w = dp(78), h = dp(36))
        rInputs.add(tx("DPI", 10f, Pal.MUTED, true), w = WRAP, l = 10, r = 6)
        rInputs.add(edD, w = dp(66), h = dp(36))
        rInputs.add(chipBtn("APLICAR", primary = true) { applyCustom() }, w = WRAP, l = 10)
        sr.add(rInputs, t = 8)
        sr.add(
            tx("Use os atalhos (75% / 85%) ou digite Largura × Altura e DPI manualmente.", 10f, Pal.MUTED),
            t = 5
        )
        renderReso()
        resoRow = sr
        detail.add(sr)

        // 4: Sensitivity
        val snr = rowBox(vertical = true)
        val snTop = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        snTop.add(label("SENSIBILIDADE"), w = WRAP, r = 8)
        sensiValTv = tx("", 12f, Pal.GREEN, true)
        snTop.add(sensiValTv, w = 0, weight = 1f)
        snTop.add(chipBtn("↺ RESET") {
            store.sensiOn = false
            store.sensiX = 5
            store.sensiY = 5
            Thread {
                Engine.resetSensi(this)
                updateSensiLabel()
                ok("Sensibilidade restaurada")
            }.start()
        }, w = WRAP)
        snr.add(snTop)

        val snSliders = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        snSliders.add(label("X"), w = WRAP, r = 6)
        snSliders.add(seek(9, store.sensiX - 1, done = {
            applyOverlaySensi()
        }) { p ->
            store.sensiX = p + 1
            updateSensiLabel()
        }, w = 0, weight = 1f, r = 10)
        snSliders.add(label("Y"), w = WRAP, r = 6)
        snSliders.add(seek(9, store.sensiY - 1, done = {
            applyOverlaySensi()
        }) { p ->
            store.sensiY = p + 1
            updateSensiLabel()
        }, w = 0, weight = 1f)
        snr.add(snSliders, t = 6)
        updateSensiLabel()
        sensiRow = snr
        detail.add(snr)

        root.add(detail, t = 6)

        notice = tx("", 12f, Pal.ON_GREEN, true).apply {
            gravity = Gravity.CENTER
            background = shape(Pal.GREEN, dp(12).toFloat())
            setPadding(dp(12), dp(7), dp(12), dp(7))
            visibility = View.GONE
        }
        root.add(notice, t = 8)

        renderXh()
        renderHz()
        renderSel()

        val pnl = FrameLayout(this).apply {
            background = ChamferBg(dp(20).toFloat(), dp(2).toFloat())
            addView(root, FrameLayout.LayoutParams(MATCH, WRAP))

            val closeBtn = tx("✕", 15f, Color.WHITE, true).apply {
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#C62828"))
                }
                setOnClickListener { closePanel() }
            }
            addView(closeBtn, FrameLayout.LayoutParams(dp(28), dp(28), Gravity.TOP or Gravity.END).apply {
                setMargins(0, dp(8), dp(14), 0)
            })

            val powerBtn = tx("⏻", 14f, Pal.GREEN, true).apply {
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Pal.CARD2)
                    setStroke(dp(1), Pal.GREEN_D)
                }
                setOnClickListener {
                    Toast.makeText(this@OverlayService, "Painel encerrado", Toast.LENGTH_SHORT).show()
                    stopSelf()
                }
            }
            addView(powerBtn, FrameLayout.LayoutParams(dp(28), dp(28), Gravity.TOP or Gravity.END).apply {
                setMargins(0, dp(8), dp(48), 0)
            })

            setOnTouchListener { _, e ->
                if (e.action == MotionEvent.ACTION_OUTSIDE) closePanel()
                false
            }
        }
        panel = pnl
    }

    private fun tintSeekCompat(pb: ProgressBar) {
        pb.progressTintList = android.content.res.ColorStateList.valueOf(Pal.GREEN)
        pb.progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Pal.LINE)
    }

    private fun numField(hintText: String): EditText = EditText(this).apply {
        inputType = InputType.TYPE_CLASS_NUMBER
        imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_ACTION_DONE
        setTextColor(Pal.TEXT)
        setHintTextColor(Pal.MUTED)
        textSize = 13f
        typeface = body()
        gravity = Gravity.CENTER
        isSingleLine = true
        hint = hintText
        background = shape(Pal.CARD, dp(10).toFloat(), Pal.LINE, dp(1))
        setPadding(dp(6), dp(5), dp(6), dp(5))
        setOnTouchListener { v, e ->
            if (e.action == MotionEvent.ACTION_DOWN) panelFocus(true)
            if (e.action == MotionEvent.ACTION_UP) {
                v.post {
                    v.requestFocus()
                    (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(v, 0)
                }
            }
            false
        }
    }

    private fun renderSel() {
        tiles.forEachIndexed { idx, tile ->
            tile.lit = idx == sel || (idx == 3 && store.resoPct < 100 && sel != 3)
        }
        detail.visibility = if (sel in 0..4) View.VISIBLE else View.GONE
        audioRow.visibility = if (sel == 0) View.VISIBLE else View.GONE
        brightRow.visibility = if (sel == 1) View.VISIBLE else View.GONE
        xhRow.visibility = if (sel == 2) View.VISIBLE else View.GONE
        resoRow.visibility = if (sel == 3) View.VISIBLE else View.GONE
        sensiRow.visibility = if (sel == 4) View.VISIBLE else View.GONE
    }

    private fun renderXh() {
        styleChips.forEach { (id, v) ->
            val on = id == store.xhStyle
            v.background = if (on) {
                shape(Pal.GREEN_D, dp(10).toFloat(), Pal.GREEN, dp(2))
            } else {
                shape(Pal.CARD, dp(10).toFloat(), Pal.LINE, dp(1))
            }
        }
        colorDots.forEachIndexed { idx, d ->
            val gd = d.background as GradientDrawable
            gd.setStroke(if (idx == store.xhColor) dp(3) else 0, Color.WHITE)
        }
    }

    private fun renderHz() {
        hzTiles.forEach { (hz, tile) ->
            tile.lit = !tile.locked && abs(hz - curHz) <= 1
        }
    }

    private fun updateSensiLabel() {
        ui.post {
            if (::sensiValTv.isInitialized) {
                val v = Engine.sensiValue(store.sensiX, store.sensiY)
                sensiValTv.text = "X ${store.sensiX} · Y ${store.sensiY} (ptr ${if (v > 0) "+$v" else v})"
            }
        }
    }

    private fun applyOverlaySensi() {
        store.sensiOn = true
        Thread {
            if (Engine.applySensi(this, store.sensiX, store.sensiY)) {
                ok("Sensibilidade ${Engine.sensiValue(store.sensiX, store.sensiY)} aplicada")
            } else {
                toast("Permissão WRITE_SETTINGS necessária")
            }
        }.start()
    }

    private fun setRate(hz: Int) {
        try {
            val d = dm.getDisplay(0)
            val cm = d.mode
            val match = d.supportedModes
                .filter { it.physicalWidth == cm.physicalWidth && it.physicalHeight == cm.physicalHeight }
                .minByOrNull { abs(it.refreshRate - hz) }
            if (match != null) {
                listOfNotNull(handle, xh, if (panelAdded) panel else null).forEach { v ->
                    val p = v.layoutParams as? WindowManager.LayoutParams ?: return@forEach
                    p.preferredDisplayModeId = match.modeId
                    p.preferredRefreshRate = match.refreshRate
                    try {
                        wm.updateViewLayout(v, p)
                    } catch (_: Exception) {
                    }
                }
            }
        } catch (_: Throwable) {
        }

        val samsungMode = if (hz > 60) 2 else 1
        Thread {
            ShizukuShell.sh(
                """
                settings put system min_refresh_rate $hz.0
                settings put system peak_refresh_rate $hz.0
                settings put system user_refresh_rate $hz
                settings put secure user_refresh_rate $hz
                settings put system miui_refresh_rate $hz
                settings put secure miui_refresh_rate $hz
                settings put secure refresh_rate_mode $samsungMode
                settings put system refresh_rate_mode $samsungMode
                """.trimIndent()
            )
            try {
                Thread.sleep(1600L)
            } catch (_: InterruptedException) {
            }
            val now = Math.round(dm.getDisplay(0).refreshRate)
            ui.post {
                curHz = now
                renderHz()
                if (abs(now - hz) > 1) {
                    toast("Sistema manteve $now Hz")
                } else {
                    ok("Tela alterada para $hz Hz")
                }
            }
        }.start()
    }

    private fun renderReso() {
        resoTv.text = if (store.resoPct >= 100 || resoLabel.isEmpty()) "NATIVA" else resoLabel
    }

    private fun panelFocus(on: Boolean) {
        val p = panelLp ?: return
        val pnl = panel ?: return
        if (!panelAdded) return
        val nf = if (on) {
            p.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        } else {
            p.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        if (nf == p.flags) return
        p.flags = nf
        try {
            wm.updateViewLayout(pnl, p)
        } catch (_: Exception) {
        }
        if (!on) {
            try {
                (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
                    .hideSoftInputFromWindow(pnl.windowToken, 0)
            } catch (_: Exception) {
            }
        }
    }

    private fun loadReso() {
        Thread {
            val disp = Engine.readDisplay() ?: return@Thread
            ui.post {
                edW.setText(disp[0])
                edH.setText(disp[1])
                edD.setText(disp[2])
            }
        }.start()
    }

    private fun applyPresetReso(pct: Int) {
        Thread {
            val before = Engine.readDisplay()
            val out = Engine.setReso(pct)
            ui.post {
                if (out != null) {
                    if (store.resoBase.isEmpty() && before != null) {
                        store.resoBase = before.joinToString(",")
                    }
                    store.resoPct = pct
                    resoLabel = out
                    renderReso()
                    renderSel()
                    loadReso()
                    ok("Resolução $out ($pct%)")
                } else {
                    toast("Falha ao aplicar. Verifique o Shizuku.")
                }
            }
        }.start()
    }

    private fun applyCustom() {
        val w = edW.text.toString().toIntOrNull()
        val h = edH.text.toString().toIntOrNull()
        val d = edD.text.toString().toIntOrNull() ?: 0
        if (w == null || h == null) {
            toast("Informe largura e altura numéricas")
            return
        }
        panelFocus(false)
        Thread {
            val before = Engine.readDisplay()
            val (good, msg) = Engine.setCustom(w, h, d)
            ui.post {
                if (good) {
                    if (store.resoBase.isEmpty() && before != null) {
                        store.resoBase = before.joinToString(",")
                    }
                    store.resoPct = 99
                    resoLabel = msg
                    renderReso()
                    renderSel()
                    loadReso()
                    ok("Resolução $msg ativa")
                } else {
                    toast(msg)
                }
            }
        }.start()
    }

    private fun undoReso() {
        if (store.resoBase.isEmpty()) {
            Thread {
                Engine.resetReso()
                ui.post {
                    store.resoPct = 100
                    resoLabel = ""
                    renderReso()
                    renderSel()
                    loadReso()
                    ok("Resolução nativa restaurada")
                }
            }.start()
            return
        }
        Thread {
            val res = Engine.restoreBase(this)
            ui.post {
                if (res != null) {
                    store.resoPct = 100
                    resoLabel = ""
                    renderReso()
                    renderSel()
                    loadReso()
                    ok("Resolução restaurada ($res)")
                } else {
                    toast("Falha ao restaurar. Verifique o Shizuku.")
                }
            }
        }.start()
    }

    private fun openPanel() {
        val pnl = panel ?: return
        if (open || !inGame) return
        open = true
        curHz = Math.round(dm.getDisplay(0).refreshRate)
        renderHz()

        val w = minOf(screen().x - dp(24), dp(820))
        pnl.translationY = -dp(320).toFloat()
        try {
            val p = lp(w, WRAP, WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                y = dp(4)
            }
            wm.addView(pnl, p)
            panelLp = p
            panelAdded = true
            handle?.visibility = View.INVISIBLE
            loadReso()
            ValueAnimator.ofFloat(-dp(320).toFloat(), 0f).apply {
                duration = 200L
                addUpdateListener { pnl.translationY = it.animatedValue as Float }
                start()
            }
        } catch (_: Exception) {
            open = false
        }
    }

    private fun closePanel() {
        if (!open) return
        panelFocus(false)
        open = false
        val pnl = panel ?: return
        ValueAnimator.ofFloat(0f, -dp(320).toFloat()).apply {
            duration = 160L
            addUpdateListener { pnl.translationY = it.animatedValue as Float }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    try {
                        if (panelAdded) wm.removeView(pnl)
                    } catch (_: Exception) {
                    }
                    panelAdded = false
                    handle?.visibility = if (inGame) View.VISIBLE else View.GONE
                }
            })
            start()
        }
    }

    private fun forceClose() {
        if (panelAdded) {
            try {
                wm.removeView(panel)
            } catch (_: Exception) {
            }
            panelAdded = false
        }
        open = false
    }

    private fun applyVisibility() {
        if (!hasUi) return
        if (!inGame) {
            forceClose()
            handle?.visibility = View.GONE
            xh?.visibility = View.GONE
        } else {
            handle?.visibility = if (open) View.INVISIBLE else View.VISIBLE
            xh?.visibility = View.VISIBLE
        }
    }

    private fun refreshCrosshair() {
        if (!store.xhOn) {
            xh?.let {
                try {
                    wm.removeView(it)
                } catch (_: Exception) {
                }
            }
            xh = null
            return
        }
        val boxSize = dp(240)
        var view = xh
        if (view == null) {
            view = CrosshairView(this)
            xh = view
            val p = lp(boxSize, boxSize, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, Gravity.CENTER).apply {
                x = dp(store.xhOffX)
                y = dp(store.xhOffY)
            }
            wm.addView(view, p)
        } else {
            (view.layoutParams as? WindowManager.LayoutParams)?.let { p ->
                p.x = dp(store.xhOffX)
                p.y = dp(store.xhOffY)
                try {
                    wm.updateViewLayout(view, p)
                } catch (_: Exception) {
                }
            }
        }
        view.visibility = if (inGame) View.VISIBLE else View.GONE
        val savedStyle = store.xhStyle
        view.style = if (savedStyle >= 100 && !XhAssets.all(this).containsKey(savedStyle)) 0 else savedStyle
        view.sizeDp = minOf(store.xhSize, 230)
        view.colorIdx = store.xhColor
        view.alphaPct = store.xhAlpha
        view.invalidate()
    }

    private fun startLoop() {
        Thread {
            var tick = 0
            while (running) {
                tick++
                if (tick == 1 || tick % 2 == 0) {
                    checkFocus()
                }
                if (open && inGame) {
                    poll()
                }
                // Fixed: revert when OUT of the game (!inGame) for >= 5 minutes
                if (store.autoRevert && !inGame && awaySince > 0L &&
                    System.currentTimeMillis() - awaySince >= AWAY_LIMIT_MS
                ) {
                    Engine.revertAll(this, pkg)
                    ui.post { stopSelf() }
                    return@Thread
                }
                try {
                    Thread.sleep(1000L)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }.start()
    }

    private fun checkFocus() {
        if (pkg.isEmpty()) return
        var r = ShizukuShell.sh("dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' | head -n3")
        var known = !r.startsWith("ERROR") && r.isNotBlank()
        if (!known) {
            r = ShizukuShell.sh("dumpsys activity activities | grep -E 'ResumedActivity|mResumedActivity|topResumedActivity' | head -n3")
            known = !r.startsWith("ERROR") && r.isNotBlank()
        }
        val active: Boolean
        if (known) {
            focusMiss = 0
            if (open && r.contains(packageName)) return
            val onlyNull = r.lines().all { !it.contains("/") && !it.contains(pkg) }
            if (onlyNull && inGame) return
            active = r.contains(pkg)
        } else {
            focusMiss++
            if (focusMiss < 3) return
            active = true
        }
        if (active != inGame) {
            inGame = active
            awaySince = if (active) 0L else System.currentTimeMillis()
            if (!active) layer = ""
            ui.post { applyVisibility() }
        }
    }

    private fun parseTs(lines: List<String>): List<Long> {
        val ws = Regex("\\s+")
        return lines.mapNotNull { ln ->
            val parts = ws.split(ln.trim())
            if (parts.size == 3) parts[1].toLongOrNull() else null
        }.filter { it > 0L && it < 1_000_000_000_000_000_000L }
    }

    private fun detect() {
        val out = ShizukuShell.sh(
            "dumpsys SurfaceFlinger --list | grep -F '$pkg' | while IFS= read -r l; do echo \"@L\$l\"; dumpsys SurfaceFlinger --latency \"\$l\"; done"
        )
        var bestName = ""
        var bestCount = 0
        var curName = ""
        val buf = mutableListOf<String>()

        fun flush() {
            if (curName.isNotEmpty()) {
                val n = parseTs(buf).size
                if (n >= 2 && n > bestCount) {
                    bestName = curName
                    bestCount = n
                }
            }
        }

        for (ln in out.lines()) {
            if (ln.startsWith("@L")) {
                flush()
                curName = ln.substring(2)
                buf.clear()
            } else {
                buf.add(ln)
            }
        }
        flush()
        layer = bestName
    }

    private fun readBatteryTempC(): Float? {
        return try {
            val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val tenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
            if (tenths > 0) tenths / 10f else null
        } catch (_: Throwable) {
            null
        }
    }

    private fun readFreeRamMb(): Long? {
        return try {
            val actMgr = getSystemService(ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo()
            actMgr.getMemoryInfo(mi)
            mi.availMem / (1024L * 1024L)
        } catch (_: Throwable) {
            null
        }
    }

    private fun poll() {
        if (layer.isEmpty() && pkg.isNotEmpty()) {
            detect()
        }
        val escaped = layer.replace("'", "'\\''")
        val latCmd = if (layer.isNotEmpty()) "dumpsys SurfaceFlinger --latency '$escaped'" else "true"
        val lines = ShizukuShell.sh("echo @S; head -n1 /proc/stat; echo @F; $latCmd").lines()
        val si = lines.indexOf("@S")
        val fi = lines.indexOf("@F")
        if (si < 0 || fi < 0) return

        var cpu = -1
        val nums = lines.getOrNull(si + 1)
            ?.trim()
            ?.split(Regex("\\s+"))
            ?.drop(1)
            ?.mapNotNull { it.toLongOrNull() }
            ?: emptyList()
        if (nums.size >= 5) {
            val total = nums.take(8).sum()
            val idle = nums[3] + nums[4]
            if (prevTotal > 0L && total > prevTotal) {
                cpu = (100.0 * (1.0 - (idle - prevIdle).toDouble() / (total - prevTotal).toDouble()))
                    .toInt()
                    .coerceIn(0, 100)
            }
            prevTotal = total
            prevIdle = idle
        }

        val ts = parseTs(lines.drop(fi + 2))
        var fps = -1
        if (ts.size >= 2) {
            val mx = ts.maxOrNull() ?: 0L
            fps = ts.count { it >= mx - 1_000_000_000L }
            fpsMiss = 0
        } else if (layer.isNotEmpty()) {
            fpsMiss++
            if (fpsMiss >= 3) {
                layer = ""
                fpsMiss = 0
            }
        }
        val note = if (layer.isEmpty()) "BUSCANDO" else "--"
        val freeRam = readFreeRamMb()
        val tempC = readBatteryTempC()

        ui.post {
            gauge.fps = fps
            gauge.note = note
            gauge.invalidate()
            cpuTv.text = if (cpu >= 0) "CPU $cpu%" else "CPU --%"
            if (cpu >= 0) cpuBar.progress = cpu
            val ramTxt = if (freeRam != null) "RAM ${freeRam}MB" else "RAM --"
            val tmpTxt = if (tempC != null) String.format("%.1f°C", tempC) else "--°C"
            sysTv.text = "$ramTxt  ·  $tmpTxt"
        }
    }
}
