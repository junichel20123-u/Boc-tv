package com.boctv.gamepadfix.ui.apps

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.view.KeyEvent
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import com.boctv.gamepadfix.MiniLauncherService
import com.boctv.gamepadfix.ScriptBuilder
import com.boctv.gamepadfix.Store
import com.boctv.gamepadfix.ui.input.InputHub
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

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
    val hotkeyName: String? = null,
    /** O botão escolhido também é um botão padrão (usado nos jogos). */
    val hotkeyIsStandard: Boolean = false,
    val assigning: Boolean = false,
    val serviceOn: Boolean = false,
)

/** Meus apps: só Better xCloud e TV Bro (a correção roda dentro deles, por script). */
class AppsViewModel(private val app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow(read(assigning = false))
    val state: StateFlow<AppsUiState> = _state.asStateFlow()

    private val _assigning = MutableStateFlow(false)
    val assigning: StateFlow<Boolean> = _assigning.asStateFlow()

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

    private fun read(assigning: Boolean): AppsUiState {
        val hk = Store.hotkey
        return AppsUiState(
            apps = listOf(item(Store.XCLOUD, "Better xCloud"), item(Store.TVBRO, "TV Bro")),
            hotkeyName = hk?.name,
            hotkeyIsStandard = hk != null && InputHub.buttonFor(hk.keyCode) != null,
            assigning = assigning,
            serviceOn = MiniLauncherService.isEnabled(app),
        )
    }

    fun refresh() {
        _state.value = read(_assigning.value)
    }

    fun toggle(alvo: String) {
        Store.setCorrecaoLigada(alvo, !Store.correcaoLigada(alvo))
        refresh()
    }

    /** Próximo perfil (sem "desligado": isso é o "Original" do toggle). */
    fun nextPerfil(alvo: String) {
        val list = ScriptBuilder.PERFIS.map { it.id }.filter { it != "desligado" }
        val i = list.indexOf(Store.perfil(alvo))
        Store.setPerfil(alvo, list[(i + 1).mod(list.size)])
        refresh()
    }

    fun startAssign() {
        _assigning.value = true
        refresh()
    }

    fun cancelAssign() {
        _assigning.value = false
        refresh()
    }

    /** Recebe o botão apertado no controle enquanto "Definir botão" está ativo. */
    fun assign(e: KeyEvent) {
        val name = InputHub.buttonFor(e.keyCode)?.label ?: InputHub.extraName(e)
        Store.hotkey = Store.Hotkey(e.keyCode, e.scanCode, name)
        _assigning.value = false
        _state.update { read(assigning = false) }
    }
}
