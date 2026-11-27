package com.boctv.gamepadfix.ui

import android.content.Context

/** Preferências só da interface (não mexem na lógica de correção). */
class UiPrefs(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("boctv_ui", Context.MODE_PRIVATE)

    /** null = automático (ligado em aparelhos de pouca RAM). */
    var reducedMotion: Boolean?
        get() = if (prefs.contains("reduced")) prefs.getBoolean("reduced", false) else null
        set(v) {
            prefs.edit().apply { if (v == null) remove("reduced") else putBoolean("reduced", v) }.apply()
        }
}
