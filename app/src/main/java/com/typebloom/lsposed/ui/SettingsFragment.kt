package com.typebloom.lsposed.ui

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import com.typebloom.lsposed.R
import com.typebloom.lsposed.config.BloomConfig
import com.typebloom.lsposed.config.PrefsManager
import java.util.Locale
import kotlin.math.roundToInt

class SettingsFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_settings, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        bindAll(view)
    }

    private fun bindAll(view: View) {
        val ctx = requireContext()
        val cfg = PrefsManager.load(ctx)

        // Colors
        bindColorRow(
            row = view.findViewById(R.id.row_color_cursor),
            dot = view.findViewById(R.id.dot_color_cursor),
            hexTv = view.findViewById(R.id.tv_color_cursor_hex),
            title = "Kolor kursora",
            initialColor = cfg.cursorColor
        ) { picked -> PrefsManager.update(ctx) { it.copy(cursorColor = picked) } }

        bindColorRow(
            row = view.findViewById(R.id.row_color_multiplier),
            dot = view.findViewById(R.id.dot_color_multiplier),
            hexTv = view.findViewById(R.id.tv_color_multiplier_hex),
            title = "Kolor mnożnika",
            initialColor = cfg.multiplierColor
        ) { picked -> PrefsManager.update(ctx) { it.copy(multiplierColor = picked) } }

        bindColorRow(
            row = view.findViewById(R.id.row_color_particles),
            dot = view.findViewById(R.id.dot_color_particles),
            hexTv = view.findViewById(R.id.tv_color_particles_hex),
            title = "Kolor cząsteczek usuwania",
            initialColor = cfg.particleColor
        ) { picked -> PrefsManager.update(ctx) { it.copy(particleColor = picked) } }

        bindColorRow(
            row = view.findViewById(R.id.row_color_glow),
            dot = view.findViewById(R.id.dot_color_glow),
            hexTv = view.findViewById(R.id.tv_color_glow_hex),
            title = "Kolor poświaty / blasku",
            initialColor = cfg.glowColor
        ) { picked -> PrefsManager.update(ctx) { it.copy(glowColor = picked) } }

        // Multiplier
        val swMult = view.findViewById<MaterialSwitch>(R.id.switch_multiplier)
        swMult.isChecked = cfg.multiplierEnabled
        swMult.setOnCheckedChangeListener { _, checked ->
            PrefsManager.update(ctx) { it.copy(multiplierEnabled = checked) }
        }

        val tvMultMin = view.findViewById<TextView>(R.id.tv_mult_min)
        val slMultMin = view.findViewById<Slider>(R.id.slider_mult_min)
        slMultMin.value = cfg.multiplierMinCombo.toFloat().coerceIn(1f, 10f)
        tvMultMin.text = "Pokazuj od: x${slMultMin.value.toInt()}"
        slMultMin.addOnChangeListener { _, value, _ ->
            val v = value.toInt()
            tvMultMin.text = "Pokazuj od: x$v"
            PrefsManager.update(ctx) { it.copy(multiplierMinCombo = v) }
        }

        val tvMultSize = view.findViewById<TextView>(R.id.tv_mult_size)
        val slMultSize = view.findViewById<Slider>(R.id.slider_mult_size)
        slMultSize.value = (cfg.multiplierSizePercent / 5 * 5).toFloat().coerceIn(45f, 130f)
        tvMultSize.text = "Skala rozmiaru mnożnika: ${slMultSize.value.toInt()}%"
        slMultSize.addOnChangeListener { _, value, _ ->
            val v = value.toInt()
            tvMultSize.text = "Skala rozmiaru mnożnika: $v%"
            PrefsManager.update(ctx) { it.copy(multiplierSizePercent = v) }
        }

        val tvMultTimeout = view.findViewById<TextView>(R.id.tv_mult_timeout)
        val slMultTimeout = view.findViewById<Slider>(R.id.slider_mult_timeout)
        slMultTimeout.value = (cfg.multiplierTimeoutMs / 100 * 100).toFloat().coerceIn(400f, 3000f)
        tvMultTimeout.text = "Czas wygasania combo: ${slMultTimeout.value.toInt()} ms"
        slMultTimeout.addOnChangeListener { _, value, _ ->
            val v = value.toInt()
            tvMultTimeout.text = "Czas wygasania combo: $v ms"
            PrefsManager.update(ctx) { it.copy(multiplierTimeoutMs = v) }
        }

        // Elastic Cursor
        val swCursor = view.findViewById<MaterialSwitch>(R.id.switch_cursor)
        swCursor.isChecked = cfg.cursorEnabled
        swCursor.setOnCheckedChangeListener { _, checked ->
            PrefsManager.update(ctx) { it.copy(cursorEnabled = checked) }
        }

        val swHideSys = view.findViewById<MaterialSwitch>(R.id.switch_hide_sys_cursor)
        swHideSys.isChecked = cfg.hideSystemCursor
        swHideSys.setOnCheckedChangeListener { _, checked ->
            PrefsManager.update(ctx) { it.copy(hideSystemCursor = checked) }
        }

        val swBlink = view.findViewById<MaterialSwitch>(R.id.switch_smooth_blink)
        swBlink.isChecked = cfg.smoothBlink
        swBlink.setOnCheckedChangeListener { _, checked ->
            PrefsManager.update(ctx) { it.copy(smoothBlink = checked) }
        }

        val tvCursorW = view.findViewById<TextView>(R.id.tv_cursor_width)
        val slCursorW = view.findViewById<Slider>(R.id.slider_cursor_width)
        val snappedW = ((cfg.cursorWidthDp * 2f).roundToInt() / 2f).coerceIn(2.0f, 8.0f)
        slCursorW.value = snappedW
        tvCursorW.text = String.format(Locale.US, "Grubość kursora: %.1f dp", snappedW)
        slCursorW.addOnChangeListener { _, value, _ ->
            tvCursorW.text = String.format(Locale.US, "Grubość kursora: %.1f dp", value)
            PrefsManager.update(ctx) { it.copy(cursorWidthDp = value) }
        }

        val tvJelly = view.findViewById<TextView>(R.id.tv_jelly_stretch)
        val slJelly = view.findViewById<Slider>(R.id.slider_jelly_stretch)
        slJelly.value = (cfg.jellyStretchPercent / 10 * 10).toFloat().coerceIn(0f, 200f)
        tvJelly.text = "Rozciąganie kursora (jelly): ${slJelly.value.toInt()}%"
        slJelly.addOnChangeListener { _, value, _ ->
            val v = value.toInt()
            tvJelly.text = "Rozciąganie kursora (jelly): $v%"
            PrefsManager.update(ctx) { it.copy(jellyStretchPercent = v) }
        }

        // Typing, Paste & Particles
        val swTyping = view.findViewById<MaterialSwitch>(R.id.switch_typing_anim)
        swTyping.isChecked = cfg.typingAnimEnabled
        swTyping.setOnCheckedChangeListener { _, checked ->
            PrefsManager.update(ctx) { it.copy(typingAnimEnabled = checked) }
        }

        val swPaste = view.findViewById<MaterialSwitch>(R.id.switch_paste_anim)
        swPaste.isChecked = cfg.pasteAnimEnabled
        swPaste.setOnCheckedChangeListener { _, checked ->
            PrefsManager.update(ctx) { it.copy(pasteAnimEnabled = checked) }
        }

        val swParticles = view.findViewById<MaterialSwitch>(R.id.switch_particles)
        swParticles.isChecked = cfg.particlesEnabled
        swParticles.setOnCheckedChangeListener { _, checked ->
            PrefsManager.update(ctx) { it.copy(particlesEnabled = checked) }
        }

        val tvSpeed = view.findViewById<TextView>(R.id.tv_anim_speed)
        val slSpeed = view.findViewById<Slider>(R.id.slider_anim_speed)
        val snappedSpeed = ((cfg.animSpeed * 10f).roundToInt() / 10f).coerceIn(0.5f, 2.0f)
        slSpeed.value = snappedSpeed
        tvSpeed.text = String.format(Locale.US, "Prędkość animacji: %.1fx", snappedSpeed)
        slSpeed.addOnChangeListener { _, value, _ ->
            tvSpeed.text = String.format(Locale.US, "Prędkość animacji: %.1fx", value)
            PrefsManager.update(ctx) { it.copy(animSpeed = value) }
        }

        val tvPCount = view.findViewById<TextView>(R.id.tv_particle_count)
        val slPCount = view.findViewById<Slider>(R.id.slider_particle_count)
        slPCount.value = (cfg.particleCount / 2 * 2).toFloat().coerceIn(4f, 28f)
        tvPCount.text = "Gęstość cząsteczek: ${slPCount.value.toInt()}"
        slPCount.addOnChangeListener { _, value, _ ->
            val v = value.toInt()
            tvPCount.text = "Gęstość cząsteczek: $v"
            PrefsManager.update(ctx) { it.copy(particleCount = v) }
        }

        // Reset defaults (preserve app whitelist!)
        view.findViewById<MaterialButton>(R.id.btn_reset_defaults).setOnClickListener {
            val current = PrefsManager.load(ctx)
            val defaults = BloomConfig(
                useWhitelist = current.useWhitelist,
                enabledPackages = current.enabledPackages
            )
            PrefsManager.save(ctx, defaults)
            bindAll(view)
            Toast.makeText(ctx, "Przywrócono domyślne ustawienia wyglądu", Toast.LENGTH_SHORT).show()
        }
    }

    private fun bindColorRow(
        row: View,
        dot: View,
        hexTv: TextView,
        title: String,
        initialColor: Int,
        onPicked: (Int) -> Unit
    ) {
        var current = initialColor
        fun updateVisual(c: Int) {
            current = c
            hexTv.text = ColorPickerDialog.toHex(c)
            dot.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(c)
                setStroke((2f * resources.displayMetrics.density).toInt(), Color.argb(120, 255, 255, 255))
            }
        }
        updateVisual(initialColor)
        row.setOnClickListener {
            ColorPickerDialog.show(requireContext(), title, current) { picked ->
                updateVisual(picked)
                onPicked(picked)
            }
        }
    }
}
