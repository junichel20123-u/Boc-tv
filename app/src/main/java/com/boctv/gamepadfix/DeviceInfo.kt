package com.boctv.gamepadfix

import android.os.Build
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent

/** Descreve os InputDevice do sistema como o Android os classifica. */
object DeviceInfo {

    private val SOURCES = listOf(
        InputDevice.SOURCE_KEYBOARD to "KEYBOARD",
        InputDevice.SOURCE_DPAD to "DPAD",
        InputDevice.SOURCE_GAMEPAD to "GAMEPAD",
        InputDevice.SOURCE_JOYSTICK to "JOYSTICK",
        InputDevice.SOURCE_MOUSE to "MOUSE",
        InputDevice.SOURCE_MOUSE_RELATIVE to "MOUSE_RELATIVE",
        InputDevice.SOURCE_TOUCHPAD to "TOUCHPAD",
        InputDevice.SOURCE_TOUCHSCREEN to "TOUCHSCREEN",
        InputDevice.SOURCE_TOUCH_NAVIGATION to "TOUCH_NAVIGATION",
        InputDevice.SOURCE_TRACKBALL to "TRACKBALL",
        InputDevice.SOURCE_STYLUS to "STYLUS",
        InputDevice.SOURCE_ROTARY_ENCODER to "ROTARY_ENCODER",
        InputDevice.SOURCE_HDMI to "HDMI",
        0x04000000 to "SENSOR",
    )

    /** Teclas que interessam para gamepad; conferidas com hasKeys(). */
    val GAMEPAD_KEYS = intArrayOf(
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B,
        KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y,
        KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1,
        KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2,
        KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_BUTTON_THUMBR,
        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_SELECT,
        KeyEvent.KEYCODE_BUTTON_MODE, KeyEvent.KEYCODE_BACK,
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_CENTER,
    )

    val TRIGGER_AXES = setOf(
        MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_RTRIGGER,
        MotionEvent.AXIS_BRAKE, MotionEvent.AXIS_GAS,
    )

    fun sourcesToString(sources: Int): String =
        SOURCES.filter { (bit, _) -> sources and bit == bit }.joinToString("|") { it.second }
            .ifEmpty { "nenhuma" }

    fun has(sources: Int, bit: Int) = sources and bit == bit

    fun isGamepadLike(d: InputDevice) =
        has(d.sources, InputDevice.SOURCE_GAMEPAD) || has(d.sources, InputDevice.SOURCE_JOYSTICK)

    fun isMouse(d: InputDevice) =
        has(d.sources, InputDevice.SOURCE_MOUSE) || has(d.sources, InputDevice.SOURCE_MOUSE_RELATIVE)

    fun axisName(axis: Int): String = MotionEvent.axisToString(axis).removePrefix("AXIS_")

    fun keyName(code: Int): String = KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_")

    fun vidPid(d: InputDevice) = "%04x:%04x".format(d.vendorId, d.productId)

    fun label(d: InputDevice) = "${d.name} (${vidPid(d)})"

    fun allDevices(): List<InputDevice> =
        InputDevice.getDeviceIds().toList().mapNotNull { InputDevice.getDevice(it) }

    /** Eixos distintos do dispositivo (o mesmo eixo pode aparecer para várias fontes). */
    fun axesOf(d: InputDevice): List<InputDevice.MotionRange> =
        d.motionRanges.distinctBy { it.axis }

    fun describe(d: InputDevice): String = buildString {
        appendLine("#${d.id}  ${d.name}")
        appendLine("  vendor:product = ${vidPid(d)}")
        appendLine("  descriptor     = ${d.descriptor}")
        appendLine("  sources        = 0x%08x [%s]".format(d.sources, sourcesToString(d.sources)))
        val kb = when (d.keyboardType) {
            InputDevice.KEYBOARD_TYPE_ALPHABETIC -> "ALPHABETIC"
            InputDevice.KEYBOARD_TYPE_NON_ALPHABETIC -> "NON_ALPHABETIC"
            else -> "NONE"
        }
        append("  keyboardType   = $kb | controllerNumber = ${d.controllerNumber} | virtual = ${d.isVirtual}")
        if (Build.VERSION.SDK_INT >= 29) append(" | external = ${d.isExternal}")
        appendLine()
        appendLine("  vibrador       = ${if (d.vibrator.hasVibrator()) "sim" else "não"}")
        if (d.motionRanges.isEmpty()) {
            appendLine("  eixos          = nenhum")
        } else {
            appendLine("  eixos:")
            for (r in d.motionRanges) {
                appendLine(
                    "    %-10s fonte=%-14s min=%7.2f max=%7.2f flat=%5.2f fuzz=%5.2f".format(
                        axisName(r.axis), sourcesToString(r.source), r.min, r.max, r.flat, r.fuzz
                    )
                )
            }
        }
        val present = d.hasKeys(*GAMEPAD_KEYS)
        appendLine("  teclas declaradas: " + GAMEPAD_KEYS.indices.joinToString(" ") {
            keyName(GAMEPAD_KEYS[it]) + "=" + if (present[it]) "sim" else "não"
        })
    }

    /** Alertas sobre a classificação (gamepad ausente, mouse fantasma etc.). */
    fun alerts(): List<String> {
        val devs = allDevices().filter { !it.isVirtual }
        val pads = devs.filter { isGamepadLike(it) }
        val out = mutableListOf<String>()
        if (pads.isEmpty()) {
            out += "⚠ Nenhum dispositivo com fonte GAMEPAD/JOYSTICK conectado agora. " +
                "Se o controle está ligado e pareado, o Android NÃO o classifica como gamepad nesta conexão."
        }
        for (p in pads) {
            val axes = p.motionRanges.map { it.axis }.toSet()
            val trig = axes.filter { it in TRIGGER_AXES }.map { axisName(it) }
            val zrz = axes.filter { it == MotionEvent.AXIS_Z || it == MotionEvent.AXIS_RZ }.map { axisName(it) }
            val rxry = axes.filter { it == MotionEvent.AXIS_RX || it == MotionEvent.AXIS_RY }.map { axisName(it) }
            val parts = mutableListOf<String>()
            parts += if (trig.isNotEmpty()) "eixos de gatilho: ${trig.joinToString()}" else "SEM eixo de gatilho analógico (LTRIGGER/RTRIGGER/BRAKE/GAS)"
            if (zrz.isNotEmpty()) parts += "tem ${zrz.joinToString("/")}"
            if (rxry.isNotEmpty()) parts += "tem ${rxry.joinToString("/")}"
            val icon = if (trig.isNotEmpty()) "✔" else "⚠"
            out += "$icon ${label(p)} visto como [${sourcesToString(p.sources)}]; ${parts.joinToString("; ")}."
        }
        for (m in devs.filter { isMouse(it) }) {
            val sameHw = pads.any { it.vendorId == m.vendorId && it.productId == m.productId && m.vendorId != 0 }
            val sameName = pads.any { p -> p.name.split(" ").firstOrNull()?.let { w -> w.length > 2 && m.name.startsWith(w) } == true }
            out += if (sameHw || sameName || m.name.contains("8bitdo", true)) {
                "⚠ ${label(m)} é um dispositivo MOUSE que parece vir do controle. Navegadores podem seguir este mouse em vez do gamepad."
            } else {
                "ℹ Há um dispositivo MOUSE: ${label(m)} [${sourcesToString(m.sources)}]."
            }
        }
        return out
    }

    fun describeAll(): String = buildString {
        val devs = allDevices()
        appendLine("${devs.size} dispositivos de entrada:")
        appendLine()
        for (d in devs.sortedBy { if (isGamepadLike(it)) 0 else if (isMouse(it)) 1 else 2 }) {
            append(describe(d))
            appendLine()
        }
    }
}
