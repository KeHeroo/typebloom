package com.typebloom.lsposed.engine

import android.text.TextPaint
import android.text.style.CharacterStyle

/**
 * Temporarily hides the static glyph rendered by TextView while BloomEngine
 * draws the animated, bouncing/blooming version on top.
 * Subclassing CharacterStyle (not MetricAffectingSpan) keeps IME composition intact.
 */
class HiddenAnimSpan : CharacterStyle() {
    override fun updateDrawState(tp: TextPaint) {
        tp.alpha = 0
    }
}
