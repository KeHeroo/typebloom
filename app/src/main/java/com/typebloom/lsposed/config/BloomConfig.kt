package com.typebloom.lsposed.config

import android.content.SharedPreferences
import android.graphics.Color

data class BloomConfig(
    val masterEnabled: Boolean = true,
    val useWhitelist: Boolean = false,
    val enabledPackages: Set<String> = emptySet(),

    // Colors
    val cursorColor: Int = Color.parseColor("#FBE3F0"),
    val multiplierColor: Int = Color.parseColor("#A490B5"),
    val particleColor: Int = Color.parseColor("#F4B6D6"),
    val glowColor: Int = Color.parseColor("#E88FC4"),

    // Multiplier (x2, x3, x4...)
    val multiplierEnabled: Boolean = true,
    val multiplierMinCombo: Int = 2,
    val multiplierSizePercent: Int = 75,
    val multiplierTimeoutMs: Int = 1300,

    // Elastic Cursor
    val cursorEnabled: Boolean = true,
    val hideSystemCursor: Boolean = true,
    val smoothBlink: Boolean = true,
    val cursorWidthDp: Float = 3.5f,
    val jellyStretchPercent: Int = 100,

    // Typing, Paste & Erase Particles
    val typingAnimEnabled: Boolean = true,
    val pasteAnimEnabled: Boolean = true,
    val particlesEnabled: Boolean = true,
    val animSpeed: Float = 1.0f,
    val particleCount: Int = 12
) {
    fun isPackageAllowed(packageName: String): Boolean {
        if (!masterEnabled) return false
        if (!useWhitelist) return true
        return enabledPackages.contains(packageName)
    }

    companion object {
        const val MODULE_PACKAGE = "com.typebloom.lsposed"
        const val PREFS_NAME = "typebloom_prefs"

        const val KEY_MASTER_ENABLED = "master_enabled"
        const val KEY_USE_WHITELIST = "use_whitelist"
        const val KEY_ENABLED_PACKAGES = "enabled_packages"

        const val KEY_CURSOR_COLOR = "cursor_color"
        const val KEY_MULTIPLIER_COLOR = "multiplier_color"
        const val KEY_PARTICLE_COLOR = "particle_color"
        const val KEY_GLOW_COLOR = "glow_color"

        const val KEY_MULT_ENABLED = "mult_enabled"
        const val KEY_MULT_MIN_COMBO = "mult_min_combo"
        const val KEY_MULT_SIZE_PCT = "mult_size_pct"
        const val KEY_MULT_TIMEOUT_MS = "mult_timeout_ms"

        const val KEY_CURSOR_ENABLED = "cursor_enabled"
        const val KEY_HIDE_SYS_CURSOR = "hide_sys_cursor"
        const val KEY_SMOOTH_BLINK = "smooth_blink"
        const val KEY_CURSOR_WIDTH_DP = "cursor_width_dp"
        const val KEY_JELLY_STRETCH_PCT = "jelly_stretch_pct"

        const val KEY_TYPING_ANIM = "typing_anim"
        const val KEY_PASTE_ANIM = "paste_anim"
        const val KEY_PARTICLES_ENABLED = "particles_enabled"
        const val KEY_ANIM_SPEED = "anim_speed"
        const val KEY_PARTICLE_COUNT = "particle_count"

        fun fromPrefs(prefs: SharedPreferences): BloomConfig {
            val d = BloomConfig()
            val pkgs = prefs.getStringSet(KEY_ENABLED_PACKAGES, emptySet())?.toSet() ?: emptySet()
            return BloomConfig(
                masterEnabled = prefs.getBoolean(KEY_MASTER_ENABLED, d.masterEnabled),
                useWhitelist = prefs.getBoolean(KEY_USE_WHITELIST, d.useWhitelist),
                enabledPackages = pkgs,
                cursorColor = prefs.getInt(KEY_CURSOR_COLOR, d.cursorColor),
                multiplierColor = prefs.getInt(KEY_MULTIPLIER_COLOR, d.multiplierColor),
                particleColor = prefs.getInt(KEY_PARTICLE_COLOR, d.particleColor),
                glowColor = prefs.getInt(KEY_GLOW_COLOR, d.glowColor),
                multiplierEnabled = prefs.getBoolean(KEY_MULT_ENABLED, d.multiplierEnabled),
                multiplierMinCombo = prefs.getInt(KEY_MULT_MIN_COMBO, d.multiplierMinCombo),
                multiplierSizePercent = prefs.getInt(KEY_MULT_SIZE_PCT, d.multiplierSizePercent),
                multiplierTimeoutMs = prefs.getInt(KEY_MULT_TIMEOUT_MS, d.multiplierTimeoutMs),
                cursorEnabled = prefs.getBoolean(KEY_CURSOR_ENABLED, d.cursorEnabled),
                hideSystemCursor = prefs.getBoolean(KEY_HIDE_SYS_CURSOR, d.hideSystemCursor),
                smoothBlink = prefs.getBoolean(KEY_SMOOTH_BLINK, d.smoothBlink),
                cursorWidthDp = prefs.getFloat(KEY_CURSOR_WIDTH_DP, d.cursorWidthDp),
                jellyStretchPercent = prefs.getInt(KEY_JELLY_STRETCH_PCT, d.jellyStretchPercent),
                typingAnimEnabled = prefs.getBoolean(KEY_TYPING_ANIM, d.typingAnimEnabled),
                pasteAnimEnabled = prefs.getBoolean(KEY_PASTE_ANIM, d.pasteAnimEnabled),
                particlesEnabled = prefs.getBoolean(KEY_PARTICLES_ENABLED, d.particlesEnabled),
                animSpeed = prefs.getFloat(KEY_ANIM_SPEED, d.animSpeed),
                particleCount = prefs.getInt(KEY_PARTICLE_COUNT, d.particleCount)
            )
        }
    }
}
