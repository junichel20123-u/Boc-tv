package com.boctv.gamepadfix.ui.wizard

import android.app.Application
import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.boctv.gamepadfix.DeviceInfo
import com.boctv.gamepadfix.ProfileSuggester
import com.boctv.gamepadfix.ScriptBuilder
import com.boctv.gamepadfix.StepRecorder
import com.boctv.gamepadfix.Store
import com.boctv.gamepadfix.Suggestion
import com.boctv.gamepadfix.TriggerAnalyzer
import com.boctv.gamepadfix.ui.input.InputHub
import com.boctv.gamepadfix.ui.input.PadButton
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class WizardStep(val title: String) {
    INTRO("Começar"),
    REST("Solte tudo"),
    L2("Gatilho L2"),
    R2("Gatilho R2"),
    STICK("Analógico direito"),
    RESULT("Resultado"),
}

@Immutable
data class WizardResult(
    val suggestion: Suggestion,
    val profileName: String?,
    val stickText: String,
)

@Immutable
data class WizardUiState(
    val step: WizardStep = WizardStep.INTRO,
    val deviceName: String? = null,
    /** 0..1: quanto o gatilho/analógico se moveu nesta etapa (barra "detectando"). */
    val progress: Float = 0f,
    /** A etapa atual já detectou o que precisava. */
    val detected: Boolean = false,
    /** A etapa passou do tempo sem detectar. */
    val timedOut: Boolean = false,
    val secondsLeft: Int = 0,
    val result: WizardResult? = null,
    /** Apps em que o perfil sugerido já foi aplicado (Store.XCLOUD / Store.TVBRO). */
    val applied: Set<String> = emptySet(),
)

/**
 * Assistente de correção: grava repouso → L2 → R2 → analógico direito com o mesmo
 * [StepRecorder]/[TriggerAnalyzer] do teste ao vivo e sugere o perfil ([ProfileSuggester]).
 */
class WizardViewModel(app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow(WizardUiState(deviceName = currentPadName()))
    val state: StateFlow<WizardUiState> = _state.asStateFlow()

    /** true enquanto as etapas gravam: a Activity captura os botões do controle. */
    private val _capturing = MutableStateFlow(false)
    val capturing: StateFlow<Boolean> = _capturing.asStateFlow()

    private var job: Job? = null
    private var current: StepRecorder? = null
    private val lastValues = HashMap<Long, Float>()
    private var rest: Map<Long, Float> = emptyMap()

    private fun currentPadName() =
        DeviceInfo.allDevices().firstOrNull { !it.isVirtual && DeviceInfo.isGamepadLike(it) }?.name

    fun refreshDevice() = _state.update { it.copy(deviceName = currentPadName()) }

    fun start() {
        cancel()
        lastValues.clear()
        InputHub.rawListener = ::onRaw
        _capturing.value = true
        job = viewModelScope.launch {
            _state.value = WizardUiState(step = WizardStep.REST, deviceName = currentPadName())
            record("repouso")
            countdown(WizardStep.REST, 2500)
            rest = HashMap(lastValues)

            val l2 = record("l2").also { triggerStep(WizardStep.L2, PadButton.L2) }
            val r2 = record("r2").also { triggerStep(WizardStep.R2, PadButton.R2) }
            val rs = record("rs").also { stickStep() }
            current = null

            val a = TriggerAnalyzer.analyze(l2, r2, rs, rest, "[ANDROID — assistente]")
            TriggerAnalyzer.save(a)
            val sug = ProfileSuggester.suggest(a)
            val stick = if (a.rsAxes.isEmpty()) "Não mexeu" else "Eixos " + a.rsAxes.joinToString("/") { DeviceInfo.axisName(it) }
            stopCapture()
            _state.update {
                it.copy(
                    step = WizardStep.RESULT, progress = 0f, detected = true, timedOut = false,
                    result = WizardResult(sug, sug.profileId?.let(ScriptBuilder::nome), stick),
                    applied = emptySet(),
                )
            }
        }
    }

    private fun record(id: String) = StepRecorder(id).also { current = it }

    private suspend fun countdown(step: WizardStep, ms: Long) {
        _state.update { it.copy(step = step, progress = 0f, detected = false, timedOut = false) }
        val t0 = System.currentTimeMillis()
        while (true) {
            val e = System.currentTimeMillis() - t0
            if (e >= ms) break
            _state.update { it.copy(progress = e / ms.toFloat(), secondsLeft = ((ms - e + 999) / 1000).toInt()) }
            delay(50)
        }
    }

    /** Espera apertar até o fim e soltar (ou 12 s). */
    private suspend fun triggerStep(step: WizardStep, key: PadButton) {
        _state.update { it.copy(step = step, progress = 0f, detected = false, timedOut = false) }
        val exclude = setOf(MotionEvent.AXIS_X, MotionEvent.AXIS_Y, MotionEvent.AXIS_HAT_X, MotionEvent.AXIS_HAT_Y)
        val t0 = System.currentTimeMillis()
        var pressedSeen = false
        while (true) {
            val e = System.currentTimeMillis() - t0
            val p = maxOf(deviation(exclude = exclude), if (key in InputHub.state.value.pressed) 1f else 0f)
            if (p > 0.6f) pressedSeen = true
            _state.update { it.copy(progress = p, secondsLeft = ((TRIGGER_MS - e + 999) / 1000).toInt().coerceAtLeast(0)) }
            if (pressedSeen && p < 0.2f) {
                _state.update { it.copy(detected = true, progress = 1f) }
                delay(700)
                return
            }
            if (e >= TRIGGER_MS) {
                _state.update { it.copy(timedOut = true) }
                delay(900)
                return
            }
            delay(40)
        }
    }

    /** Analógico direito: mexido por ~1 s (ou 8 s). */
    private suspend fun stickStep() {
        _state.update { it.copy(step = WizardStep.STICK, progress = 0f, detected = false, timedOut = false) }
        val only = setOf(MotionEvent.AXIS_RX, MotionEvent.AXIS_RY, MotionEvent.AXIS_Z, MotionEvent.AXIS_RZ)
        val t0 = System.currentTimeMillis()
        var movedMs = 0L
        var last = t0
        while (true) {
            val now = System.currentTimeMillis()
            val p = deviation(only = only)
            if (p > 0.5f) movedMs += now - last
            last = now
            _state.update { it.copy(progress = (movedMs / 1000f).coerceAtMost(1f), secondsLeft = ((STICK_MS - (now - t0) + 999) / 1000).toInt().coerceAtLeast(0)) }
            if (movedMs >= 1000) {
                _state.update { it.copy(detected = true, progress = 1f) }
                delay(600)
                return
            }
            if (now - t0 >= STICK_MS) {
                _state.update { it.copy(timedOut = true) }
                delay(900)
                return
            }
            delay(40)
        }
    }

    /** Maior desvio (0..1) de um eixo em relação ao repouso, normalizado pela faixa do eixo. */
    private fun deviation(exclude: Set<Int> = emptySet(), only: Set<Int>? = null): Float {
        var best = 0f
        for ((k, v) in lastValues) {
            val dev = InputDevice.getDevice((k ushr 32).toInt()) ?: continue
            val axis = (k and 0xffffffffL).toInt()
            if (axis in exclude || (only != null && axis !in only)) continue
            val r = dev.motionRanges.firstOrNull { it.axis == axis } ?: continue
            val span = (r.max - r.min).takeIf { it > 0f } ?: continue
            val base = rest[k] ?: if (only != null) 0f else r.min
            best = maxOf(best, (abs(v - base) / span * if (only != null) 2f else 1f).coerceIn(0f, 1f))
        }
        return best
    }

    /** Mesma gravação do teste ao vivo (com amostras históricas). */
    private fun onRaw(e: InputEvent) {
        val rec = current
        when (e) {
            is KeyEvent -> rec?.onKey(e)
            is MotionEvent -> {
                val dev = e.device ?: return
                rec?.countMotion(e.deviceId)
                for (r in DeviceInfo.axesOf(dev)) {
                    if (rec != null) for (h in 0 until e.historySize) rec.onAxis(e.deviceId, r.axis, e.getHistoricalAxisValue(r.axis, h))
                    val v = e.getAxisValue(r.axis)
                    rec?.onAxis(e.deviceId, r.axis, v)
                    lastValues[StepRecorder.key(e.deviceId, r.axis)] = v
                }
            }
        }
    }

    fun apply(alvo: String) {
        val id = _state.value.result?.suggestion?.profileId ?: return
        Store.setPerfil(alvo, id)
        _state.update { it.copy(applied = it.applied + alvo) }
    }

    private fun stopCapture() {
        _capturing.value = false
        InputHub.rawListener = null
    }

    /** Sair do assistente no meio: para tudo e volta ao início. */
    fun cancel() {
        job?.cancel()
        job = null
        current = null
        stopCapture()
        _state.value = WizardUiState(deviceName = currentPadName())
    }

    override fun onCleared() = stopCapture()

    companion object {
        const val TRIGGER_MS = 12_000L
        const val STICK_MS = 8_000L
    }
}
