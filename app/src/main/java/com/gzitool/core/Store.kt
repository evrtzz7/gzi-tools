package com.gzitools.core

import android.content.Context
import android.content.SharedPreferences

/**
 * Persistent SharedPreferences store for GZI TOOLS settings and per-game profiles.
 */
class Store(ctx: Context) {
    private val p: SharedPreferences = ctx.getSharedPreferences("gzi", Context.MODE_PRIVATE)

    var games: List<String>
        get() = (p.getString("games", "") ?: "")
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        set(v) {
            p.edit().putString("games", v.distinct().joinToString(",")).apply()
        }

    var overlayOn: Boolean
        get() = p.getBoolean("ov", true)
        set(v) = p.edit().putBoolean("ov", v).apply()

    var hy: Int
        get() = p.getInt("hy", -1)
        set(v) = p.edit().putInt("hy", v).apply()

    /** 0 = left edge, 1 = right edge */
    var handleSide: Int
        get() = p.getInt("hside", 0).coerceIn(0, 1)
        set(v) = p.edit().putInt("hside", v.coerceIn(0, 1)).apply()

    var autoRevert: Boolean
        get() = p.getBoolean("auto_rev", true)
        set(v) = p.edit().putBoolean("auto_rev", v).apply()

    var xhOn: Boolean
        get() = p.getBoolean("xh.on", false)
        set(v) = p.edit().putBoolean("xh.on", v).apply()

    var xhStyle: Int
        get() = p.getInt("xh.st", 0)
        set(v) = p.edit().putInt("xh.st", v).apply()

    var xhSize: Int
        get() = p.getInt("xh.sz", 60)
        set(v) = p.edit().putInt("xh.sz", v).apply()

    var xhColor: Int
        get() = p.getInt("xh.co", 0)
        set(v) = p.edit().putInt("xh.co", v).apply()

    var xhAlpha: Int
        get() = p.getInt("xh.al", 100).coerceIn(25, 100)
        set(v) = p.edit().putInt("xh.al", v.coerceIn(25, 100)).apply()

    var xhOffX: Int
        get() = p.getInt("xh.ox", 0).coerceIn(-60, 60)
        set(v) = p.edit().putInt("xh.ox", v.coerceIn(-60, 60)).apply()

    var xhOffY: Int
        get() = p.getInt("xh.oy", 0).coerceIn(-60, 60)
        set(v) = p.edit().putInt("xh.oy", v.coerceIn(-60, 60)).apply()

    // Per-game Grafik Burik settings (with fallback to legacy global keys)
    fun burikOn(pkg: String): Boolean =
        if (p.contains("$pkg.bk.on")) p.getBoolean("$pkg.bk.on", false)
        else p.getBoolean("bk.on", false)

    fun setBurikOn(pkg: String, v: Boolean) {
        p.edit().putBoolean("$pkg.bk.on", v).putBoolean("bk.on", v).apply()
    }

    fun burikLv(pkg: String): Int =
        if (p.contains("$pkg.bk.lv")) p.getInt("$pkg.bk.lv", 1)
        else p.getInt("bk.lv", 1)

    fun setBurikLv(pkg: String, v: Int) {
        p.edit().putInt("$pkg.bk.lv", v).putInt("bk.lv", v).apply()
    }

    var sensiOn: Boolean
        get() = p.getBoolean("sn.on", false)
        set(v) = p.edit().putBoolean("sn.on", v).apply()

    var sensiX: Int
        get() = p.getInt("sn.x", 5).coerceIn(1, 10)
        set(v) = p.edit().putInt("sn.x", v.coerceIn(1, 10)).apply()

    var sensiY: Int
        get() = p.getInt("sn.y", 5).coerceIn(1, 10)
        set(v) = p.edit().putInt("sn.y", v.coerceIn(1, 10)).apply()

    var sensiOrig: String
        get() = p.getString("sn.o", "") ?: ""
        set(v) = p.edit().putString("sn.o", v).apply()

    var resoPct: Int
        get() = p.getInt("rs.pct", 100)
        set(v) = p.edit().putInt("rs.pct", v).apply()

    var resoBase: String
        get() = p.getString("rs.base", "") ?: ""
        set(v) = p.edit().putString("rs.base", v).apply()

    fun has(pkg: String): Boolean = p.contains("$pkg.lvl")

    fun cfg(pkg: String): TexCfg = TexCfg(
        enabled = p.getBoolean("$pkg.en", false),
        level = p.getInt("$pkg.lvl", 2),
        sharp = p.getBoolean("$pkg.sh", true),
        hard = p.getBoolean("$pkg.hd", true),
        drv = p.getBoolean("$pkg.an", true)
    )

    fun save(pkg: String, c: TexCfg) {
        p.edit()
            .putBoolean("$pkg.en", c.enabled)
            .putInt("$pkg.lvl", c.level)
            .putBoolean("$pkg.sh", c.sharp)
            .putBoolean("$pkg.hd", c.hard)
            .putBoolean("$pkg.an", c.drv)
            .apply()
    }
}
