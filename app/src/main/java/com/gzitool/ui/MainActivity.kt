package com.gzitools.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.gzitools.R
import com.gzitools.core.Engine
import com.gzitools.core.ShizukuShell
import com.gzitools.core.Store

/**
 * Main Open Source dashboard: system readiness, game library, and global settings.
 */
class MainActivity : Activity() {
    private lateinit var store: Store
    private lateinit var fl: FrameLayout
    private lateinit var list: LinearLayout
    private lateinit var count: TextView
    private lateinit var heroTitle: TextView
    private lateinit var heroSub: TextView
    private lateinit var heroBtn: TextView
    private lateinit var vShizuku: TextView
    private lateinit var vPerm: TextView
    private lateinit var vGfx: TextView

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        store = Store(this)
        setContentView(build())
        if (!ShizukuShell.ready(this)) {
            startActivity(Intent(this, OnboardActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun statusRow(name: String): Pair<View, TextView> {
        val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        r.add(tx(name, 11f, Pal.MUTED, true).apply { letterSpacing = 0.14f }, w = 0, weight = 1f)
        val v = tx("", 12f, Pal.TEXT, true)
        r.add(v, w = WRAP)
        return r to v
    }

    private fun setStat(v: TextView, ok: Boolean, s: String) {
        v.text = "● $s"
        v.setTextColor(if (ok) Pal.GREEN else Pal.WARN)
    }

    private fun build(): View {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(36))
        }

        // Header
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.logo)
            scaleType = ImageView.ScaleType.CENTER_CROP
            outlineProvider = chamferOutline(dp(10).toFloat(), true)
            clipToOutline = true
        }
        header.add(logo, w = dp(48), h = dp(48))

        val titleBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleBox.add(tx("GZI TOOLS", 22f, Pal.TEXT, true).apply { letterSpacing = 0.16f })
        titleBox.add(tx("OPEN SOURCE  //  v2.1.0", 9f, Pal.GREEN, true).apply {
            letterSpacing = 0.18f
        }, t = 2)
        header.add(titleBox, w = 0, weight = 1f, l = 12)

        val infoBtn = btn("⚙  AJUSTES", primary = false) { showSettingsDialog() }.apply {
            textSize = 11f
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        header.add(infoBtn, w = WRAP)
        content.add(header)

        // Hero status card
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ChamferBg(
                dp(20).toFloat(),
                dp(1).toFloat(),
                Color.argb(235, 8, 22, 16),
                Pal.GREEN,
                glowOn = true,
                diag = true
            )
            setPadding(dp(22), dp(20), dp(22), dp(20))
        }
        val heroTop = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        heroTop.add(tx("STATUS DO SISTEMA", 10f, Pal.GREEN, true).apply {
            letterSpacing = 0.25f
        }, w = 0, weight = 1f)
        heroTop.add(pill("ANDROID ${Build.VERSION.RELEASE}"), w = WRAP)
        hero.add(heroTop)

        heroTitle = tx("", 24f, Pal.TEXT, true)
        hero.add(heroTitle, t = 6)

        heroSub = tx("", 12f, Pal.MUTED)
        hero.add(heroSub, t = 2)

        val div = View(this).apply { setBackgroundColor(Pal.LINE) }
        hero.add(div, w = MATCH, h = 1, t = 14, b = 8)

        val (r1, v1) = statusRow("SHIZUKU")
        vShizuku = v1
        hero.add(r1, t = 6)

        val (r2, v2) = statusRow("PERMISSÕES")
        vPerm = v2
        hero.add(r2, t = 6)

        val (r3, v3) = statusRow("MOTOR GRÁFICO")
        vGfx = v3
        hero.add(r3, t = 6)

        heroBtn = btn("▶  ABRIR ARENA", primary = true) { heroAction() }
        hero.add(heroBtn, w = MATCH, t = 18)

        content.add(hero, t = 20)

        // Library header
        val libHead = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val bar = View(this).apply { setBackgroundColor(Pal.GREEN) }
        libHead.add(bar, w = dp(4), h = dp(18), r = 10)
        libHead.add(tx("BIBLIOTECA DE JOGOS", 15f, Pal.TEXT, true).apply {
            letterSpacing = 0.1f
        }, w = WRAP)
        count = tx("", 12f, Pal.MUTED, true)
        libHead.add(count, w = WRAP, l = 10)
        libHead.add(View(this), w = 0, h = 1, weight = 1f)

        val addBtn = btn("+ ADICIONAR", primary = false) { addGame() }.apply {
            textSize = 12f
            setPadding(dp(14), dp(8), dp(14), dp(8))
        }
        libHead.add(addBtn, w = WRAP)
        content.add(libHead, t = 26)

        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.add(list, t = 12)

        // Open-source footer
        val footer = tx("GZI TOOLS · Código aberto (MIT) · Sem anúncios ou gateways", 10f, Pal.MUTED).apply {
            gravity = Gravity.CENTER
        }
        content.add(footer, t = 28)

        fl = FrameLayout(this).apply {
            addView(GridBg(this@MainActivity), FrameLayout.LayoutParams(MATCH, MATCH))
            addView(ScrollView(this@MainActivity).apply {
                isVerticalScrollBarEnabled = false
                addView(content)
            }, FrameLayout.LayoutParams(MATCH, MATCH))
        }
        return fl
    }

    private fun render() {
        val alive = ShizukuShell.alive()
        val shz = alive && ShizukuShell.granted()
        val perm = ShizukuShell.perms(this)
        val ready = shz && perm

        heroTitle.text = if (ready) "PRONTO PARA JOGAR" else "ATIVAÇÃO PENDENTE"
        heroTitle.setTextColor(if (ready) Pal.GREEN else Pal.WARN)
        heroSub.text = if (ready) {
            "Tudo ativo. Escolha um jogo abaixo ou abra o painel."
        } else {
            "Conceda as permissões do Android e ative o Shizuku."
        }
        heroBtn.text = if (ready) "▶  ABRIR PRIMEIRO JOGO" else "ATIVAR AGORA"

        setStat(vShizuku, shz, when {
            shz -> "ATIVO"
            alive -> "SEM PERMISSÃO"
            else -> "DESLIGADO"
        })
        setStat(vPerm, perm, if (perm) "OK" else "PENDENTE")
        setStat(
            vGfx,
            Engine.supported || Engine.burikSupported,
            when {
                Engine.supported -> "PIXEL LAB + BURIK"
                Engine.burikSupported -> "MODO LEVE (BURIK)"
                else -> "REQUER ANDROID 11+"
            }
        )

        val games = store.games
        count.text = String.format("%02d / 12", games.size)

        list.removeAllViews()
        if (games.isEmpty()) {
            val empty = card()
            empty.add(tx("Nenhum jogo adicionado", 15f, Pal.TEXT, true))
            empty.add(
                tx("Toque em \"+ ADICIONAR\" acima para escolher seus jogos instalados.", 12f, Pal.MUTED),
                t = 4
            )
            list.add(empty, t = 4)
        } else {
            games.forEach { pkg ->
                list.add(gameCard(pkg), t = 14)
            }
        }
    }

    private fun gameCard(pkg: String): View {
        val pm = packageManager
        val name = try {
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (_: Exception) {
            pkg
        }
        val icon = try {
            drawableToBitmap(pm.getApplicationIcon(pkg))
        } catch (_: Exception) {
            null
        }

        val cut = dp(18).toFloat()
        val cardFrame = FrameLayout(this).apply {
            outlineProvider = chamferOutline(cut, true)
            clipToOutline = true
            setBackgroundColor(Pal.CARD)
            setOnLongClickListener {
                confirmRemove(pkg, name)
                true
            }
        }

        val bg = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            if (icon != null) setImageBitmap(icon)
            alpha = 0.65f
            if (Build.VERSION.SDK_INT >= 31) {
                setRenderEffect(RenderEffect.createBlurEffect(40f, 40f, Shader.TileMode.CLAMP))
            }
        }
        cardFrame.addView(bg, FrameLayout.LayoutParams(MATCH, MATCH))

        val scrim = View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.argb(242, 4, 10, 7), Color.argb(175, 4, 10, 7), Color.argb(40, 4, 10, 7))
            )
        }
        cardFrame.addView(scrim, FrameLayout.LayoutParams(MATCH, MATCH))
        cardFrame.addView(Stripes(this), FrameLayout.LayoutParams(MATCH, MATCH))

        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
        }

        val tag = if (pkg.startsWith("com.dts.freefire")) "BATTLE ROYALE" else "JOGO"
        body.add(tx("▌ $tag", 10f, Pal.GREEN, true).apply { letterSpacing = 0.22f })
        body.add(tx(name, 21f, Pal.TEXT, true), t = 4, r = 92)
        body.add(tx(pkg, 10f, Pal.MUTED), t = 2, r = 92)

        // Active tweak badges
        val badges = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val texCfg = store.cfg(pkg)
        if (Engine.supported && texCfg.enabled) {
            badges.add(pill("PIXEL LAB · ${Engine.LEVELS[texCfg.level]}"), w = WRAP, r = 6)
        }
        if (Engine.burikSupported && store.burikOn(pkg)) {
            badges.add(pill("BURIK · ${Engine.BURIK[store.burikLv(pkg)]}"), w = WRAP, r = 6)
        }
        if (store.sensiOn) {
            badges.add(pill("SENSI", Pal.CYAN, Color.argb(28, 56, 232, 255)), w = WRAP, r = 6)
        }
        if (store.overlayOn) {
            badges.add(pill("PAINEL", Pal.TEXT, Color.argb(24, 236, 253, 243)), w = WRAP)
        }
        if (badges.childCount > 0) {
            body.add(badges, t = 10)
        }

        val actions = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        actions.add(btn("▶  ABRIR ARENA", primary = true) { openSpace(pkg) }, w = WRAP, r = 8)
        actions.add(btn("✕", primary = false) { confirmRemove(pkg, name) }.apply {
            setPadding(dp(13), dp(11), dp(13), dp(11))
        }, w = WRAP)
        body.add(actions, t = 18)

        cardFrame.addView(body, FrameLayout.LayoutParams(MATCH, WRAP))

        if (icon != null) {
            val iconView = ImageView(this).apply {
                setImageBitmap(icon)
                setPadding(dp(3), dp(3), dp(3), dp(3))
                background = ChamferBg(dp(12).toFloat(), dp(2).toFloat(), Pal.CARD, Pal.GREEN, false, true)
                outlineProvider = chamferOutline(dp(12).toFloat(), true)
                clipToOutline = true
            }
            val iconLp = FrameLayout.LayoutParams(dp(78), dp(78), Gravity.TOP or Gravity.END).apply {
                setMargins(0, dp(16), dp(16), 0)
            }
            cardFrame.addView(iconView, iconLp)
        }

        val border = View(this).apply {
            background = ChamferBg(cut, dp(2).toFloat(), 0, Pal.GREEN_D, glowOn = false, diag = true)
        }
        cardFrame.addView(border, FrameLayout.LayoutParams(MATCH, MATCH))
        return cardFrame
    }

    private fun heroAction() {
        if (!ShizukuShell.ready(this)) {
            startActivity(Intent(this, OnboardActivity::class.java))
            return
        }
        val games = store.games
        if (games.isEmpty()) {
            toast("Adicione um jogo primeiro")
            addGame()
        } else {
            openSpace(games.first())
        }
    }

    private fun openSpace(pkg: String) {
        if (ShizukuShell.ready(this)) {
            startActivity(Intent(this, GameSpaceActivity::class.java).putExtra("pkg", pkg))
        } else {
            startActivity(Intent(this, OnboardActivity::class.java))
        }
    }

    private fun addGame() {
        if (!ShizukuShell.ready(this)) {
            startActivity(Intent(this, OnboardActivity::class.java))
            return
        }
        if (store.games.size >= 12) {
            toast("Limite de 12 jogos atingido")
            return
        }
        val pm = packageManager
        val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val existing = store.games.toSet()
        val apps = pm.queryIntentActivities(q, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .distinctBy { it.first }
            .filter { it.first != packageName && it.first !in existing }
            .sortedWith(
                compareByDescending<Pair<String, String>> { it.first.startsWith("com.dts.freefire") }
                    .thenBy { it.second.lowercase() }
            )

        if (apps.isEmpty()) {
            toast("Nenhum app disponível")
            return
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(8))
        }
        val searchBox = EditText(this).apply {
            hint = "Buscar jogo ou pacote..."
            setSingleLine(true)
            setTextColor(Pal.TEXT)
            setHintTextColor(Pal.MUTED)
        }
        container.add(searchBox, b = 8)

        val listView = ListView(this)
        container.add(listView, w = MATCH, h = dp(320))

        var filtered = apps
        fun makeLabels(src: List<Pair<String, String>>): List<String> = src.map { (pkg, lbl) ->
            val star = if (pkg.startsWith("com.dts.freefire")) "★ " else ""
            "$star$lbl\n$pkg"
        }

        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, makeLabels(filtered).toMutableList())
        listView.adapter = adapter

        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val query = (s?.toString() ?: "").trim().lowercase()
                filtered = if (query.isEmpty()) apps else apps.filter {
                    it.second.lowercase().contains(query) || it.first.lowercase().contains(query)
                }
                adapter.clear()
                adapter.addAll(makeLabels(filtered))
                adapter.notifyDataSetChanged()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        val dialog = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Adicionar jogo")
            .setView(container)
            .setNegativeButton("Cancelar", null)
            .create()

        listView.setOnItemClickListener { _, _, position, _ ->
            val picked = filtered[position].first
            store.games = store.games + picked
            dialog.dismiss()
            render()
            fl.banner("Jogo adicionado à biblioteca")
        }
        dialog.show()
    }

    private fun confirmRemove(pkg: String, name: String) {
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Remover $name?")
            .setMessage("Remove o jogo da biblioteca do GZI TOOLS (não desinstala o app).")
            .setPositiveButton("Remover") { _, _ ->
                store.games = store.games - pkg
                render()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun showSettingsDialog() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(10))
        }
        box.add(tx("GZI TOOLS v2.1.0-oss", 15f, Pal.GREEN, true))
        box.add(
            tx("Projeto Open Source sob Licença MIT. Código limpo, sem gateways de pagamento, sem telemetria.", 12f, Pal.MUTED),
            t = 4, b = 12
        )

        val autoRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        autoRow.add(tx("Auto-reverter após 5 min fora do jogo", 13f, Pal.TEXT), w = 0, weight = 1f, r = 8)
        autoRow.add(styledSwitch(store.autoRevert) { store.autoRevert = it }, w = WRAP)
        box.add(autoRow, b = 10)

        val sideRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        sideRow.add(tx("Alça na borda direita", 13f, Pal.TEXT), w = 0, weight = 1f, r = 8)
        sideRow.add(styledSwitch(store.handleSide == 1) { store.handleSide = if (it) 1 else 0 }, w = WRAP)
        box.add(sideRow, b = 14)

        val resetBtn = btn("↺  REVERTER TODOS OS AJUSTES", primary = false) {
            Thread {
                Engine.revertAll(this, store.games.firstOrNull() ?: "")
                runOnUiThread {
                    render()
                    fl.banner("Todos os ajustes do sistema foram restaurados")
                }
            }.start()
        }
        box.add(resetBtn)

        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Ajustes & Open Source")
            .setView(box)
            .setPositiveButton("Fechar", null)
            .show()
    }

    private fun toast(s: String) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    }
}
