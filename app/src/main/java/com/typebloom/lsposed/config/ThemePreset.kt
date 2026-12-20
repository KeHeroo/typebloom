package com.typebloom.lsposed.config

import android.graphics.Color

data class ThemePreset(
    val name: String,
    val subtitle: String,
    val cursorColor: Int,
    val multiplierColor: Int,
    val particleColor: Int,
    val glowColor: Int
) {
    companion object {
        val ALL = listOf(
            ThemePreset(
                name = "Sakura Bloom (Oryginał)",
                subtitle = "Różowo-biała pigułka i delikatny pył",
                cursorColor = Color.parseColor("#FBE3F0"),
                multiplierColor = Color.parseColor("#A490B5"),
                particleColor = Color.parseColor("#F4B6D6"),
                glowColor = Color.parseColor("#E88FC4")
            ),
            ThemePreset(
                name = "One UI Ice Blue",
                subtitle = "Chłodny błękit pasujący do Samsunga",
                cursorColor = Color.parseColor("#D8EEFF"),
                multiplierColor = Color.parseColor("#7AB8FF"),
                particleColor = Color.parseColor("#54A7FF"),
                glowColor = Color.parseColor("#3B82F6")
            ),
            ThemePreset(
                name = "Cyber Neon",
                subtitle = "Turkusowy kursor i fioletowy blask",
                cursorColor = Color.parseColor("#67FFF0"),
                multiplierColor = Color.parseColor("#D982FF"),
                particleColor = Color.parseColor("#5CE1E6"),
                glowColor = Color.parseColor("#A855F7")
            ),
            ThemePreset(
                name = "Sunset Gold",
                subtitle = "Ciepłe złoto i brzoskwiniowe iskry",
                cursorColor = Color.parseColor("#FFF0C2"),
                multiplierColor = Color.parseColor("#FBBF24"),
                particleColor = Color.parseColor("#FB923C"),
                glowColor = Color.parseColor("#F59E0B")
            ),
            ThemePreset(
                name = "Emerald Mint",
                subtitle = "Świeża mięta i szmaragdowy pył",
                cursorColor = Color.parseColor("#D1FAE5"),
                multiplierColor = Color.parseColor("#6EE7B7"),
                particleColor = Color.parseColor("#34D399"),
                glowColor = Color.parseColor("#10B981")
            )
        )
    }
}
