package com.boctv.gamepadfix.ui.input

import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.runtime.Immutable
import com.boctv.gamepadfix.DeviceInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Botões do desenho do controle (layout Xbox, o mesmo que o xCloud usa). */
enum class PadButton(val label: String) {
    A("A"), B("B"), X("X"), Y("Y"),
    LB("LB"), RB("RB"), L2("L2"), R2("R2"),
    L3("L3"), R3("R3"),
    VIEW("View"), MENU("Menu"), HOME("Home"),
    UP("D-pad ↑"), DOWN("D-pad ↓"), LEFT("D-pad ←"), RIGHT("D-pad →"),
}

/** Fotografia da entrada do controle de videogame (só leitura, para a UI). */
@Immutable
data class LiveInput(
    val deviceId: Int = -1,
    val pressed: Set<PadButton> = emptySet(),
    /** eixo (MotionEvent.AXIS_*) → valor, do último controle que mexeu */
    val axes: Map<Int, Float> = emptyMap(),
    /** Botões extras já vistos (fora do layout padrão), em ordem, e os apertados agora. */
    val extrasSeen: List<String> = emptyList(),
    val extrasPressed: Set<String> = emptySet(),
    /** Segurando B (ou View + Menu) para sair da tela de teste. */
    val exitHolding: Boolean = false,
)

/**
 * Recebe os eventos da Activity e mantém o estado ao vivo do controle.
 * Não consome nada sozinho: quem decide capturar é a Activity (só na tela de teste).
 */
object InputHub {
    private val _state = MutableStateFlow(LiveInput())
    val state: StateFlow<LiveInput> = _state.asStateFlow()

    private val keys = HashSet<PadButton>()
    private val hat = HashSet<PadButton>()
    private val axes = HashMap<Int, Float>()
    private var deviceId = -1

    /** Eventos brutos do controle (para quem precisa gravar, como o assistente). */
    var rawListener: ((InputEvent) -> Unit)? = null

    fun isFromPad(e: InputEvent): Boolean = e.device?.let { DeviceInfo.isGamepadLike(it) } == true

    /** Layout Nintendo → Xbox (Store.layout): troca A↔B e X↔Y para as posições do Xbox. */
    @Volatile var nintendoLayout = false

    private var exitHolding = false
    fun setExitHolding(on: Boolean) {
        if (on == exitHolding) return
        exitHolding = on
        emit()
    }

    fun buttonFor(keyCode: Int): PadButton? = labelFor(keyCode)?.let { b ->
        if (!nintendoLayout) b
        else when (b) {
            PadButton.A -> PadButton.B
            PadButton.B -> if (keyCode == KeyEvent.KEYCODE_BACK) b else PadButton.A
            PadButton.X -> PadButton.Y
            PadButton.Y -> PadButton.X
            else -> b
        }
    }

    /** Botão pelo código do Android, sem trocar o layout. */
    private fun labelFor(keyCode: Int): PadButton? = when (keyCode) {
        KeyEvent.KEYCODE_BUTTON_A -> PadButton.A
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> PadButton.B
        KeyEvent.KEYCODE_BUTTON_X -> PadButton.X
        KeyEvent.KEYCODE_BUTTON_Y -> PadButton.Y
        KeyEvent.KEYCODE_BUTTON_L1 -> PadButton.LB
        KeyEvent.KEYCODE_BUTTON_R1 -> PadButton.RB
        KeyEvent.KEYCODE_BUTTON_L2 -> PadButton.L2
        KeyEvent.KEYCODE_BUTTON_R2 -> PadButton.R2
        KeyEvent.KEYCODE_BUTTON_THUMBL -> PadButton.L3
        KeyEvent.KEYCODE_BUTTON_THUMBR -> PadButton.R3
        KeyEvent.KEYCODE_BUTTON_SELECT -> PadButton.VIEW
        KeyEvent.KEYCODE_BUTTON_START -> PadButton.MENU
        KeyEvent.KEYCODE_BUTTON_MODE -> PadButton.HOME
        KeyEvent.KEYCODE_DPAD_UP -> PadButton.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> PadButton.DOWN
        KeyEvent.KEYCODE_DPAD_LEFT -> PadButton.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> PadButton.RIGHT
        else -> null
    }

    fun onKey(e: KeyEvent) {
        if (!isFromPad(e)) return
        rawListener?.invoke(e)
        val b = buttonFor(e.keyCode)
        if (b == null) {
            onExtra(e)
            return
        }
        switchDevice(e.deviceId)
        val changed = when (e.action) {
            KeyEvent.ACTION_DOWN -> keys.add(b)
            KeyEvent.ACTION_UP -> keys.remove(b)
            else -> false
        }
        if (changed) emit()
    }

    fun onMotion(e: MotionEvent) {
        if (!e.isFromSource(InputDevice.SOURCE_CLASS_JOYSTICK)) return
        val dev = e.device ?: return
        rawListener?.invoke(e)
        switchDevice(e.deviceId)
        for (r in DeviceInfo.axesOf(dev)) axes[r.axis] = e.getAxisValue(r.axis)
        hat.clear()
        val hx = e.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hy = e.getAxisValue(MotionEvent.AXIS_HAT_Y)
        if (hx < -0.5f) hat += PadButton.LEFT
        if (hx > 0.5f) hat += PadButton.RIGHT
        if (hy < -0.5f) hat += PadButton.UP
        if (hy > 0.5f) hat += PadButton.DOWN
        emit()
    }

    private val extrasSeen = LinkedHashSet<String>()
    private val extrasPressed = HashSet<String>()

    /** Nome de um botão fora do layout padrão (ex.: BUTTON_C, BUTTON_1, ou o código físico). */
    fun extraName(e: KeyEvent): String =
        if (e.keyCode == KeyEvent.KEYCODE_UNKNOWN) "Código físico ${e.scanCode}" else DeviceInfo.keyName(e.keyCode)

    private fun onExtra(e: KeyEvent) {
        // volume, energia etc. não são botões do controle
        if (e.keyCode in IGNORE) return
        switchDevice(e.deviceId)
        val n = extraName(e)
        extrasSeen += n
        when (e.action) {
            KeyEvent.ACTION_DOWN -> extrasPressed += n
            KeyEvent.ACTION_UP -> extrasPressed -= n
        }
        emit()
    }

    private val IGNORE = setOf(
        KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE,
        KeyEvent.KEYCODE_POWER, KeyEvent.KEYCODE_HOME,
    )

    /** Outro controle começou a mexer: zera o estado do anterior. */
    private fun switchDevice(id: Int) {
        if (id == deviceId) return
        deviceId = id
        keys.clear(); hat.clear(); axes.clear(); extrasPressed.clear()
    }

    fun reset() {
        keys.clear(); hat.clear(); axes.clear(); extrasPressed.clear()
        exitHolding = false
        emit()
    }

    private fun emit() {
        _state.value = LiveInput(deviceId, keys + hat, HashMap(axes), extrasSeen.toList(), HashSet(extrasPressed), exitHolding)
    }
}
