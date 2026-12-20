package com.typebloom.lsposed.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.typebloom.lsposed.R

object ColorPickerDialog {

    private val QUICK_SWATCHES = listOf(
        "#FBE3F0", "#F4B6D6", "#E88FC4", "#A490B5",
        "#67FFF0", "#54A7FF", "#FBBF24", "#34D399", "#FFFFFF"
    )

    fun show(
        context: Context,
        title: String,
        initialColor: Int,
        onColorSelected: (Int) -> Unit
    ) {
        val view = LayoutInflater.from(context).inflate(R.layout.dialog_color_picker, null)
        val preview = view.findViewById<View>(R.id.view_color_preview)
        val swatchesRow = view.findViewById<LinearLayout>(R.id.swatches_row)
        val seekR = view.findViewById<SeekBar>(R.id.seek_r)
        val seekG = view.findViewById<SeekBar>(R.id.seek_g)
        val seekB = view.findViewById<SeekBar>(R.id.seek_b)
        val tvR = view.findViewById<TextView>(R.id.tv_r)
        val tvG = view.findViewById<TextView>(R.id.tv_g)
        val tvB = view.findViewById<TextView>(R.id.tv_b)
        val etHex = view.findViewById<TextInputEditText>(R.id.et_hex_color)

        var currentColor = initialColor
        var updatingFromCode = false

        fun applyColor(color: Int, updateHexText: Boolean) {
            currentColor = color
            val r = Color.red(color)
            val g = Color.green(color)
            val b = Color.blue(color)

            updatingFromCode = true
            seekR.progress = r
            seekG.progress = g
            seekB.progress = b
            tvR.text = "R: $r"
            tvG.text = "G: $g"
            tvB.text = "B: $b"
            preview.background = GradientDrawable().apply {
                cornerRadius = 16f * context.resources.displayMetrics.density
                setColor(color)
            }
            if (updateHexText) {
                etHex.setText(String.format("#%02X%02X%02X", r, g, b))
            }
            updatingFromCode = false
        }

        // Swatches
        val density = context.resources.displayMetrics.density
        for (hex in QUICK_SWATCHES) {
            val c = Color.parseColor(hex)
            val dot = View(context).apply {
                val sz = (26f * density).toInt()
                val lp = LinearLayout.LayoutParams(sz, sz)
                lp.marginEnd = (6f * density).toInt()
                layoutParams = lp
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(c)
                    setStroke((1.5f * density).toInt(), Color.argb(120, 255, 255, 255))
                }
                setOnClickListener { applyColor(c, updateHexText = true) }
            }
            swatchesRow.addView(dot)
        }

        val seekListener = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (updatingFromCode) return
                applyColor(Color.rgb(seekR.progress, seekG.progress, seekB.progress), updateHexText = true)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        }
        seekR.setOnSeekBarChangeListener(seekListener)
        seekG.setOnSeekBarChangeListener(seekListener)
        seekB.setOnSeekBarChangeListener(seekListener)

        etHex.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (updatingFromCode) return
                val raw = s?.toString()?.trim() ?: return
                if (raw.length == 7 && raw.startsWith("#")) {
                    runCatching {
                        val parsed = Color.parseColor(raw)
                        applyColor(parsed, updateHexText = false)
                    }
                }
            }
        })

        applyColor(initialColor, updateHexText = true)

        MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setView(view)
            .setNegativeButton("Anuluj", null)
            .setPositiveButton("Zapisz") { _, _ -> onColorSelected(currentColor) }
            .show()
    }

    fun toHex(color: Int): String {
        return String.format("#%02X%02X%02X", Color.red(color), Color.green(color), Color.blue(color))
    }
}
