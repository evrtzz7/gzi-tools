package com.gzitools.core

/**
 * Per-game Pixel Lab (ANGLE texture filter) configuration.
 */
data class TexCfg(
    val enabled: Boolean = false,
    val level: Int = 2,
    val sharp: Boolean = true,
    val hard: Boolean = true,
    val drv: Boolean = true
)
