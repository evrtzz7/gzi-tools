package com.gzitools.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.gzitools.core.ShizukuShell
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuProvider

/**
 * Onboarding screen guiding the user through Android system permissions and Shizuku activation.
 */
class OnboardActivity : Activity() {
    private lateinit var st1: TextView
    private lateinit var st2: TextView
    private lateinit var b1: TextView
    private lateinit var b2: TextView
    private lateinit var go: TextView

    private var act1: () -> Unit = {}
    private var act2: () -> Unit = {}

    private val permL = Shizuku.OnRequestPermissionResultListener { _, _ ->
        runOnUiThread { refresh() }
    }
    private val binderL = Shizuku.OnBinderReceivedListener {
        runOnUiThread { refresh() }
    }
    private val deadL = Shizuku.OnBinderDeadListener {
        runOnUiThread { refresh() }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(24))
        }

        val topRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        topRow.add(tx("ATIVAÇÃO DO SISTEMA", 11f, Pal.GREEN, true).apply {
            letterSpacing = 0.2f
        }, w = 0, weight = 1f)
        topRow.add(pill("OPEN SOURCE"), w = WRAP)
        col.add(topRow)

        col.add(tx("GZI TOOLS", 30f, Pal.TEXT, true), t = 4)
        col.add(
            tx("Conclua as 2 etapas abaixo para liberar todos os ajustes gráficos e o painel flutuante.", 13f, Pal.MUTED),
            t = 6,
            b = 20
        )

        val c1 = card(accent = true)
        c1.add(tx("01  Permissões do Android", 16f, Pal.TEXT, true))
        c1.add(
            tx("Obrigatório: \"Modificar configurações do sistema\" e \"Sobrepor a outros apps\".", 12f, Pal.MUTED),
            t = 6
        )
        st1 = tx("", 13f, Pal.WARN, true)
        c1.add(st1, t = 10)
        b1 = btn("Conceder Permissão", primary = false) { act1() }
        c1.add(b1, t = 12)
        col.add(c1)

        val c2 = card(accent = true)
        c2.add(tx("02  Ativação do Shizuku", 16f, Pal.TEXT, true))
        c2.add(
            tx("O Shizuku fornece acesso shell seguro (sem root) para aplicar driver gráfico, escala e resolução. Abra o Shizuku, inicie via Depuração Sem Fio e autorize o GZI TOOLS.", 12f, Pal.MUTED),
            t = 6
        )
        st2 = tx("", 13f, Pal.WARN, true)
        c2.add(st2, t = 10)
        b2 = btn("Abrir Shizuku", primary = false) { act2() }
        c2.add(b2, t = 12)
        col.add(c2, t = 14)

        go = btn("CONTINUAR", primary = true) { finish() }
        col.add(go, t = 22)

        col.add(
            tx("Projeto Open Source · Licença MIT", 11f, Pal.MUTED).apply {
                gravity = Gravity.CENTER
            },
            t = 18
        )

        val root = FrameLayout(this).apply {
            addView(GridBg(this@OnboardActivity), FrameLayout.LayoutParams(MATCH, MATCH))
            addView(ScrollView(this@OnboardActivity).apply {
                isVerticalScrollBarEnabled = false
                addView(col)
            }, FrameLayout.LayoutParams(MATCH, MATCH))
        }
        setContentView(root)

        Shizuku.addRequestPermissionResultListener(permL)
        Shizuku.addBinderReceivedListener(binderL)
        Shizuku.addBinderDeadListener(deadL)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permL)
        Shizuku.removeBinderReceivedListener(binderL)
        Shizuku.removeBinderDeadListener(deadL)
        super.onDestroy()
    }

    private fun refresh() {
        val canWrite = ShizukuShell.perms(this)
        if (canWrite) {
            st1.text = "● Concluído"
            st1.setTextColor(Pal.GREEN)
            b1.visibility = View.GONE
        } else {
            st1.text = if (!Settings.System.canWrite(this)) {
                "● Pendente: modificar configurações do sistema"
            } else {
                "● Pendente: sobrepor a outros apps"
            }
            st1.setTextColor(Pal.WARN)
            b1.visibility = View.VISIBLE
            act1 = {
                val action = if (!Settings.System.canWrite(this)) {
                    Settings.ACTION_MANAGE_WRITE_SETTINGS
                } else {
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION
                }
                startActivity(Intent(action, Uri.parse("package:$packageName")))
            }
        }

        val installed = ShizukuShell.installed(this)
        val alive = ShizukuShell.alive()
        val granted = alive && ShizukuShell.granted()
        b2.visibility = View.VISIBLE

        when {
            granted -> {
                st2.text = "● Concluído — Shizuku ativo"
                st2.setTextColor(Pal.GREEN)
                b2.visibility = View.GONE
            }
            !installed -> {
                st2.text = "● Shizuku não instalado"
                st2.setTextColor(Pal.WARN)
                b2.text = "Baixar Shizuku"
                act2 = {
                    startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/"))
                    )
                }
            }
            !alive -> {
                st2.text = "● Shizuku parado (inicie pelo app Shizuku)"
                st2.setTextColor(Pal.WARN)
                b2.text = "Abrir Shizuku"
                act2 = {
                    val i = packageManager.getLaunchIntentForPackage(ShizukuProvider.MANAGER_APPLICATION_ID)
                    if (i != null) startActivity(i) else toast("Não foi possível abrir o Shizuku")
                }
            }
            else -> {
                st2.text = "● Shizuku ativo, aguardando autorização"
                st2.setTextColor(Pal.WARN)
                b2.text = "Autorizar GZI TOOLS"
                act2 = {
                    try {
                        Shizuku.requestPermission(100)
                    } catch (e: Throwable) {
                        toast("Falha: ${e.message}")
                    }
                }
            }
        }

        val ok = canWrite && granted
        go.alpha = if (ok) 1.0f else 0.35f
        go.isEnabled = ok
    }

    private fun toast(s: String) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    }
}
