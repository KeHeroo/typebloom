package com.typebloom.lsposed.xposed

import android.graphics.Canvas
import android.graphics.Rect
import android.os.SystemClock
import android.view.View
import android.widget.EditText
import android.widget.TextView
import com.typebloom.lsposed.config.BloomConfig
import com.typebloom.lsposed.engine.BloomEngine
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XSharedPreferences
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import java.util.WeakHashMap

class TypeBloomHook : IXposedHookLoadPackage {

    companion object {
        private const val TAG = "TypeBloom"
        private const val RELOAD_INTERVAL_MS = 1800L
    }

    private var xPrefs: XSharedPreferences? = null
    private var cachedConfig: BloomConfig = BloomConfig()
    private var lastReloadMs: Long = 0L
    private var targetPackage: String = ""

    private val engines = WeakHashMap<EditText, BloomEngine>()

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        val pkg = lpparam.packageName ?: return
        targetPackage = pkg

        if (pkg == BloomConfig.MODULE_PACKAGE) {
            runCatching {
                XposedHelpers.findAndHookMethod(
                    "com.typebloom.lsposed.xposed.ModuleStatus",
                    lpparam.classLoader,
                    "isModuleActive",
                    object : XC_MethodHook() {
                        override fun beforeHookedMethod(param: MethodHookParam) {
                            param.result = true
                        }
                    }
                )
            }
            return
        }

        if (pkg == "android") return

        initPrefs()
        hookTextView()
    }

    private fun initPrefs() {
        runCatching {
            val prefs = XSharedPreferences(BloomConfig.MODULE_PACKAGE, BloomConfig.PREFS_NAME)
            prefs.makeWorldReadable()
            xPrefs = prefs
            reloadConfig(force = true)
        }.onFailure {
            XposedBridge.log("$TAG: XSharedPreferences init failed: ${it.message}")
        }
    }

    private fun reloadConfig(force: Boolean = false): BloomConfig {
        val now = SystemClock.uptimeMillis()
        if (!force && now - lastReloadMs < RELOAD_INTERVAL_MS) {
            return cachedConfig
        }
        lastReloadMs = now
        val prefs = xPrefs ?: return cachedConfig
        runCatching {
            if (force || prefs.hasFileChanged()) {
                prefs.reload()
                cachedConfig = BloomConfig.fromPrefs(prefs)
            }
        }
        return cachedConfig
    }

    private fun getOrCreateEngine(view: Any?): BloomEngine? {
        val editText = view as? EditText ?: return null
        val cfg = reloadConfig(force = false)
        if (!cfg.isPackageAllowed(targetPackage)) {
            return null
        }
        synchronized(engines) {
            return engines[editText] ?: BloomEngine(editText) { reloadConfig(force = false) }.also {
                engines[editText] = it
                it.onAttached()
            }
        }
    }

    private fun getExistingEngine(view: Any?): BloomEngine? {
        val editText = view as? EditText ?: return null
        synchronized(engines) {
            return engines[editText]
        }
    }

    private fun hookSafe(name: String, block: () -> Unit) {
        runCatching(block).onFailure {
            XposedBridge.log("$TAG: hook $name failed in $targetPackage: ${it.message}")
        }
    }

    private fun hookTextView() {
        hookSafe("onAttachedToWindow") {
            XposedHelpers.findAndHookMethod(
                TextView::class.java,
                "onAttachedToWindow",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (param.thisObject !is EditText) return
                        runCatching { getOrCreateEngine(param.thisObject)?.onAttached() }
                    }
                }
            )
        }

        hookSafe("onDetachedFromWindow") {
            XposedHelpers.findAndHookMethod(
                View::class.java,
                "onDetachedFromWindow",
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (param.thisObject !is EditText) return
                        runCatching { getExistingEngine(param.thisObject)?.onDetached() }
                    }
                }
            )
        }

        hookSafe("onFocusChanged") {
            XposedHelpers.findAndHookMethod(
                TextView::class.java,
                "onFocusChanged",
                Boolean::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Rect::class.java,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (param.thisObject !is EditText) return
                        runCatching {
                            val focused = param.args[0] as? Boolean ?: false
                            if (focused) {
                                reloadConfig(force = true)
                                if (!cachedConfig.isPackageAllowed(targetPackage)) {
                                    getExistingEngine(param.thisObject)?.onDetached()
                                    return
                                }
                                getOrCreateEngine(param.thisObject)?.onFocusChanged(true)
                            } else {
                                getExistingEngine(param.thisObject)?.onFocusChanged(false)
                            }
                        }
                    }
                }
            )
        }

        hookSafe("onTextChanged") {
            XposedHelpers.findAndHookMethod(
                TextView::class.java,
                "onTextChanged",
                CharSequence::class.java,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (param.thisObject !is EditText) return
                        runCatching {
                            val text = param.args[0] as? CharSequence
                            getOrCreateEngine(param.thisObject)?.onTextChanged(text)
                        }
                    }
                }
            )
        }

        hookSafe("onSelectionChanged") {
            XposedHelpers.findAndHookMethod(
                TextView::class.java,
                "onSelectionChanged",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (param.thisObject !is EditText) return
                        runCatching {
                            val s = param.args[0] as? Int ?: 0
                            val e = param.args[1] as? Int ?: 0
                            getOrCreateEngine(param.thisObject)?.onSelectionChanged(s, e)
                        }
                    }
                }
            )
        }

        hookSafe("onDraw") {
            XposedHelpers.findAndHookMethod(
                TextView::class.java,
                "onDraw",
                Canvas::class.java,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (param.thisObject !is EditText) return
                        runCatching {
                            val canvas = param.args[0] as? Canvas ?: return
                            val cfg = reloadConfig(force = false)
                            if (!cfg.isPackageAllowed(targetPackage)) return
                            getOrCreateEngine(param.thisObject)?.onAfterDraw(canvas)
                        }
                    }
                }
            )
        }

        XposedBridge.log("$TAG: loaded in $targetPackage (allowed=${cachedConfig.isPackageAllowed(targetPackage)})")
    }
}
