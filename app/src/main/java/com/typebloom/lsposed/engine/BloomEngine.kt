package com.typebloom.lsposed.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.SystemClock
import android.text.InputType
import android.text.Layout
import android.text.Spannable
import android.text.Spanned
import android.text.TextPaint
import android.view.Gravity
import android.widget.EditText
import com.typebloom.lsposed.config.BloomConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Per-EditText controller that renders:
 * 1. Elastic / jelly pill cursor with velocity-based stretch & smooth breathing blink
 * 2. Typing bloom glyph animation + clipboard paste wave drop-in
 * 3. Typing combo multiplier (x2, x3, x4...) next to cursor
 * 4. Erase / hold-to-erase / select-and-clear sparkling dust particles
 */
class BloomEngine(
    private val editText: EditText,
    private var configProvider: () -> BloomConfig
) {
    private data class AnimatedGlyph(
        val charText: String,
        val index: Int,
        val startTimeMs: Long,
        val durationMs: Long,
        val isPaste: Boolean,
        val span: HiddenAnimSpan?
    )

    private data class DustParticle(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var radius: Float,
        val birthMs: Long,
        val lifeMs: Long,
        val color: Int,
        val twinklePhase: Float
    )

    private var config: BloomConfig = configProvider()
    private val density: Float = editText.resources.displayMetrics.density

    // Previous text snapshot & cached char coordinates (for accurate dissolve on delete/clear)
    private var lastText: String = editText.text?.toString() ?: ""
    private var cachedCharX: FloatArray = FloatArray(0)
    private var cachedCharY: FloatArray = FloatArray(0)
    private var cachedLineHeight: Float = editText.textSize * 1.2f

    // Elastic cursor spring physics
    private var cursorInitialized = false
    private var curX = 0f
    private var curY = 0f
    private var curHeight = 0f
    private var velX = 0f
    private var velY = 0f
    private var targetX = 0f
    private var targetY = 0f
    private var targetHeight = 0f
    private var cursorPop = 0f
    private var lastMoveTimeMs = 0L
    private var lastFrameTimeMs = 0L

    // Combo multiplier state
    private var comboCount = 0
    private var lastTypeTimeMs = 0L
    private var comboPopScale = 1f
    private var comboAlpha = 0f

    // Active animations
    private val activeGlyphs = ArrayList<AnimatedGlyph>(32)
    private val particles = ArrayList<DustParticle>(128)

    // System cursor backup
    private var originalCursorDrawable: Drawable? = null
    private var cursorHiddenByUs = false

    // Reusable paints & rects (zero allocation in onDraw)
    private val cursorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val multiplierPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFakeBoldText = false }
    private val glyphPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val cursorRect = RectF()
    private val glowRect = RectF()

    private fun dp(value: Float): Float = value * density

    fun refreshConfig() {
        config = configProvider()
        syncSystemCursorVisibility()
        editText.postInvalidateOnAnimation()
    }

    fun isSupportedEditText(): Boolean {
        val variation = editText.inputType and InputType.TYPE_MASK_VARIATION
        val cls = editText.inputType and InputType.TYPE_MASK_CLASS
        if (cls == InputType.TYPE_CLASS_TEXT) {
            if (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            ) {
                return false
            }
        } else if (cls == InputType.TYPE_CLASS_NUMBER) {
            if (variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD) {
                return false
            }
        }
        return true
    }

    fun onAttached() {
        refreshConfig()
        lastText = editText.text?.toString() ?: ""
        cursorInitialized = false
        syncSystemCursorVisibility()
    }

    fun onDetached() {
        clearAllSpans()
        activeGlyphs.clear()
        particles.clear()
        restoreSystemCursor()
    }

    fun onFocusChanged(focused: Boolean) {
        refreshConfig()
        if (focused) {
            lastMoveTimeMs = SystemClock.uptimeMillis()
            updateTargetCursorFromSelection(snapIfUninitialized = true)
            editText.postInvalidateOnAnimation()
        } else {
            comboCount = 0
            comboAlpha = 0f
            clearAllSpans()
            activeGlyphs.clear()
        }
    }

    fun onSelectionChanged(selStart: Int, selEnd: Int) {
        if (!config.masterEnabled || !isSupportedEditText()) return
        val now = SystemClock.uptimeMillis()
        lastMoveTimeMs = now
        updateTargetCursorFromSelection(snapIfUninitialized = !cursorInitialized)
        editText.postInvalidateOnAnimation()
    }

    fun onTextChanged(text: CharSequence?) {
        if (!config.masterEnabled || !isSupportedEditText()) {
            lastText = text?.toString() ?: ""
            return
        }
        val newText = text?.toString() ?: ""
        if (newText == lastText) return

        val oldText = lastText
        lastText = newText

        // Compute true diff (handles Samsung Keyboard / Gboard composing replacements accurately!)
        var prefix = 0
        val minLen = min(oldText.length, newText.length)
        while (prefix < minLen && oldText[prefix] == newText[prefix]) {
            prefix++
        }
        var oldEnd = oldText.length
        var newEnd = newText.length
        while (oldEnd > prefix && newEnd > prefix && oldText[oldEnd - 1] == newText[newEnd - 1]) {
            oldEnd--
            newEnd--
        }

        val deletedCount = oldEnd - prefix
        val insertedCount = newEnd - prefix
        val now = SystemClock.uptimeMillis()
        lastMoveTimeMs = now

        // 1. Handle deletions (Backspace, Hold-to-erase, Select & Clear)
        if (deletedCount > 0 && config.particlesEnabled) {
            spawnDeleteParticles(prefix, deletedCount, now)
            cursorPop = min(1.0f, cursorPop + 0.75f)
            if (deletedCount >= 2) {
                comboCount = 0
            } else if (comboCount > 0) {
                comboCount = max(0, comboCount - 1)
            }
        }

        // 2. Handle insertions (Single typing OR Clipboard Paste)
        if (insertedCount > 0) {
            val isPaste = insertedCount > 1
            if (isPaste) {
                if (config.pasteAnimEnabled) {
                    scheduleInsertedGlyphs(newText, prefix, insertedCount, isPaste = true, now = now)
                }
                cursorPop = 1.0f
                // Don't spike combo on large paste, reset cleanly
                comboCount = 0
            } else {
                if (config.typingAnimEnabled) {
                    scheduleInsertedGlyphs(newText, prefix, insertedCount, isPaste = false, now = now)
                }
                cursorPop = min(1.0f, cursorPop + 0.85f)
                if (config.multiplierEnabled) {
                    if (now - lastTypeTimeMs <= config.multiplierTimeoutMs) {
                        comboCount++
                    } else {
                        comboCount = 1
                    }
                    lastTypeTimeMs = now
                    comboPopScale = 1.38f
                    if (comboCount >= config.multiplierMinCombo) {
                        comboAlpha = 1f
                    }
                }
            }
        }

        updateTargetCursorFromSelection(snapIfUninitialized = false)
        editText.postInvalidateOnAnimation()
    }

    private fun scheduleInsertedGlyphs(
        newText: String,
        start: Int,
        count: Int,
        isPaste: Boolean,
        now: Long
    ) {
        val speed = config.animSpeed.coerceIn(0.4f, 2.5f)
        val baseDuration = ((if (isPaste) 360f else 230f) / speed).toLong().coerceAtLeast(80L)
        val maxAnimate = min(count, 28) // cap span count on huge pastes for 120Hz fluidity
        val stagger = if (isPaste && maxAnimate > 1) min(16L, 140L / maxAnimate) else 0L
        val editable = editText.text as? Spannable

        var i = 0
        while (i < maxAnimate) {
            val idx = start + i
            if (idx >= newText.length) break
            // Handle surrogate pairs (emojis) cleanly as a single glyph
            val charEnd = if (Character.isHighSurrogate(newText[idx]) && idx + 1 < newText.length) {
                idx + 2
            } else {
                idx + 1
            }
            val chStr = newText.substring(idx, charEnd)
            if (chStr.isNotEmpty() && chStr[0].code != 10 && chStr[0].code != 13) {
                var span: HiddenAnimSpan? = null
                if (editable != null && charEnd <= editable.length) {
                    runCatching {
                        val s = HiddenAnimSpan()
                        editable.setSpan(s, idx, charEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        span = s
                    }
                }
                activeGlyphs.add(
                    AnimatedGlyph(
                        charText = chStr,
                        index = idx,
                        startTimeMs = now + i * stagger,
                        durationMs = baseDuration,
                        isPaste = isPaste,
                        span = span
                    )
                )
            }
            i += (charEnd - idx)
        }
    }

    private fun spawnDeleteParticles(deletedStart: Int, deletedCount: Int, now: Long) {
        val isBulkClear = deletedCount >= 2
        val perChar = if (isBulkClear) {
            max(2, min(config.particleCount, 90 / max(1, deletedCount)))
        } else {
            config.particleCount
        }
        val totalCap = 120
        val speedFactor = config.animSpeed.coerceIn(0.4f, 2.5f)
        val baseLifeMs = (460f / speedFactor).toLong().coerceAtLeast(180L)

        val originX = getLayoutOriginX()
        val originY = getLayoutOriginY()

        for (i in 0 until deletedCount) {
            if (particles.size >= totalCap) break
            val oldIdx = deletedStart + i
            val px: Float
            val py: Float
            if (oldIdx in cachedCharX.indices && oldIdx in cachedCharY.indices) {
                px = cachedCharX[oldIdx]
                py = cachedCharY[oldIdx]
            } else {
                px = if (cursorInitialized) curX else originX + dp(12f)
                py = if (cursorInitialized) curY + curHeight * 0.5f else originY + cachedLineHeight * 0.5f
            }

            val spreadH = max(dp(10f), cachedLineHeight * 0.65f)
            for (p in 0 until perChar) {
                if (particles.size >= totalCap) break
                val jitterX = (Random.nextFloat() - 0.3f) * dp(10f)
                val jitterY = (Random.nextFloat() - 0.5f) * spreadH
                val vx = if (isBulkClear) {
                    (Random.nextFloat() - 0.45f) * dp(90f)
                } else {
                    dp(25f) + Random.nextFloat() * dp(115f)
                }
                val vy = (Random.nextFloat() - 0.55f) * dp(65f)
                val radius = dp(0.9f + Random.nextFloat() * 1.7f)
                val life = (baseLifeMs * (0.65f + Random.nextFloat() * 0.55f)).toLong()
                val tintColor = jitterColorBrightness(config.particleColor)
                particles.add(
                    DustParticle(
                        x = px + jitterX,
                        y = py + jitterY,
                        vx = vx,
                        vy = vy,
                        radius = radius,
                        birthMs = now,
                        lifeMs = life,
                        color = tintColor,
                        twinklePhase = Random.nextFloat() * (2f * PI.toFloat())
                    )
                )
            }
        }
    }

    private fun jitterColorBrightness(baseColor: Int): Int {
        val factor = 0.85f + Random.nextFloat() * 0.3f
        val r = (Color.red(baseColor) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(baseColor) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(baseColor) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    fun onAfterDraw(canvas: Canvas) {
        if (!config.masterEnabled || !isSupportedEditText()) return
        val layout = editText.layout ?: return

        val now = SystemClock.uptimeMillis()
        val dt = if (lastFrameTimeMs == 0L) 0.016f else ((now - lastFrameTimeMs) / 1000f).coerceIn(0.001f, 0.05f)
        lastFrameTimeMs = now

        // Update character position cache for future delete particle accuracy
        updateCharPositionCache(layout)

        // Ensure cursor target is synced
        updateTargetCursorFromSelection(snapIfUninitialized = !cursorInitialized)

        val originX = getLayoutOriginX()
        val originY = getLayoutOriginY()

        // 1. Draw animated typing / paste glyphs
        drawAnimatedGlyphs(canvas, layout, originX, originY, now)

        // 2. Draw & update erase dust particles
        drawParticles(canvas, now, dt)

        // 3. Draw & update elastic pill cursor + combo multiplier
        if (editText.isFocused && config.cursorEnabled) {
            updateCursorPhysics(dt)
            drawElasticCursor(canvas, now)
        }

        if (editText.isFocused && config.multiplierEnabled) {
            drawMultiplier(canvas, now, dt)
        }

        // Schedule next frame only while needed
        if (needsNextFrame(now)) {
            editText.postInvalidateOnAnimation()
        }
    }

    private fun updateCharPositionCache(layout: Layout) {
        val text = editText.text ?: return
        val len = text.length
        if (len == 0) {
            cachedCharX = FloatArray(0)
            cachedCharY = FloatArray(0)
            return
        }
        // Only cache up to 256 chars around cursor to keep onDraw O(1) fast on huge documents
        if (len > 300) return

        val originX = getLayoutOriginX()
        val originY = getLayoutOriginY()
        if (cachedCharX.size != len) {
            cachedCharX = FloatArray(len)
            cachedCharY = FloatArray(len)
        }
        val layoutLen = layout.text.length
        for (i in 0 until min(len, layoutLen)) {
            val line = layout.getLineForOffset(i)
            val top = layout.getLineTop(line)
            val bottom = layout.getLineBottom(line)
            cachedCharX[i] = originX + layout.getPrimaryHorizontal(i)
            cachedCharY[i] = originY + (top + bottom) * 0.5f
            if (i == 0) {
                cachedLineHeight = max(dp(16f), (bottom - top).toFloat())
            }
        }
    }

    private fun updateTargetCursorFromSelection(snapIfUninitialized: Boolean) {
        val layout = editText.layout ?: return
        val textLen = layout.text.length
        val sel = editText.selectionEnd.coerceIn(0, textLen)
        val line = layout.getLineForOffset(sel)
        val originX = getLayoutOriginX()
        val originY = getLayoutOriginY()

        val lineTop = layout.getLineTop(line).toFloat()
        val lineBottom = layout.getLineBottom(line).toFloat()
        val lineH = max(dp(16f), lineBottom - lineTop)
        cachedLineHeight = lineH

        targetX = originX + layout.getPrimaryHorizontal(sel)
        targetHeight = lineH * 0.84f
        targetY = originY + lineTop + (lineH - targetHeight) * 0.5f

        if (!cursorInitialized || snapIfUninitialized) {
            curX = targetX
            curY = targetY
            curHeight = targetHeight
            velX = 0f
            velY = 0f
            cursorInitialized = true
        }
    }

    private fun updateCursorPhysics(dt: Float) {
        val speedMult = config.animSpeed.coerceIn(0.5f, 2.0f)
        val stiffness = 420f * speedMult
        val damping = 28f * kotlin.math.sqrt(speedMult)

        val ax = (targetX - curX) * stiffness - velX * damping
        val ay = (targetY - curY) * stiffness - velY * damping
        velX += ax * dt
        velY += ay * dt
        curX += velX * dt
        curY += velY * dt

        // Snap when very close to prevent micro-jitter
        if (abs(targetX - curX) < 0.25f && abs(velX) < 4f) {
            curX = targetX
            velX = 0f
        }
        if (abs(targetY - curY) < 0.25f && abs(velY) < 4f) {
            curY = targetY
            velY = 0f
        }

        curHeight += (targetHeight - curHeight) * min(1f, dt * 18f)
        cursorPop = max(0f, cursorPop - dt * 5.2f * speedMult)
    }

    private fun drawElasticCursor(canvas: Canvas, now: Long) {
        // Don't draw custom caret when a text range is actively selected
        if (editText.selectionStart != editText.selectionEnd) return

        val idleMs = now - lastMoveTimeMs
        val blinkAlpha = if (config.smoothBlink && idleMs > 520L) {
            val phase = ((idleMs - 520L) / 1000.0) * PI * 1.7
            (0.22 + 0.78 * (0.5 + 0.5 * cos(phase))).toFloat()
        } else {
            1f
        }

        val baseW = dp(config.cursorWidthDp.coerceIn(1.5f, 10f))
        val jellyFactor = (config.jellyStretchPercent / 100f).coerceIn(0f, 2.5f)
        val speedX = abs(velX)

        // Horizontal stretch into oval pill during fast travel (paste / select & clear)
        val stretchW = min(curHeight * 1.35f, speedX * 0.022f * jellyFactor)
        // Plump pill pop on single keystroke / backspace
        val popW = dp(4.2f) * cursorPop * min(1.3f, jellyFactor + 0.3f)

        val drawW = baseW + stretchW + popW
        // Squish height vertically when stretching horizontally (volume preservation!)
        val heightSquish = min(curHeight * 0.48f, stretchW * 0.52f)
        val drawH = max(dp(8f), curHeight - heightSquish)

        val centerX = curX + baseW * 0.5f
        val centerY = curY + curHeight * 0.5f

        cursorRect.set(
            centerX - drawW * 0.5f,
            centerY - drawH * 0.5f,
            centerX + drawW * 0.5f,
            centerY + drawH * 0.5f
        )

        val cornerRadius = min(drawW, drawH) * 0.5f

        // Soft layered glow halo (HW-accelerated friendly)
        val glowAlphaBase = (58 * blinkAlpha).toInt().coerceIn(0, 255)
        if (glowAlphaBase > 0) {
            val expand1 = dp(3.5f)
            glowRect.set(
                cursorRect.left - expand1,
                cursorRect.top - expand1,
                cursorRect.right + expand1,
                cursorRect.bottom + expand1
            )
            glowPaint.color = withAlpha(config.glowColor, glowAlphaBase)
            canvas.drawRoundRect(glowRect, cornerRadius + expand1, cornerRadius + expand1, glowPaint)

            val expand2 = dp(1.8f)
            glowRect.set(
                cursorRect.left - expand2,
                cursorRect.top - expand2,
                cursorRect.right + expand2,
                cursorRect.bottom + expand2
            )
            glowPaint.color = withAlpha(config.glowColor, (90 * blinkAlpha).toInt().coerceIn(0, 255))
            canvas.drawRoundRect(glowRect, cornerRadius + expand2, cornerRadius + expand2, glowPaint)
        }

        // Main elastic pill cursor
        cursorPaint.color = withAlpha(config.cursorColor, (255 * blinkAlpha).toInt().coerceIn(0, 255))
        canvas.drawRoundRect(cursorRect, cornerRadius, cornerRadius, cursorPaint)
    }

    private fun drawAnimatedGlyphs(
        canvas: Canvas,
        layout: Layout,
        originX: Float,
        originY: Float,
        now: Long
    ) {
        if (activeGlyphs.isEmpty()) return
        val editable = editText.text as? Spannable
        val layoutLen = layout.text.length

        glyphPaint.set(editText.paint)
        val baseTextColor = editText.currentTextColor

        val iterator = activeGlyphs.iterator()
        while (iterator.hasNext()) {
            val g = iterator.next()
            val elapsed = now - g.startTimeMs
            if (elapsed >= g.durationMs || g.index >= layoutLen) {
                removeSpanSafe(editable, g.span)
                iterator.remove()
                continue
            }
            if (elapsed < 0L) {
                // Waiting for paste stagger: keep hidden until its wave turn
                continue
            }

            val t = (elapsed.toFloat() / g.durationMs.toFloat()).coerceIn(0f, 1f)
            val line = layout.getLineForOffset(g.index)
            val gx = originX + layout.getPrimaryHorizontal(g.index)
            val baseline = originY + layout.getLineBaseline(line)
            val charWidth = glyphPaint.measureText(g.charText)
            val pivotX = gx + charWidth * 0.5f
            val pivotY = baseline - editText.textSize * 0.35f

            if (g.isPaste) {
                // Dreamy drop-in + soft motion-blur echo for clipboard paste
                val ease = 1f - (1f - t) * (1f - t) * (1f - t)
                val offsetY = -(1f - ease) * cachedLineHeight * 0.52f
                val scale = 1.18f - 0.18f * ease
                val rotation = -(1f - ease) * 4.5f
                val alpha = (ease * 255f).toInt().coerceIn(0, 255)

                // Motion-blur echo trail while dropping in
                if (t < 0.72f) {
                    val trailAlpha = ((1f - t / 0.72f) * 65f).toInt().coerceIn(0, 255)
                    glyphPaint.color = withAlpha(baseTextColor, trailAlpha)
                    canvas.save()
                    canvas.translate(0f, offsetY - dp(4f) * (1f - ease))
                    canvas.scale(scale * 1.04f, scale * 1.04f, pivotX, pivotY)
                    canvas.rotate(rotation * 1.2f, pivotX, pivotY)
                    canvas.drawText(g.charText, gx, baseline, glyphPaint)
                    canvas.restore()
                }

                glyphPaint.color = withAlpha(baseTextColor, alpha)
                canvas.save()
                canvas.translate(0f, offsetY)
                canvas.scale(scale, scale, pivotX, pivotY)
                canvas.rotate(rotation, pivotX, pivotY)
                canvas.drawText(g.charText, gx, baseline, glyphPaint)
                canvas.restore()
            } else {
                // Crisp Typing Bloom pop with spring overshoot + subtle glow flash
                val spring = 1f - exp(-6.5f * t) * cos(t * 7.5f)
                val scale = 0.55f + 0.45f * spring
                val offsetY = -(1f - min(1f, t * 1.6f)) * cachedLineHeight * 0.16f
                val alpha = (min(1f, t * 2.4f) * 255f).toInt().coerceIn(0, 255)

                // Soft bloom glow behind fresh letter
                if (t < 0.65f) {
                    val glowA = ((1f - t / 0.65f) * 70f).toInt().coerceIn(0, 255)
                    glowPaint.color = withAlpha(config.glowColor, glowA)
                    canvas.drawCircle(pivotX, pivotY, editText.textSize * (0.42f + t * 0.35f), glowPaint)
                }

                glyphPaint.color = withAlpha(baseTextColor, alpha)
                canvas.save()
                canvas.translate(0f, offsetY)
                canvas.scale(scale, scale, pivotX, pivotY)
                canvas.drawText(g.charText, gx, baseline, glyphPaint)
                canvas.restore()
            }
        }
    }

    private fun drawParticles(canvas: Canvas, now: Long, dt: Float) {
        if (particles.isEmpty()) return
        val iterator = particles.iterator()
        while (iterator.hasNext()) {
            val p = iterator.next()
            val age = now - p.birthMs
            if (age >= p.lifeMs) {
                iterator.remove()
                continue
            }
            val progress = age.toFloat() / p.lifeMs.toFloat()

            // Air drag & slight upward drift
            val drag = exp(-3.2f * dt)
            p.vx *= drag
            p.vy = p.vy * drag - dp(12f) * dt
            p.x += p.vx * dt
            p.y += p.vy * dt

            val fade = (1f - progress) * (1f - progress)
            val twinkle = 0.7f + 0.3f * sin(p.twinklePhase + progress * 14f)
            val alpha = (fade * twinkle * 240f).toInt().coerceIn(0, 255)
            val curRadius = p.radius * (1f - progress * 0.55f)

            particlePaint.color = withAlpha(p.color, alpha)
            canvas.drawCircle(p.x, p.y, curRadius, particlePaint)
        }
    }

    private fun drawMultiplier(canvas: Canvas, now: Long, dt: Float) {
        val elapsedSinceType = now - lastTypeTimeMs
        val shouldShow = comboCount >= config.multiplierMinCombo &&
            elapsedSinceType <= config.multiplierTimeoutMs

        val targetAlpha = if (shouldShow) 1f else 0f
        comboAlpha += (targetAlpha - comboAlpha) * min(1f, dt * 10f)
        comboPopScale += (1f - comboPopScale) * min(1f, dt * 14f)

        if (comboAlpha < 0.02f || comboCount < config.multiplierMinCombo) {
            if (!shouldShow && comboAlpha < 0.02f) {
                comboCount = 0
            }
            return
        }

        val label = "x$comboCount"
        val sizeRatio = (config.multiplierSizePercent / 100f).coerceIn(0.4f, 1.5f)
        multiplierPaint.textSize = editText.textSize * sizeRatio
        multiplierPaint.typeface = editText.typeface
        multiplierPaint.color = withAlpha(config.multiplierColor, (comboAlpha * 235f).toInt().coerceIn(0, 255))

        val xPos = curX + dp(config.cursorWidthDp + 10f)
        val baseline = curY + curHeight * 0.78f

        canvas.save()
        canvas.scale(comboPopScale, comboPopScale, xPos, baseline - multiplierPaint.textSize * 0.3f)
        canvas.drawText(label, xPos, baseline, multiplierPaint)
        canvas.restore()
    }

    private fun needsNextFrame(now: Long): Boolean {
        if (activeGlyphs.isNotEmpty() || particles.isNotEmpty()) return true
        if (!editText.isFocused) return false
        if (config.cursorEnabled) {
            if (abs(targetX - curX) > 0.3f || abs(targetY - curY) > 0.3f ||
                abs(velX) > 2f || abs(velY) > 2f || cursorPop > 0.02f
            ) {
                return true
            }
            if (config.smoothBlink) return true
        }
        if (config.multiplierEnabled && comboAlpha > 0.02f) return true
        return false
    }

    private fun getLayoutOriginX(): Float {
        return editText.compoundPaddingLeft.toFloat()
    }

    private fun getLayoutOriginY(): Float {
        val layout = editText.layout ?: return editText.extendedPaddingTop.toFloat()
        val vspace = editText.height - editText.compoundPaddingTop - editText.compoundPaddingBottom
        val layoutH = layout.height
        val vGravity = editText.gravity and Gravity.VERTICAL_GRAVITY_MASK
        val vOffset = when {
            layoutH >= vspace -> 0
            vGravity == Gravity.CENTER_VERTICAL -> (vspace - layoutH) / 2
            vGravity == Gravity.BOTTOM -> vspace - layoutH
            else -> 0
        }
        return (editText.extendedPaddingTop + vOffset).toFloat()
    }

    private fun syncSystemCursorVisibility() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val shouldHide = config.masterEnabled && config.cursorEnabled && config.hideSystemCursor && isSupportedEditText()
        runCatching {
            if (shouldHide && !cursorHiddenByUs) {
                originalCursorDrawable = editText.textCursorDrawable
                val transparent = ColorDrawable(Color.TRANSPARENT).apply { setBounds(0, 0, 0, 0) }
                editText.textCursorDrawable = transparent
                cursorHiddenByUs = true
            } else if (!shouldHide && cursorHiddenByUs) {
                restoreSystemCursor()
            }
        }
    }

    private fun restoreSystemCursor() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        if (!cursorHiddenByUs) return
        runCatching {
            editText.textCursorDrawable = originalCursorDrawable
            cursorHiddenByUs = false
        }
    }

    private fun clearAllSpans() {
        val editable = editText.text as? Spannable ?: return
        for (g in activeGlyphs) {
            removeSpanSafe(editable, g.span)
        }
    }

    private fun removeSpanSafe(editable: Spannable?, span: HiddenAnimSpan?) {
        if (editable != null && span != null) {
            runCatching { editable.removeSpan(span) }
        }
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
    }
}
