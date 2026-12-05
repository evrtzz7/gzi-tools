package com.gzitools.core

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.provider.Settings

/**
 * Core system engine for Pixel Lab (ANGLE), Grafik Burik (downscaling),
 * display resolution/DPI, and pointer sensitivity.
 */
object Engine {
    val LEVELS = listOf("Normal", "Suave", "8-Bit", "Bloco", "Mosaico")
    val BURIK = listOf("Original", "Leve", "Extremo")
    val BURIK_F = floatArrayOf(1.0f, 0.65f, 0.5f)

    private const val ANGLE_PKGS_KEY = "angle_gl_driver_selection_pkgs"
    private const val ANGLE_VALS_KEY = "angle_gl_driver_selection_values"
    private const val ANGLE_DRV_VAL = "angle"
    private const val ANGLE_EGL_FEATURES_KEY = "angle_egl_features"
    private const val ANGLE_PROP_OVERRIDES = "debug.angle.feature_overrides_enabled"

    private const val FEAT_NEAREST = "forceNearestFiltering"
    private const val FEAT_NEAREST_MIP = "forceNearestMipFiltering"
    private const val FEAT_LOD_OFFSET = "forceTextureLodOffset"

    private val COMPAT_DOWNSCALE_IDS = arrayOf(
        "DOWNSCALE_80",
        "DOWNSCALE_60",
        "DOWNSCALE_50",
        "DOWNSCALE_40"
    )

    val supported: Boolean
        get() = Build.VERSION.SDK_INT >= 35

    val burikSupported: Boolean
        get() = Build.VERSION.SDK_INT >= 30

    private fun features(c: TexCfg): String {
        val list = mutableListOf<String>()
        if (c.sharp) list.add(FEAT_NEAREST)
        if (c.hard) list.add(FEAT_NEAREST_MIP)
        if (c.level in 1..4) list.add("$FEAT_LOD_OFFSET${c.level}")
        return list.joinToString(":")
    }

    private fun featureCmd(f: String): String =
        if (f.isEmpty()) {
            "settings delete global $ANGLE_EGL_FEATURES_KEY\nsetprop $ANGLE_PROP_OVERRIDES ''\n"
        } else {
            "settings put global $ANGLE_EGL_FEATURES_KEY '$f'\nsetprop $ANGLE_PROP_OVERRIDES '$f'\n"
        }

    fun apply(ctx: Context, pkg: String, c: TexCfg): String {
        if (!supported) return ""
        val store = Store(ctx)
        val sb = StringBuilder()

        if (c.enabled) {
            val activePkgs = if (c.drv) {
                (store.games.filter { store.cfg(it).enabled && store.cfg(it).drv } + pkg).distinct()
            } else {
                store.games.filter { it != pkg && store.cfg(it).enabled && store.cfg(it).drv }.distinct()
            }
            if (activePkgs.isEmpty()) {
                sb.append("settings delete global $ANGLE_PKGS_KEY\n")
                sb.append("settings delete global $ANGLE_VALS_KEY\n")
            } else {
                sb.append("settings put global $ANGLE_PKGS_KEY ${activePkgs.joinToString(",")}\n")
                sb.append("settings put global $ANGLE_VALS_KEY ${activePkgs.joinToString(",") { ANGLE_DRV_VAL }}\n")
            }
            sb.append(featureCmd(features(c)))
        } else {
            val remainingPkgs = store.games
                .filter { it != pkg && store.cfg(it).enabled && store.cfg(it).drv }
                .distinct()
            if (remainingPkgs.isEmpty()) {
                sb.append("settings delete global $ANGLE_PKGS_KEY\n")
                sb.append("settings delete global $ANGLE_VALS_KEY\n")
                sb.append(featureCmd(""))
            } else {
                sb.append("settings put global $ANGLE_PKGS_KEY ${remainingPkgs.joinToString(",")}\n")
                sb.append("settings put global $ANGLE_VALS_KEY ${remainingPkgs.joinToString(",") { ANGLE_DRV_VAL }}\n")
            }
        }
        return ShizukuShell.sh(sb.toString())
    }

    fun reset(ctx: Context? = null): String {
        if (!supported) return ""
        val sb = StringBuilder()
        sb.append("settings delete global $ANGLE_PKGS_KEY\n")
        sb.append("settings delete global $ANGLE_VALS_KEY\n")
        sb.append(featureCmd(""))
        if (ctx != null) {
            val st = Store(ctx)
            st.games.forEach { pkg ->
                val cur = st.cfg(pkg)
                if (cur.enabled) st.save(pkg, cur.copy(enabled = false, level = 0))
            }
        }
        return ShizukuShell.sh(sb.toString())
    }

    fun maxFps(ctx: Context): Int {
        return try {
            val dm = ctx.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
            val modes = dm.getDisplay(0).supportedModes
            val max = modes.maxOfOrNull { Math.round(it.refreshRate) } ?: 60
            listOf(144, 120, 90, 60, 45, 30).firstOrNull { it <= max + 1 } ?: 60
        } catch (_: Throwable) {
            60
        }
    }

    private fun bad(out: String): Boolean =
        out.startsWith("ERROR") ||
            Regex("error|exception|unknown|usage|invalid|not found|denied|unsupported", RegexOption.IGNORE_CASE)
                .containsMatchIn(out)

    fun applyBurik(ctx: Context, pkg: String, level: Int): Boolean {
        if (!burikSupported) return false
        if (level !in 1..2) {
            resetBurik(listOf(pkg))
            return true
        }
        val factor = BURIK_F[level]
        val fps = maxFps(ctx)
        ShizukuShell.sh("cmd game reset $pkg")
        var out = ShizukuShell.sh("cmd game set --mode 2 --downscale $factor --fps $fps $pkg")
        var ok = !bad(out)
        if (!ok) {
            out = ShizukuShell.sh("cmd game set --downscale $factor --fps $fps $pkg")
            ok = !bad(out)
        }
        if (ok) {
            ShizukuShell.sh("cmd game mode 2 $pkg")
            return true
        }
        val compatId = if (level == 1) COMPAT_DOWNSCALE_IDS[1] else COMPAT_DOWNSCALE_IDS[2]
        val sb = StringBuilder()
        for (id in COMPAT_DOWNSCALE_IDS) {
            sb.append("am compat reset $id $pkg\n")
        }
        sb.append("am compat enable $compatId $pkg\n")
        return ShizukuShell.sh(sb.toString()).contains("Enabled", ignoreCase = true)
    }

    fun resetBurik(pkgs: List<String>) {
        if (!burikSupported || pkgs.isEmpty()) return
        val cmd = pkgs.distinct().joinToString("\n") { p ->
            "cmd game reset $p\n" + COMPAT_DOWNSCALE_IDS.joinToString("\n") { "am compat reset $it $p" }
        }
        ShizukuShell.sh(cmd)
    }

    fun sensiValue(x: Int, y: Int): Int {
        val avg = (x + y) / 2.0f
        return Math.round(((avg - 5.0f) / 5.0f) * 7.0f).coerceIn(-7, 7)
    }

    fun applySensi(ctx: Context, x: Int, y: Int): Boolean {
        return try {
            val st = Store(ctx)
            val cr = ctx.contentResolver
            if (st.sensiOrig.isEmpty()) {
                st.sensiOrig = Settings.System.getInt(cr, "pointer_speed", 0).toString()
            }
            val v = sensiValue(x, y)
            Settings.System.putInt(cr, "pointer_speed", v)
            Settings.System.getInt(cr, "pointer_speed", 99) == v
        } catch (_: Throwable) {
            false
        }
    }

    fun resetSensi(ctx: Context) {
        try {
            val st = Store(ctx)
            val orig = st.sensiOrig.toIntOrNull() ?: return
            Settings.System.putInt(ctx.contentResolver, "pointer_speed", orig)
            st.sensiOrig = ""
        } catch (_: Throwable) {
        }
    }

    private fun physSize(): Pair<Int, Int>? {
        val out = ShizukuShell.sh("wm size")
        val m = Regex("Physical size: (\\d+)x(\\d+)").find(out) ?: return null
        return m.groupValues[1].toInt() to m.groupValues[2].toInt()
    }

    fun setReso(pct: Int): String? {
        if (pct >= 100) {
            resetReso()
            return "Original"
        }
        val (w, h) = physSize() ?: return null
        val nw = ((w * pct) / 100 / 2) * 2
        val nh = ((h * pct) / 100 / 2) * 2
        ShizukuShell.sh("wm size ${nw}x$nh")
        return if (ShizukuShell.sh("wm size").contains("${nw}x$nh")) "${nw}x$nh" else null
    }

    fun resetReso() {
        ShizukuShell.sh("wm size reset\nwm density reset")
    }

    fun readDisplay(): List<String>? {
        val out = ShizukuShell.sh("wm size; wm density")
        val sz = Regex("Override size: (\\d+)x(\\d+)").find(out)
            ?: Regex("Physical size: (\\d+)x(\\d+)").find(out)
            ?: return null
        val dn = Regex("Override density: (\\d+)").find(out)
            ?: Regex("Physical density: (\\d+)").find(out)
        return listOf(
            sz.groupValues[1],
            sz.groupValues[2],
            dn?.groupValues?.getOrNull(1) ?: ""
        )
    }

    fun restoreBase(ctx: Context): String? {
        val st = Store(ctx)
        val parts = st.resoBase.split(",")
        if (parts.size < 3 || parts[0].isEmpty()) return null
        val w = parts[0].toIntOrNull() ?: return null
        val h = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: 0
        val ok = restoreDisplay(w, h, d)
        if (ok) st.resoBase = ""
        return if (ok) "${parts[0]}x${parts[1]}${if (parts[2].isNotEmpty()) " · ${parts[2]} dpi" else ""}" else null
    }

    fun restoreDisplay(w: Int, h: Int, d: Int): Boolean {
        val cmd = buildString {
            append("wm size ${w}x$h")
            if (d > 0) append("\nwm density $d")
        }
        ShizukuShell.sh(cmd)
        val out = ShizukuShell.sh("wm size; wm density")
        return out.contains("${w}x$h") && (d <= 0 || out.contains("density: $d"))
    }

    fun setCustom(w0: Int, h0: Int, d: Int): Pair<Boolean, String> {
        val (pw, ph) = physSize()
            ?: return false to "Falha ao ler tela. Verifique se o Shizuku está ativo."
        var w = w0
        var h = h0
        // Fix: properly swap width/height to match physical display orientation
        if ((pw < ph) != (w < h)) {
            val tmp = w
            w = h
            h = tmp
        }
        if (w < 240 || h < 240) {
            return false to "Resolução muito baixa (mínimo 240)"
        }
        if (w > pw || h > ph) {
            return false to "Máximo ${pw}x$ph (resolução nativa)"
        }
        if (d != 0 && (d < 120 || d > 900)) {
            return false to "DPI deve ficar entre 120 e 900"
        }
        ShizukuShell.sh("wm size ${w}x$h")
        if (d > 0) {
            ShizukuShell.sh("wm density $d")
        }
        val out = ShizukuShell.sh("wm size; wm density")
        val ok = out.contains("${w}x$h") && (d <= 0 || out.contains("density: $d"))
        return if (ok) {
            true to "${w}x$h${if (d > 0) " · $d dpi" else ""}"
        } else {
            false to "Alteração recusada pelo sistema"
        }
    }

    fun revertAll(ctx: Context, pkg: String) {
        val st = Store(ctx)
        reset(ctx)
        resetBurik(st.games + pkg)
        restoreBase(ctx)
        resetSensi(ctx)
        st.resoPct = 100
    }

    fun forceStop(pkg: String): String = ShizukuShell.sh("am force-stop $pkg")
}
