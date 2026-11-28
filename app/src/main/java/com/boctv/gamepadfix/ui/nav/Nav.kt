package com.boctv.gamepadfix.ui.nav

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import com.boctv.gamepadfix.ui.components.BocIcons

/** Telas do app. */
enum class Dest(val title: String) {
    Home("Início"),
    Test("Testar controle"),
    Wizard("Assistente de correção"),
    Apps("Meus apps"),
    Profiles("Perfis"),
    Settings("Configurar");

    val icon get() = when (this) {
        Home -> BocIcons.Gamepad
        Test -> BocIcons.Gamepad
        Wizard -> BocIcons.Sliders
        Apps -> BocIcons.Apps
        Profiles -> BocIcons.Sliders
        Settings -> BocIcons.Gear
    }
}

/**
 * Pilha de telas + item focado em cada uma (para voltar ao mesmo lugar).
 * [forward] define o sentido do deslizamento da transição.
 */
class NavState {
    val stack = mutableStateListOf(Dest.Home)
    private val focus = mutableStateMapOf<Dest, Int>()
    var forward by mutableStateOf(true)
        private set

    val current: Dest get() = stack.last()
    val canGoBack: Boolean get() = stack.size > 1

    fun go(dest: Dest) {
        if (dest == current) return
        forward = true
        stack.add(dest)
    }

    fun back(): Boolean {
        if (!canGoBack) return false
        forward = false
        stack.removeAt(stack.lastIndex)
        return true
    }

    fun focusOf(dest: Dest) = focus[dest] ?: 0
    fun setFocus(dest: Dest, index: Int) {
        focus[dest] = index
    }
}

/** Pede foco depois do primeiro quadro (o nó precisa estar ligado à árvore). */
suspend fun FocusRequester.requestFocusSafely() {
    withFrameNanos { }
    try {
        requestFocus()
    } catch (_: IllegalStateException) {
        // nó ainda não anexado: ignora, o foco cai no primeiro item focável
    }
}
