package com.boctv.gamepadfix

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyEvent
import android.widget.Button
import android.widget.TextView

/** Cores, medidas e widgets simples (só framework, sem AndroidX). */
object Ui {
    const val BG = 0xFF101826.toInt()
    const val PANEL = 0xFF1C2635.toInt()
    const val FOCUS = 0xFF2E7DD7.toInt()
    const val TEXT = 0xFFE8EEF4.toInt()
    const val MUTED = 0xFF9AA7B4.toInt()
    const val OK = 0xFF66BB6A.toInt()
    const val WARN = 0xFFFFB74D.toInt()
    const val BAD = 0xFFEF5350.toInt()

    fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

    private fun focusBackground(ctx: Context): StateListDrawable {
        val focused = GradientDrawable().apply {
            setColor(FOCUS)
            cornerRadius = dp(ctx, 10).toFloat()
            setStroke(dp(ctx, 3), Color.WHITE)
        }
        val normal = GradientDrawable().apply {
            setColor(PANEL)
            cornerRadius = dp(ctx, 10).toFloat()
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), focused)
            addState(intArrayOf(android.R.attr.state_pressed), focused)
            addState(intArrayOf(), normal)
        }
    }

    fun button(ctx: Context, label: String, onClick: () -> Unit): Button = Button(ctx).apply {
        text = label
        isAllCaps = false
        textSize = 20f
        setTextColor(TEXT)
        background = focusBackground(ctx)
        stateListAnimator = null
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
        setPadding(dp(ctx, 20), dp(ctx, 12), dp(ctx, 20), dp(ctx, 12))
        isFocusable = true
        isFocusableInTouchMode = true
        setOnClickListener { onClick() }
    }

    fun text(ctx: Context, value: CharSequence, size: Float = 18f, color: Int = TEXT): TextView =
        TextView(ctx).apply {
            text = value
            textSize = size
            setTextColor(color)
        }

    fun title(ctx: Context, value: String): TextView =
        text(ctx, value, 28f).apply { setTypeface(typeface, Typeface.BOLD) }

    fun mono(ctx: Context, size: Float = 14f): TextView = TextView(ctx).apply {
        typeface = Typeface.MONOSPACE
        textSize = size
        setTextColor(TEXT)
    }
}

/**
 * Sair de telas que capturam o controle: segurar VOLTAR por 2 s
 * ou apertar VOLTAR 3 vezes em menos de 2 s. Consome todos os eventos de VOLTAR.
 */
class BackExit(private val activity: Activity) {
    private val taps = ArrayDeque<Long>()

    fun handle(e: KeyEvent): Boolean {
        if (e.keyCode != KeyEvent.KEYCODE_BACK) return false
        if (e.action == KeyEvent.ACTION_DOWN) {
            if (e.repeatCount == 0) {
                val now = SystemClock.uptimeMillis()
                taps.addLast(now)
                while (taps.isNotEmpty() && now - taps.first() > 2000) taps.removeFirst()
                if (taps.size >= 3) activity.finish()
            } else if (e.eventTime - e.downTime >= 2000) {
                activity.finish()
            }
        }
        return true
    }
}
