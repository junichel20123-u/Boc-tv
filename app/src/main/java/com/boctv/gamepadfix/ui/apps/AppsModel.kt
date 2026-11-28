package com.boctv.gamepadfix.ui.apps

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import com.boctv.gamepadfix.ScriptBuilder
import com.boctv.gamepadfix.Store
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Immutable
data class AppItem(
    val alvo: String,
    val name: String,
    val installed: Boolean,
    val icon: ImageBitmap? = null,
    /** true = Corrigido; false = Original. */
    val on: Boolean = true,
    val perfilId: String = "auto",
)

@Immutable
data class AppsUiState(
    val apps: List<AppItem> = emptyList(),
    /** Combinação que abre o mini launcher dentro do jogo (ex.: "View + Menu"). */
    val comboNome: String = "View + Menu",
    /** Layout dos botões A/B/X/Y (ex.: "Xbox (padrão)" ou "Nintendo → Xbox"). */
    val layoutNome: String = "Xbox (padrão)",
)

/** Meus apps: só Better xCloud e TV Bro (a correção roda dentro deles, por script). */
class AppsViewModel(private val app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow(read())
    val state: StateFlow<AppsUiState> = _state.asStateFlow()

    private fun icon(d: Drawable): ImageBitmap {
        val size = 128
        val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, size, size)
        d.draw(Canvas(b))
        return b.asImageBitmap()
    }

    private fun item(alvo: String, name: String): AppItem {
        val pm = app.packageManager
        val pkg = Store.packagesOf(alvo).firstOrNull {
            try { pm.getApplicationInfo(it, 0); true } catch (_: Exception) { false }
        }
        val ic = pkg?.let { p -> runCatching { icon(pm.getApplicationIcon(p)) }.getOrNull() }
        return AppItem(alvo, name, pkg != null, ic, Store.correcaoLigada(alvo), Store.perfil(alvo))
    }

    private fun read(): AppsUiState = AppsUiState(
        apps = listOf(item(Store.XCLOUD, "Better xCloud"), item(Store.TVBRO, "TV Bro")),
        comboNome = Store.painelComboNome(),
        layoutNome = Store.layoutNome(),
    )

    fun refresh() {
        _state.value = read()
    }

    fun toggle(alvo: String) {
        Store.setCorrecaoLigada(alvo, !Store.correcaoLigada(alvo))
        refresh()
    }

    /** Próximo perfil (sem "desligado": isso é o "Original" do toggle). */
    fun nextPerfil(alvo: String) {
        val list = ScriptBuilder.escolhiveis()
        val i = list.indexOf(Store.perfil(alvo))
        Store.setPerfil(alvo, list[(i + 1).mod(list.size)])
        refresh()
    }

    /** Próxima combinação para abrir o mini launcher no jogo (vale ao colar o script de novo). */
    fun cycleCombo() {
        val ids = Store.COMBOS.map { it.first }
        Store.painelCombo = ids[(ids.indexOf(Store.painelCombo) + 1).mod(ids.size)]
        refresh()
    }

    /** Xbox (padrão) ↔ Nintendo → Xbox. Vale no Testar controle na hora e nos scripts ao colar de novo. */
    fun cycleLayout() {
        val ids = Store.LAYOUTS.map { it.first }
        Store.layout = ids[(ids.indexOf(Store.layout) + 1).mod(ids.size)]
        refresh()
    }
}
