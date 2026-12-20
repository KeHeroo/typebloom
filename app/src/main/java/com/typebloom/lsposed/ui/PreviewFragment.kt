package com.typebloom.lsposed.ui

import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.materialswitch.MaterialSwitch
import com.typebloom.lsposed.R
import com.typebloom.lsposed.config.PrefsManager
import com.typebloom.lsposed.config.ThemePreset
import com.typebloom.lsposed.xposed.ModuleStatus

class PreviewFragment : Fragment() {

    private lateinit var previewEditText: PreviewEditText
    private lateinit var masterSwitch: MaterialSwitch

    private val demoPasteSamples = listOf(
        "Hello, One UI 9!",
        "TypeBloom działa na S26 Ultra!",
        "Elastyczny kursor + pył ✨"
    )
    private var pasteIdx = 0

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_preview, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val ctx = requireContext()

        val statusTv = view.findViewById<TextView>(R.id.tv_lsposed_status)
        val active = ModuleStatus.isModuleActive()
        if (active) {
            statusTv.text = "LSPosed: Aktywny"
            statusTv.setTextColor(ContextCompat.getColor(ctx, R.color.status_active))
        } else {
            statusTv.text = "LSPosed: Wyłączony"
            statusTv.setTextColor(ContextCompat.getColor(ctx, R.color.status_inactive))
        }

        previewEditText = view.findViewById(R.id.et_live_preview)
        masterSwitch = view.findViewById(R.id.switch_master)

        val config = PrefsManager.load(ctx)
        masterSwitch.isChecked = config.masterEnabled
        masterSwitch.setOnCheckedChangeListener { _, isChecked ->
            PrefsManager.update(ctx) { it.copy(masterEnabled = isChecked) }
            previewEditText.refreshPreviewConfig()
        }

        view.findViewById<MaterialButton>(R.id.btn_demo_paste).setOnClickListener {
            previewEditText.requestFocus()
            val sample = demoPasteSamples[pasteIdx % demoPasteSamples.size]
            pasteIdx++
            val editable = previewEditText.text ?: return@setOnClickListener
            val pos = previewEditText.selectionEnd.coerceIn(0, editable.length)
            val prefix = if (pos > 0 && editable[pos - 1] != ' ') " " else ""
            editable.insert(pos, prefix + sample)
        }

        view.findViewById<MaterialButton>(R.id.btn_demo_clear).setOnClickListener {
            previewEditText.requestFocus()
            previewEditText.text?.clear()
        }

        buildPresets(view.findViewById(R.id.presets_container))
    }

    override fun onResume() {
        super.onResume()
        if (::previewEditText.isInitialized) {
            previewEditText.refreshPreviewConfig()
        }
        if (::masterSwitch.isInitialized) {
            masterSwitch.isChecked = PrefsManager.load(requireContext()).masterEnabled
        }
    }

    private fun buildPresets(container: LinearLayout) {
        val ctx = requireContext()
        container.removeAllViews()
        val density = resources.displayMetrics.density

        for (preset in ThemePreset.ALL) {
            val card = MaterialCardView(ctx).apply {
                radius = 16f * density
                strokeWidth = (1f * density).toInt()
                strokeColor = ContextCompat.getColor(ctx, R.color.bg_card_stroke)
                setCardBackgroundColor(ContextCompat.getColor(ctx, R.color.bg_card))
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                lp.bottomMargin = (10f * density).toInt()
                layoutParams = lp
                isClickable = true
                isFocusable = true
            }

            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                val p = (14f * density).toInt()
                setPadding(p, p, p, p)
            }

            val textCol = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val title = TextView(ctx).apply {
                text = preset.name
                setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
                textSize = 15f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
            val sub = TextView(ctx).apply {
                text = preset.subtitle
                setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                textSize = 12f
            }
            textCol.addView(title)
            textCol.addView(sub)
            row.addView(textCol)

            // 3 preview dots for cursor, particle, multiplier
            val dots = listOf(preset.cursorColor, preset.particleColor, preset.multiplierColor)
            for (c in dots) {
                val dot = View(ctx).apply {
                    val sz = (18f * density).toInt()
                    val lp = LinearLayout.LayoutParams(sz, sz)
                    lp.marginStart = (6f * density).toInt()
                    layoutParams = lp
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(c)
                    }
                }
                row.addView(dot)
            }

            card.addView(row)
            card.setOnClickListener {
                PrefsManager.update(ctx) {
                    it.copy(
                        cursorColor = preset.cursorColor,
                        multiplierColor = preset.multiplierColor,
                        particleColor = preset.particleColor,
                        glowColor = preset.glowColor
                    )
                }
                previewEditText.refreshPreviewConfig()
                Toast.makeText(ctx, "Zastosowano motyw: ${preset.name}", Toast.LENGTH_SHORT).show()
            }
            container.addView(card)
        }
    }
}
