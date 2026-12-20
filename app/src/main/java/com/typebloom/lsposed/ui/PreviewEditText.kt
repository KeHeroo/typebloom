package com.typebloom.lsposed.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Rect
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatEditText
import com.typebloom.lsposed.config.PrefsManager
import com.typebloom.lsposed.engine.BloomEngine

/**
 * Custom EditText used inside the TypeBloom app itself so the user can test
 * every color, multiplier, cursor & particle setting in real time!
 */
class PreviewEditText @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = androidx.appcompat.R.attr.editTextStyle
) : AppCompatEditText(context, attrs, defStyleAttr) {

    private var engine: BloomEngine? = null

    private fun ensureEngine(): BloomEngine {
        return engine ?: BloomEngine(this) { PrefsManager.load(context) }.also {
            engine = it
            it.onAttached()
        }
    }

    fun refreshPreviewConfig() {
        ensureEngine().refreshConfig()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        ensureEngine().onAttached()
    }

    override fun onDetachedFromWindow() {
        engine?.onDetached()
        super.onDetachedFromWindow()
    }

    override fun onFocusChanged(focused: Boolean, direction: Int, previouslyFocusedRect: Rect?) {
        super.onFocusChanged(focused, direction, previouslyFocusedRect)
        ensureEngine().onFocusChanged(focused)
    }

    override fun onTextChanged(text: CharSequence?, start: Int, lengthBefore: Int, lengthAfter: Int) {
        super.onTextChanged(text, start, lengthBefore, lengthAfter)
        engine?.onTextChanged(text)
    }

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        engine?.onSelectionChanged(selStart, selEnd)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        ensureEngine().onAfterDraw(canvas)
    }
}
