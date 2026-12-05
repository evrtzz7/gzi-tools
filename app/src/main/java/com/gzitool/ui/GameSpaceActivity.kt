package com.gzitools.ui

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.gzitools.core.Engine
import com.gzitools.core.ShizukuShell
import com.gzitools.core.Store
import com.gzitools.core.TexCfg
import com.gzitools.overlay.OverlayService

/**
 * Per-game configuration Arena: Pixel Lab, Grafik Burik (Lite Mode), Sensitivity, and Overlay Panel.
 */
class GameSpaceActivity : Activity() {
    private lateinit var store: Store
    private lateinit var pkg: String
    private var gameName: String = ""

    private lateinit var rootFl: FrameLayout
    private lateinit var menuPane: View
    private lateinit var texPane: View
    private lateinit var burikPane: View
    private lateinit var sensiPane: View

    // Pixel Lab controls
    private lateinit var cfg: TexCfg
    private lateinit var sample: SampleView
    private lateinit var seek: SeekBar
    private lateinit var swEnable: Switch
    private lateinit var swSharp: Switch
    private lateinit var swHard: Switch
    private lateinit var swDrv: Switch
    private lateinit var levelName: TextView
    private val chips = mutableListOf<TextView>()
    private var upd = false

    // Grafik Burik controls
    private var bOn = false
    private var bLv = 1
    private lateinit var bSample: SampleView
    private lateinit var bSeek: SeekBar
    private lateinit var bEnable: Switch
    private lateinit var bName: TextView
    private val bChips = mutableListOf<TextView>()
    private var bUpd = false

    // Sensitivity controls
    private var sOn = false
    private var sX = 5
    private var sY = 5
    private lateinit var sEnable: Switch
    private lateinit var sSeekX: SeekBar
    private lateinit var sSeekY: SeekBar
    private lateinit var sValLabel: TextView
    private var sUpd = false

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        @Suppress("DEPRECATION")
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)

        val extraPkg = intent.getStringExtra("pkg")
        if (extraPkg == null) {
            finish()
            return
        }
        pkg = extraPkg
        store = Store(this)
        cfg = if (store.has(pkg)) store.cfg(pkg) else store.cfg(pkg).copy(enabled = true)
        bLv = store.burikLv(pkg)
        bOn = store.burikOn(pkg)
        sOn = store.sensiOn
        sX = store.sensiX
        sY = store.sensiY

        gameName = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (_: Exception) {
            pkg
        }

        menuPane = buildMenu()
        texPane = buildTexture()
        burikPane = buildBurik()
        sensiPane = buildSensi()

        rootFl = FrameLayout(this).apply {
            setBackgroundColor(Pal.BG)
            addView(GridBg(this@GameSpaceActivity), FrameLayout.LayoutParams(MATCH, MATCH))
            addView(menuPane, FrameLayout.LayoutParams(MATCH, MATCH))
            addView(texPane, FrameLayout.LayoutParams(MATCH, MATCH))
            addView(burikPane, FrameLayout.LayoutParams(MATCH, MATCH))
            addView(sensiPane, FrameLayout.LayoutParams(MATCH, MATCH))
        }
        setContentView(rootFl)

        showPane(menuPane)
        renderTexture()
        renderBurik()
        renderSensi()

        // Lightweight cyber entry flash instead of heavy MP4 video
        val flash = View(this).apply {
            setBackgroundColor(Pal.GREEN)
            alpha = 0.45f
        }
        rootFl.addView(flash, FrameLayout.LayoutParams(MATCH, MATCH))
        flash.animate().alpha(0f).setDuration(260L).withEndAction {
            rootFl.removeView(flash)
        }.start()
    }

    private fun buildMenu(): View {
        val row = LinearLayout(this).apply {
            setPadding(dp(24), dp(18), dp(24), dp(18))
        }

        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        left.add(btn("←  Voltar", primary = false) { finish() }.apply {
            textSize = 12f
        }, w = WRAP)

        val icon = try {
            drawableToBitmap(packageManager.getApplicationIcon(pkg))
        } catch (_: Exception) {
            null
        }
        if (icon != null) {
            val iv = ImageView(this).apply {
                setImageBitmap(icon)
                clipToOutline = true
                background = shape(Pal.CARD, dp(20).toFloat(), Pal.GREEN, dp(2))
            }
            left.add(iv, w = dp(82), h = dp(82), t = 18)
        }
        left.add(tx("ARENA GZI  ·  OPEN SOURCE", 10f, Pal.GREEN, true).apply {
            letterSpacing = 0.22f
        }, t = 12)
        left.add(tx(gameName, 21f, Pal.TEXT, true), t = 2)
        left.add(tx(pkg, 10f, Pal.MUTED), t = 2)
        row.add(left, w = dp(225), h = MATCH)

        val rightCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val playBtn = btn("▶   JOGAR  $gameName", primary = true) { play() }.apply {
            textSize = 17f
            setPadding(dp(20), dp(16), dp(20), dp(16))
        }
        rightCol.add(playBtn)

        val cTex = card(accent = Engine.supported).apply {
            alpha = if (Engine.supported) 1f else 0.55f
            setOnClickListener {
                if (Engine.supported) showPane(texPane)
                else toast("Pixel Lab requer Android 15 ou superior")
            }
        }
        cTex.add(tx("Pixel Lab (Texturas ANGLE)", 16f, Pal.TEXT, true))
        cTex.add(
            tx(
                if (Engine.supported) "5 níveis de pixel · Bordas Serrilhadas · Salto de LOD"
                else "Indisponível: requer Android 15+ (seu aparelho: Android ${Build.VERSION.RELEASE})",
                12f,
                if (Engine.supported) Pal.MUTED else Pal.WARN
            ),
            t = 4
        )
        rightCol.add(cTex, t = 12)

        val cBurik = card(accent = Engine.burikSupported).apply {
            alpha = if (Engine.burikSupported) 1f else 0.55f
            setOnClickListener {
                if (Engine.burikSupported) showPane(burikPane)
                else toast("Modo Leve (Grafik Burik) requer Android 11 ou superior")
            }
        }
        cBurik.add(tx("Modo Leve (Grafik Burik)", 16f, Pal.TEXT, true))
        cBurik.add(
            tx(
                if (Engine.burikSupported) "Original · Leve (65%) · Extremo (50%) — reduz resolução e trava FPS máximo (por jogo)"
                else "Indisponível: requer Android 11+ (seu aparelho: Android ${Build.VERSION.RELEASE})",
                12f,
                if (Engine.burikSupported) Pal.MUTED else Pal.WARN
            ),
            t = 4
        )
        rightCol.add(cBurik, t = 10)

        val cSensi = card(accent = true).apply {
            setOnClickListener { showPane(sensiPane) }
        }
        cSensi.add(tx("Sensibilidade (Ponteiro)", 16f, Pal.TEXT, true))
        cSensi.add(
            tx("Ajuste fino de sensibilidade X / Y do sistema com restauração automática", 12f, Pal.MUTED),
            t = 4
        )
        rightCol.add(cSensi, t = 10)

        val cPanel = card(accent = true)
        val panelRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val panelTxt = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        panelTxt.add(tx("Painel Flutuante em Jogo", 16f, Pal.TEXT, true))
        panelTxt.add(
            tx("Alça lateral com FPS, CPU, Temp, Áudio, Brilho, Mira, Resolução, Sensi e Refresh Rate", 11f, Pal.MUTED),
            t = 3
        )
        panelRow.add(panelTxt, w = 0, weight = 1f, r = 10)
        panelRow.add(styledSwitch(store.overlayOn) { store.overlayOn = it }, w = WRAP)
        cPanel.add(panelRow)
        rightCol.add(cPanel, t = 10)

        val sc = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(rightCol)
        }
        row.add(sc, w = 0, h = MATCH, weight = 1f, l = 20)
        return row
    }

    private fun subHeader(title: String, onBack: () -> Unit): LinearLayout {
        val hd = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        hd.add(btn("←", primary = false) { onBack() }.apply {
            setPadding(dp(14), dp(8), dp(14), dp(8))
        }, w = WRAP)
        val ht = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        ht.add(tx("ARENA GZI", 9f, Pal.GREEN, true).apply { letterSpacing = 0.2f })
        ht.add(tx(title, 18f, Pal.TEXT, true))
        hd.add(ht, w = WRAP, l = 12)
        return hd
    }

    private fun toggleCard(title: String, desc: String, sw: Switch): View {
        val box = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = shape(Pal.CARD, dp(14).toFloat(), Pal.LINE, dp(1))
            setPadding(dp(12), dp(9), dp(12), dp(9))
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.add(tx(title, 13f, Pal.TEXT, true))
        col.add(tx(desc, 10f, Pal.MUTED), t = 2)
        box.add(col, w = 0, weight = 1f, r = 8)
        box.add(sw, w = WRAP)
        return box
    }

    private fun buildTexture(): View {
        val root = LinearLayout(this).apply {
            setPadding(dp(20), dp(14), dp(20), dp(14))
        }

        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        left.add(subHeader("Pixel Lab") { showPane(menuPane) })
        sample = SampleView(this)
        left.add(sample, w = MATCH, h = 0, weight = 1f, t = 10, b = 10)

        swEnable = styledSwitch { on ->
            if (!upd) {
                cfg = cfg.copy(enabled = on)
                renderTexture()
            }
        }
        left.add(toggleCard(gameName, "Ativar Pixel Lab em $gameName", swEnable))
        root.add(left, w = 0, h = MATCH, weight = 0.42f)

        val rightCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        // Preset pills
        val presetBar = LinearLayout(this).apply {
            background = shape(Pal.CARD, dp(20).toFloat(), Pal.LINE, dp(1))
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        listOf("Suave", "Arcade", "Block Max", "Manual").forEachIndexed { idx, label ->
            val chip = tx(label, 12f, Pal.TEXT, true).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(8), 0, dp(8))
                setOnClickListener {
                    if (idx < 3) preset(idx)
                }
            }
            chips.add(chip)
            presetBar.add(chip, w = 0, weight = 1f)
        }
        rightCol.add(presetBar)

        val lvRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        lvRow.add(tx("Nível de Pixel", 13f, Pal.TEXT, true), w = 0, weight = 1f)
        levelName = tx("", 13f, Pal.GREEN, true)
        lvRow.add(levelName, w = WRAP)
        rightCol.add(lvRow, t = 12)

        seek = SeekBar(this).apply {
            max = 4
            tintSeek(this)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) {
                    if (!upd && user) {
                        cfg = cfg.copy(level = p)
                        renderTexture()
                    }
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        rightCol.add(seek, t = 4)

        val labels = LinearLayout(this)
        Engine.LEVELS.forEachIndexed { i, n ->
            val tv = tx(n, 10f, Pal.MUTED).apply {
                gravity = when (i) {
                    0 -> Gravity.START
                    4 -> Gravity.END
                    else -> Gravity.CENTER
                }
            }
            labels.add(tv, w = 0, weight = 1f)
        }
        rightCol.add(labels, l = 4, r = 4)

        swSharp = styledSwitch { on ->
            if (!upd) {
                cfg = cfg.copy(sharp = on)
                renderTexture()
            }
        }
        swHard = styledSwitch { on ->
            if (!upd) {
                cfg = cfg.copy(hard = on)
                renderTexture()
            }
        }
        val tgRow = LinearLayout(this)
        tgRow.add(toggleCard("Bordas Serrilhadas", "Desativa filtro bilinear", swSharp), w = 0, weight = 1f, r = 6)
        tgRow.add(toggleCard("Salto de LOD", "Troca brusca de detalhe", swHard), w = 0, weight = 1f, l = 6)
        rightCol.add(tgRow, t = 10)

        swDrv = styledSwitch { on ->
            if (!upd) {
                cfg = cfg.copy(drv = on)
                renderTexture()
            }
        }
        rightCol.add(
            toggleCard("Driver ANGLE", "Forçar seleção do driver ANGLE para este jogo", swDrv),
            t = 8
        )

        rightCol.add(tx("• As alterações têm efeito após reabrir o jogo (o botão JOGAR reinicia automaticamente).", 11f, Pal.MUTED), t = 8)

        val btRow = LinearLayout(this)
        btRow.add(btn("↺  Normal", primary = false) { resetAllTexture() }, w = WRAP, r = 10)
        btRow.add(btn("Aplicar", primary = true) { saveTexture() }, w = 0, weight = 1f)
        rightCol.add(btRow, t = 14)

        val sc = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(rightCol)
        }
        root.add(sc, w = 0, h = MATCH, weight = 0.58f, l = 18)
        return root
    }

    private fun buildBurik(): View {
        val root = LinearLayout(this).apply {
            setPadding(dp(20), dp(14), dp(20), dp(14))
        }

        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        left.add(subHeader("Modo Leve (Burik)") { showPane(menuPane) })
        bSample = SampleView(this)
        left.add(bSample, w = MATCH, h = 0, weight = 1f, t = 10, b = 10)

        bEnable = styledSwitch { on ->
            if (!bUpd) {
                bOn = on
                renderBurik()
            }
        }
        left.add(toggleCard(gameName, "Ativar Modo Leve em $gameName", bEnable))
        root.add(left, w = 0, h = MATCH, weight = 0.42f)

        val rightCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val chipBar = LinearLayout(this).apply {
            background = shape(Pal.CARD, dp(20).toFloat(), Pal.LINE, dp(1))
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        Engine.BURIK.forEachIndexed { idx, label ->
            val chip = tx(label, 12f, Pal.TEXT, true).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(8), 0, dp(8))
                setOnClickListener {
                    bLv = idx
                    renderBurik()
                }
            }
            bChips.add(chip)
            chipBar.add(chip, w = 0, weight = 1f)
        }
        rightCol.add(chipBar)

        val lvRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        lvRow.add(tx("Nível de Redução", 13f, Pal.TEXT, true), w = 0, weight = 1f)
        bName = tx("", 13f, Pal.GREEN, true)
        lvRow.add(bName, w = WRAP)
        rightCol.add(lvRow, t = 12)

        bSeek = SeekBar(this).apply {
            max = 2
            tintSeek(this)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) {
                    if (!bUpd && user) {
                        bLv = p
                        renderBurik()
                    }
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        rightCol.add(bSeek, t = 4)

        val labels = LinearLayout(this)
        Engine.BURIK.forEachIndexed { i, n ->
            val tv = tx(n, 10f, Pal.MUTED).apply {
                gravity = when (i) {
                    0 -> Gravity.START
                    2 -> Gravity.END
                    else -> Gravity.CENTER
                }
            }
            labels.add(tv, w = 0, weight = 1f)
        }
        rightCol.add(labels, l = 4, r = 4)

        val note = card()
        note.add(tx("Ideal para Android 11+ (ou aparelhos abaixo do Android 15)", 13f, Pal.TEXT, true))
        note.add(
            tx("Reduz a escala interna de renderização do jogo (Leve 65%, Extremo 50%) para aliviar a GPU e estabilizar o FPS no máximo suportado pela tela.", 11f, Pal.MUTED),
            t = 4
        )
        rightCol.add(note, t = 12)
        rightCol.add(tx("• Configurado individualmente para este jogo.", 11f, Pal.MUTED), t = 8)

        val btRow = LinearLayout(this)
        btRow.add(btn("↺  Original", primary = false) { resetBurik() }, w = WRAP, r = 10)
        btRow.add(btn("Aplicar", primary = true) { saveBurik() }, w = 0, weight = 1f)
        rightCol.add(btRow, t = 16)

        val sc = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(rightCol)
        }
        root.add(sc, w = 0, h = MATCH, weight = 0.58f, l = 18)
        return root
    }

    private fun buildSensi(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(14))
        }
        root.add(subHeader("Sensibilidade (Ponteiro)") { showPane(menuPane) })

        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        sEnable = styledSwitch { on ->
            if (!sUpd) {
                sOn = on
                renderSensi()
            }
        }
        col.add(toggleCard("Ativar Sensibilidade Customizada", "Aplica automaticamente ao abrir o jogo via JOGAR", sEnable), t = 12)

        val slidersCard = card().apply { setPadding(dp(16), dp(14), dp(16), dp(14)) }
        sValLabel = tx("", 13f, Pal.GREEN, true)
        slidersCard.add(sValLabel, b = 10)

        slidersCard.add(tx("Eixo X (Horizontal)", 12f, Pal.TEXT, true))
        sSeekX = SeekBar(this).apply {
            max = 9
            tintSeek(this)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) {
                    if (!sUpd && user) {
                        sX = p + 1
                        renderSensi()
                    }
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        slidersCard.add(sSeekX, t = 4, b = 12)

        slidersCard.add(tx("Eixo Y (Vertical)", 12f, Pal.TEXT, true))
        sSeekY = SeekBar(this).apply {
            max = 9
            tintSeek(this)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) {
                    if (!sUpd && user) {
                        sY = p + 1
                        renderSensi()
                    }
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        slidersCard.add(sSeekY, t = 4)
        col.add(slidersCard, t = 12)

        val btRow = LinearLayout(this)
        btRow.add(btn("↺  Restaurar Original", primary = false) {
            sOn = false
            sX = 5
            sY = 5
            store.sensiOn = false
            store.sensiX = 5
            store.sensiY = 5
            renderSensi()
            Thread {
                Engine.resetSensi(this)
                runOnUiThread { rootFl.banner("Sensibilidade restaurada") }
            }.start()
        }, w = WRAP, r = 10)
        btRow.add(btn("Aplicar Agora", primary = true) {
            store.sensiOn = sOn
            store.sensiX = sX
            store.sensiY = sY
            Thread {
                val ok = if (sOn) Engine.applySensi(this, sX, sY) else {
                    Engine.resetSensi(this)
                    true
                }
                runOnUiThread {
                    if (ok) {
                        rootFl.banner(if (sOn) "Sensibilidade aplicada (nível ${Engine.sensiValue(sX, sY)})" else "Sensibilidade desativada")
                    } else {
                        toast("Permissão WRITE_SETTINGS necessária")
                    }
                }
            }.start()
        }, w = 0, weight = 1f)
        col.add(btRow, t = 14)

        val sc = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(col)
        }
        root.add(sc, w = MATCH, h = 0, weight = 1f)
        return root
    }

    private fun preset(i: Int) {
        cfg = when (i) {
            0 -> cfg.copy(level = 1, sharp = false, hard = false)
            1 -> cfg.copy(level = 2, sharp = true, hard = true)
            2 -> cfg.copy(level = 3, sharp = true, hard = true)
            else -> cfg
        }
        renderTexture()
    }

    private fun presetIndex(): Int = when {
        cfg.level == 1 && !cfg.sharp && !cfg.hard -> 0
        cfg.level == 2 && cfg.sharp && cfg.hard -> 1
        cfg.level == 3 && cfg.sharp && cfg.hard -> 2
        else -> 3
    }

    private fun renderTexture() {
        upd = true
        sample.update(cfg.level, cfg.sharp)
        seek.progress = cfg.level
        swSharp.isChecked = cfg.sharp
        swHard.isChecked = cfg.hard
        swEnable.isChecked = cfg.enabled
        swDrv.isChecked = cfg.drv
        levelName.text = Engine.LEVELS[cfg.level]

        val pi = presetIndex()
        chips.forEachIndexed { idx, tv ->
            val on = idx == pi
            tv.background = if (on) shape(Pal.GREEN, dp(16).toFloat()) else null
            tv.setTextColor(if (on) Pal.ON_GREEN else Pal.TEXT)
        }
        upd = false
    }

    private fun renderBurik() {
        bUpd = true
        bSample.updateScale(Engine.BURIK_F[bLv])
        bSeek.progress = bLv
        bEnable.isChecked = bOn
        bName.text = Engine.BURIK[bLv]
        bChips.forEachIndexed { idx, tv ->
            val on = idx == bLv
            tv.background = if (on) shape(Pal.GREEN, dp(16).toFloat()) else null
            tv.setTextColor(if (on) Pal.ON_GREEN else Pal.TEXT)
        }
        bUpd = false
    }

    private fun renderSensi() {
        sUpd = true
        sEnable.isChecked = sOn
        sSeekX.progress = sX - 1
        sSeekY.progress = sY - 1
        val ptrVal = Engine.sensiValue(sX, sY)
        sValLabel.text = "X: $sX/10  ·  Y: $sY/10  ·  pointer_speed = ${if (ptrVal > 0) "+$ptrVal" else ptrVal}"
        sUpd = false
    }

    private fun saveTexture() {
        store.save(pkg, cfg)
        Thread {
            val res = Engine.apply(this, pkg, cfg)
            runOnUiThread {
                if (res.startsWith("ERROR")) {
                    toast("Falha ao aplicar. Verifique se o Shizuku está ativo.")
                } else {
                    rootFl.banner(
                        if (cfg.enabled) "Pixel Lab ${Engine.LEVELS[cfg.level]} salvo"
                        else "Pixel Lab desativado"
                    )
                }
            }
        }.start()
    }

    private fun resetAllTexture() {
        cfg = cfg.copy(enabled = false, level = 0, sharp = false, hard = false)
        store.save(pkg, cfg)
        renderTexture()
        Thread {
            val res = Engine.apply(this, pkg, cfg)
            runOnUiThread {
                if (res.startsWith("ERROR")) toast("Falha. Verifique o Shizuku.")
                else rootFl.banner("Pixel Lab restaurado para Normal")
            }
        }.start()
    }

    private fun saveBurik() {
        store.setBurikOn(pkg, bOn)
        store.setBurikLv(pkg, bLv)
        val lv = if (bOn) bLv else 0
        Thread {
            val ok = Engine.applyBurik(this, pkg, lv)
            runOnUiThread {
                if (!ok) {
                    toast("Falha. Verifique Shizuku e Android 11+.")
                } else {
                    rootFl.banner(
                        if (lv == 0) "Modo Leve desativado (Original)"
                        else "Modo Leve ${Engine.BURIK[lv]} ativo"
                    )
                }
            }
        }.start()
    }

    private fun resetBurik() {
        bOn = false
        bLv = 0
        store.setBurikOn(pkg, false)
        store.setBurikLv(pkg, 0)
        renderBurik()
        Thread {
            Engine.resetBurik(listOf(pkg))
            runOnUiThread { rootFl.banner("Modo Leve restaurado para Original") }
        }.start()
    }

    private fun showPane(target: View) {
        menuPane.visibility = if (target === menuPane) View.VISIBLE else View.GONE
        texPane.visibility = if (target === texPane) View.VISIBLE else View.GONE
        burikPane.visibility = if (target === burikPane) View.VISIBLE else View.GONE
        sensiPane.visibility = if (target === sensiPane) View.VISIBLE else View.GONE
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (menuPane.visibility != View.VISIBLE) {
            showPane(menuPane)
        } else {
            super.onBackPressed()
        }
    }

    private fun play() {
        if (!ShizukuShell.ready(this)) {
            toast("Ative o Shizuku primeiro")
            finish()
            return
        }
        rootFl.banner("Preparando $gameName...")
        val tex = store.cfg(pkg)
        val burikLv = if (store.burikOn(pkg)) store.burikLv(pkg) else 0
        val useSensi = store.sensiOn
        val sx = store.sensiX
        val sy = store.sensiY

        try {
            val intent = Intent(this, OverlayService::class.java)
                .putExtra("pkg", pkg)
                .putExtra("ov", store.overlayOn)
            startForegroundService(intent)
        } catch (_: Exception) {
        }

        Thread {
            Engine.apply(this, pkg, tex)
            if (Engine.burikSupported) {
                Engine.applyBurik(this, pkg, burikLv)
            }
            if (useSensi) {
                Engine.applySensi(this, sx, sy)
            }
            Engine.forceStop(pkg)
            try {
                Thread.sleep(550L)
            } catch (_: InterruptedException) {
            }
            runOnUiThread {
                val launch = packageManager.getLaunchIntentForPackage(pkg)
                if (launch != null) {
                    startActivity(launch)
                } else {
                    toast("Não foi possível abrir o jogo")
                }
            }
        }.start()
    }

    private fun toast(s: String) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    }
}
