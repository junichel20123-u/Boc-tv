package com.boctv.gamepadfix.ui.profiles

import android.app.Application
import android.view.InputDevice
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.boctv.gamepadfix.DeviceInfo
import com.boctv.gamepadfix.Fonte
import com.boctv.gamepadfix.MeuPerfil
import com.boctv.gamepadfix.MeusPerfis
import com.boctv.gamepadfix.ScriptBuilder
import com.boctv.gamepadfix.Store
import com.boctv.gamepadfix.ui.input.InputHub
import com.boctv.gamepadfix.ui.input.LiveInput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

@Immutable
data class ProfileRow(
    val id: String,
    val nome: String,
    val descricao: String,
    val custom: Boolean,
    /** "Better xCloud", "TV Bro" — onde o perfil está em uso. */
    val usadoEm: List<String>,
)

@Immutable
data class ProfilesUiState(
    val prontos: List<ProfileRow> = emptyList(),
    val meus: List<ProfileRow> = emptyList(),
    val selected: String = "auto",
    val mapping: List<String> = emptyList(),
    val preview: PreviewResult = PreviewResult(0f, 0f, 0f, 0f),
    val connected: Boolean = false,
    /** Perfil sendo editado (cópia), ou null. */
    val editing: MeuPerfil? = null,
    val editingIsNew: Boolean = false,
    /** Muda ao salvar/aplicar (dispara o check de confirmação). */
    val confirmTick: Int = 0,
    val confirmText: String = "",
)

/**
 * Perfis: lista (prontos + do usuário), prévia ao vivo com o controle e editor.
 * A prévia usa [WebPadPreview]; salvar grava em [MeusPerfis] (vai para o script como CONFIG.meus).
 */
class ProfilesViewModel(app: Application) : AndroidViewModel(app) {
    private val selected = MutableStateFlow(Store.perfil(Store.XCLOUD).takeIf { it != "desligado" } ?: "auto")
    private val editing = MutableStateFlow<Pair<MeuPerfil, Boolean>?>(null)
    private val tick = MutableStateFlow(0 to "")
    private val rowsTick = MutableStateFlow(0)

    private var first: FloatArray? = null
    private var minSeen: FloatArray? = null

    val state: StateFlow<ProfilesUiState> = combine(InputHub.state, selected, editing, tick, rowsTick) { live, sel, ed, t, _ ->
        build(live, sel, ed, t)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(2000), ProfilesUiState())

    private fun rows(): Pair<List<ProfileRow>, List<ProfileRow>> {
        fun uso(id: String) = buildList {
            if (Store.correcaoLigada(Store.XCLOUD) && Store.perfil(Store.XCLOUD) == id) add("Better xCloud")
            if (Store.correcaoLigada(Store.TVBRO) && Store.perfil(Store.TVBRO) == id) add("TV Bro")
        }
        val prontos = ScriptBuilder.PERFIS.filter { it.id != "desligado" }
            .map { ProfileRow(it.id, it.nome, it.descricao, false, uso(it.id)) }
        val meus = MeusPerfis.list().map {
            ProfileRow(it.id, it.nome, "Seu perfil. " + WebPadPreview.describe(it.id).first(), true, uso(it.id))
        }
        return prontos to meus
    }

    private fun build(live: LiveInput, sel: String, ed: Pair<MeuPerfil, Boolean>?, t: Pair<Int, String>): ProfilesUiState {
        val dev = live.deviceId.takeIf { it >= 0 }?.let { InputDevice.getDevice(it) }
            ?: DeviceInfo.allDevices().firstOrNull { !it.isVirtual && DeviceInfo.isGamepadLike(it) }
        val pad = WebPadPreview.simulate(dev, live)
        if (live.axes.isNotEmpty()) {
            if (first == null || first!!.size != pad.axes.size) first = pad.axes.copyOf()
            val m = minSeen?.takeIf { it.size == pad.axes.size } ?: pad.axes.copyOf()
            for (i in m.indices) m[i] = minOf(m[i], pad.axes[i])
            minSeen = m
        }
        val (prontos, meus) = rows()
        val preview = if (ed != null) WebPadPreview.applyCustom(ed.first, pad, minSeen)
        else WebPadPreview.apply(sel, pad, first, minSeen)
        return ProfilesUiState(
            prontos = prontos, meus = meus, selected = sel,
            mapping = if (ed != null) WebPadPreview.describeCustom(ed.first) else WebPadPreview.describe(sel),
            preview = preview, connected = dev != null,
            editing = ed?.first, editingIsNew = ed?.second == true,
            confirmTick = t.first, confirmText = t.second,
        )
    }

    fun select(id: String) {
        if (editing.value == null) selected.value = id
    }

    fun use(alvo: String) {
        Store.setPerfil(alvo, selected.value)
        Store.setCorrecaoLigada(alvo, true)
        rowsTick.value++
        tick.value = tick.value.first + 1 to "Aplicado no ${if (alvo == Store.TVBRO) "TV Bro" else "Better xCloud"}"
    }

    fun duplicate() {
        editing.value = MeusPerfis.template(selected.value) to true
    }

    fun edit() {
        MeusPerfis.get(selected.value)?.let { editing.value = it to false }
    }

    fun delete() {
        val id = selected.value
        if (MeusPerfis.get(id) == null) return
        MeusPerfis.delete(id)
        selected.value = "auto"
        rowsTick.value++
        tick.value = tick.value.first + 1 to "Perfil apagado"
    }

    // ---------- editor ----------

    private fun change(f: (MeuPerfil) -> MeuPerfil) {
        editing.value?.let { (p, n) -> editing.value = f(p) to n }
    }

    private fun Fonte.step(d: Int) = copy(indice = (indice + d).coerceIn(0, if (eixo) 9 else 16))
    private fun Fonte.cycleExtra() = if (eixo) copy(repouso = when (repouso) { -1 -> 0; 0 -> null; else -> -1 })
    else copy(digital = !digital)

    fun toggleTipo(l2: Boolean) = change { p ->
        if (l2) p.copy(l2 = if (p.l2.eixo) Fonte("botao", 6) else Fonte("eixo", 4, -1))
        else p.copy(r2 = if (p.r2.eixo) Fonte("botao", 7) else Fonte("eixo", 5, -1))
    }

    fun step(l2: Boolean, d: Int) = change { p -> if (l2) p.copy(l2 = p.l2.step(d)) else p.copy(r2 = p.r2.step(d)) }
    fun cycleExtra(l2: Boolean) = change { p -> if (l2) p.copy(l2 = p.l2.cycleExtra()) else p.copy(r2 = p.r2.cycleExtra()) }

    private val DIREITO = listOf<Pair<Int, Int>?>(null, 4 to 5, 2 to 3, 3 to 4, 6 to 7)
    fun cycleDireito() = change { p -> p.copy(direito = DIREITO[(DIREITO.indexOf(p.direito) + 1).mod(DIREITO.size)]) }

    fun save() {
        val (p, _) = editing.value ?: return
        MeusPerfis.save(p)
        editing.value = null
        selected.value = p.id
        rowsTick.value++
        tick.value = tick.value.first + 1 to "Salvo: ${p.nome}"
    }

    fun cancel() {
        editing.value = null
    }
}
