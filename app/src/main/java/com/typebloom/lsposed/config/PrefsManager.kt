package com.typebloom.lsposed.config

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences

object PrefsManager {

    @Suppress("DEPRECATION")
    @SuppressLint("WorldReadableFiles")
    fun getPrefs(context: Context): SharedPreferences {
        return try {
            // LSPosed intercepts MODE_WORLD_READABLE when xposedsharedprefs=true
            context.getSharedPreferences(BloomConfig.PREFS_NAME, Context.MODE_WORLD_READABLE)
        } catch (_: SecurityException) {
            // Fallback when module is not yet active in LSPosed (still allows live preview)
            context.getSharedPreferences(BloomConfig.PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    fun load(context: Context): BloomConfig {
        return BloomConfig.fromPrefs(getPrefs(context))
    }

    fun save(context: Context, config: BloomConfig) {
        getPrefs(context).edit()
            .putBoolean(BloomConfig.KEY_MASTER_ENABLED, config.masterEnabled)
            .putBoolean(BloomConfig.KEY_USE_WHITELIST, config.useWhitelist)
            .putStringSet(BloomConfig.KEY_ENABLED_PACKAGES, HashSet(config.enabledPackages))
            .putInt(BloomConfig.KEY_CURSOR_COLOR, config.cursorColor)
            .putInt(BloomConfig.KEY_MULTIPLIER_COLOR, config.multiplierColor)
            .putInt(BloomConfig.KEY_PARTICLE_COLOR, config.particleColor)
            .putInt(BloomConfig.KEY_GLOW_COLOR, config.glowColor)
            .putBoolean(BloomConfig.KEY_MULT_ENABLED, config.multiplierEnabled)
            .putInt(BloomConfig.KEY_MULT_MIN_COMBO, config.multiplierMinCombo)
            .putInt(BloomConfig.KEY_MULT_SIZE_PCT, config.multiplierSizePercent)
            .putInt(BloomConfig.KEY_MULT_TIMEOUT_MS, config.multiplierTimeoutMs)
            .putBoolean(BloomConfig.KEY_CURSOR_ENABLED, config.cursorEnabled)
            .putBoolean(BloomConfig.KEY_HIDE_SYS_CURSOR, config.hideSystemCursor)
            .putBoolean(BloomConfig.KEY_SMOOTH_BLINK, config.smoothBlink)
            .putFloat(BloomConfig.KEY_CURSOR_WIDTH_DP, config.cursorWidthDp)
            .putInt(BloomConfig.KEY_JELLY_STRETCH_PCT, config.jellyStretchPercent)
            .putBoolean(BloomConfig.KEY_TYPING_ANIM, config.typingAnimEnabled)
            .putBoolean(BloomConfig.KEY_PASTE_ANIM, config.pasteAnimEnabled)
            .putBoolean(BloomConfig.KEY_PARTICLES_ENABLED, config.particlesEnabled)
            .putFloat(BloomConfig.KEY_ANIM_SPEED, config.animSpeed)
            .putInt(BloomConfig.KEY_PARTICLE_COUNT, config.particleCount)
            .apply()
    }

    fun update(context: Context, transform: (BloomConfig) -> BloomConfig): BloomConfig {
        val updated = transform(load(context))
        save(context, updated)
        return updated
    }
}
