package com.boctv.gamepadfix.ui.test

import android.app.Application
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.MotionEvent
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.boctv.gamepadfix.DeviceInfo
import com.boctv.gamepadfix.ui.input.InputHub
import com.boctv.gamepadfix.ui.input.LiveInput
import com.boctv.gamepadfix.ui.input.PadButton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.boctv.gamepadfix.Store

/** Tudo que a tela "Testar controle" desenha. */
@Immutable
data class TestUiState(
    val connected: Boolean = false,
    val name: String = "",
    val ids: String = "",
    val sources: String = "",
    val pressed: Set<PadButton> = emptySet(),
    val lx: Float = 0f, val ly: Float = 0f,
    val rx: Float = 0f, val ry: Float = 0f,
    val l2: Float = 0f, val r2: Float = 0f,
    val l2Analog: Boolean = true, val r2Analog: Boolean = true,
    /** Origem técnica dos gatilhos/analógico (só nos detalhes avançados). */
    val l2Source: String = "", val r2Source: String = "", val rightStickSource: String = "",
    val liveAxes: String = "",
    val deviceDump: String = "",
    /** Botões fora do layout padrão (pás traseiras, C/Z, captura…): vistos e apertados agora. */
    val extrasSeen: List<String> = emptyList(),
    val extrasPressed: Set<String> = emptySet(),
    /** Botão que cada pá traseira envia (null = ainda não identificada). */
    val paddleLeft: String? = null,
    val paddleRight: String? = null,
    /** Identificar pás: 0 = parado, 1 = esperando a esquerda, 2 = a direita, 3 = pronto. */
    val learning: Int = 0,
    /** Segurando B (ou View + Menu) para sair: mostra a barra de saída. */
    val exitHolding: Boolean = false,
    /** O controle parece estar em modo Switch (Nintendo) e o layout Nintendo → Xbox está desligado. */
    val suggestNintendo: Boolean = false,
    /** Layout Nintendo → Xbox ligado (A↔B e X↔Y trocados no desenho e nos scripts). */
    val nintendoLayout: Boolean = false,
) {
    /** Nomes de tudo que está apertado agora (botões padrão + extras). */
    val pressedNames: Set<String> get() = pressed.map { it.label }.toSet() + extrasPressed
    val leftPaddleDown get() = paddleLeft != null && paddleLeft in pressedNames
    val rightPaddleDown get() = paddleRight != null && paddleRight in pressedNames
}

/** Valor de um gatilho já em 0..1 e de onde ele veio. */
data class TriggerRead(val value: Float, val analog: Boolean, val source: String)

/**
 * Lê gatilhos e analógicos do jeito que o Android os entrega. Só para mostrar na tela:
 * não altera o script de correção nem o diagnóstico.
 */
object TriggerReader {
    private fun has(dev: InputDevice, axis: Int) = dev.motionRanges.any { it.axis == axis }

    private fun norm(dev: InputDevice, axis: Int, axes: Map<Int, Float>): Float {
        val r = dev.motionRanges.firstOrNull { it.axis == axis } ?: return 0f
        val span = (r.max - r.min).takeIf { it > 0f } ?: return 0f
        val v = axes[axis] ?: r.min
        return ((v - r.min) / span).coerceIn(0f, 1f)
    }

    /** Z/RZ só contam como gatilho quando o analógico direito está em RX/RY. */
    private fun zIsTrigger(dev: InputDevice) =
        has(dev, MotionEvent.AXIS_RX) && has(dev, MotionEvent.AXIS_RY) && has(dev, MotionEvent.AXIS_Z)

    fun trigger(dev: InputDevice?, axes: Map<Int, Float>, digital: Boolean, left: Boolean): TriggerRead {
        val d = if (digital) 1f else 0f
        if (dev == null) return TriggerRead(d, false, "")
        val candidates = if (left) listOf(MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_BRAKE)
        else listOf(MotionEvent.AXIS_RTRIGGER, MotionEvent.AXIS_GAS)
        val z = if (left) MotionEvent.AXIS_Z else MotionEvent.AXIS_RZ
        val axis = candidates.firstOrNull { has(dev, it) } ?: z.takeIf { zIsTrigger(dev) && has(dev, it) }
        return if (axis != null) {
            val v = norm(dev, axis, axes)
            TriggerRead(maxOf(v, d), true, "eixo ${DeviceInfo.axisName(axis)}" + if (digital) " + tecla" else "")
        } else {
            TriggerRead(d, false, "tecla ${if (left) "BUTTON_L2" else "BUTTON_R2"}")
        }
    }

    /** Analógico direito: RX/RY; ou Z/RZ quando não estão sendo usados como gatilho. */
    fun rightStick(dev: InputDevice?, axes: Map<Int, Float>): Triple<Float, Float, String> {
        if (dev == null) return Triple(0f, 0f, "")
        return when {
            has(dev, MotionEvent.AXIS_RX) && has(dev, MotionEvent.AXIS_RY) ->
                Triple(axes[MotionEvent.AXIS_RX] ?: 0f, axes[MotionEvent.AXIS_RY] ?: 0f, "eixos RX/RY")
            has(dev, MotionEvent.AXIS_Z) && has(dev, MotionEvent.AXIS_RZ) ->
                Triple(axes[MotionEvent.AXIS_Z] ?: 0f, axes[MotionEvent.AXIS_RZ] ?: 0f, "eixos Z/RZ")
            else -> Triple(0f, 0f, "não encontrado")
        }
    }

    fun build(live: LiveInput, dev: InputDevice?): TestUiState {
        if (dev == null) return TestUiState(
            pressed = live.pressed, extrasSeen = live.extrasSeen, extrasPressed = live.extrasPressed,
            exitHolding = live.exitHolding, nintendoLayout = InputHub.nintendoLayout,
        )
        val l2 = trigger(dev, live.axes, PadButton.L2 in live.pressed, left = true)
        val r2 = trigger(dev, live.axes, PadButton.R2 in live.pressed, left = false)
        val (rx, ry, rs) = rightStick(dev, live.axes)
        return TestUiState(
            connected = true,
            name = dev.name,
            ids = "fabricante:produto ${DeviceInfo.vidPid(dev)}",
            sources = DeviceInfo.sourcesToString(dev.sources),
            pressed = live.pressed,
            lx = live.axes[MotionEvent.AXIS_X] ?: 0f,
            ly = live.axes[MotionEvent.AXIS_Y] ?: 0f,
            rx = rx, ry = ry,
            l2 = l2.value, r2 = r2.value,
            l2Analog = l2.analog, r2Analog = r2.analog,
            l2Source = l2.source, r2Source = r2.source, rightStickSource = rs,
            liveAxes = DeviceInfo.axesOf(dev).joinToString("   ") {
                "${DeviceInfo.axisName(it.axis)} %.2f".format(live.axes[it.axis] ?: 0f)
            },
            deviceDump = DeviceInfo.describe(dev),
            extrasSeen = live.extrasSeen,
            extrasPressed = live.extrasPressed,
            exitHolding = live.exitHolding,
            suggestNintendo = !InputHub.nintendoLayout && looksNintendo(dev),
            nintendoLayout = InputHub.nintendoLayout,
        )
    }

    /** Controle no modo Switch: fabricante Nintendo (057e) ou nome de controle da Nintendo. */
    fun looksNintendo(dev: InputDevice) =
        dev.vendorId == 0x057e || Regex("Nintendo|Pro Controller|Joy-?Con", RegexOption.IGNORE_CASE).containsMatchIn(dev.name)
}

class TestViewModel(app: Application) : AndroidViewModel(app), InputManager.InputDeviceListener {
    private val im = app.getSystemService(InputManager::class.java)
    private val devicesTick = MutableStateFlow(0)
    private val learn = MutableStateFlow(0)
    private val paddles = MutableStateFlow(Store.paddleLeft to Store.paddleRight)

    val state: StateFlow<TestUiState> = combine(InputHub.state, devicesTick, learn, paddles) { live, _, step, pads ->
        val dev = live.deviceId.takeIf { it >= 0 }?.let { InputDevice.getDevice(it) }
            ?: DeviceInfo.allDevices().firstOrNull { !it.isVirtual && DeviceInfo.isGamepadLike(it) }
        TriggerReader.build(live, dev).copy(paddleLeft = pads.first, paddleRight = pads.second, learning = step)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(2000), TestUiState())

    private var learnJob: Job? = null

    /** Identificar pás: o próximo botão novo apertado vira a pá esquerda, depois a direita. */
    fun startLearning() {
        learnJob?.cancel()
        learn.value = 1
        learnJob = viewModelScope.launch {
            var prev = names(InputHub.state.value)
            InputHub.state.collect { live ->
                val now = names(live)
                val new = (now - prev).firstOrNull()
                prev = now
                if (new != null) when (learn.value) {
                    1 -> {
                        Store.paddleLeft = new
                        paddles.value = new to paddles.value.second
                        learn.value = 2
                    }
                    2 -> {
                        Store.paddleRight = new
                        paddles.value = paddles.value.first to new
                        learn.value = 3
                        delay(1800)
                        learn.value = 0
                        learnJob?.cancel()
                    }
                }
            }
        }
    }

    fun cancelLearning() {
        learnJob?.cancel()
        learn.value = 0
    }

    private fun names(l: LiveInput) = l.pressed.map { it.label }.toSet() + l.extrasPressed

    init {
        im.registerInputDeviceListener(this, Handler(Looper.getMainLooper()))
    }

    override fun onInputDeviceAdded(deviceId: Int) { devicesTick.value++ }
    override fun onInputDeviceRemoved(deviceId: Int) {
        InputHub.reset()
        devicesTick.value++
    }
    override fun onInputDeviceChanged(deviceId: Int) { devicesTick.value++ }

    override fun onCleared() {
        im.unregisterInputDeviceListener(this)
    }
}
