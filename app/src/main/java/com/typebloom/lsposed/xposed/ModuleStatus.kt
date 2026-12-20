package com.typebloom.lsposed.xposed

object ModuleStatus {
    // Hooked by TypeBloomHook when loaded in our own package to return true
    @JvmStatic
    fun isModuleActive(): Boolean = false
}
