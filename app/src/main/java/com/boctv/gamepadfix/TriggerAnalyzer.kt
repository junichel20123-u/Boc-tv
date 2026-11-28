package com.boctv.gamepadfix

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import kotlin.math.abs

/** Resultado do assistente de L2/R2 (teste ao vivo antigo e Assistente novo usam o mesmo). */
data class TriggerAnalysis(
    val mainDeviceId: Int?,
    val devLabel: String,
    val l2code: String,
    val l2det: String,
    val r2code: String,
    val r2det: String,
    val rsDet: String,
    val block: String,
    /** Eixos que moveram em cada etapa: eixo → estatística (min/max/último). */
    val l2Axes: Map<Int, AxisStat>,
    val r2Axes: Map<Int, AxisStat>,
    val rsAxes: List<Int>,
)

/**
 * Análise das etapas gravadas (repouso, L2, R2, analógico direito).
 * Código movido de LiveTestActivity sem mudar o comportamento.
 */
object TriggerAnalyzer {

    /** Classifica como o gatilho chega no Android. */
    fun classify(r: StepRecorder, left: Boolean): Pair<String, String> {
        val trig = if (left) setOf(MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_BRAKE)
        else setOf(MotionEvent.AXIS_RTRIGGER, MotionEvent.AXIS_GAS)
        val expectedKey = if (left) KeyEvent.KEYCODE_BUTTON_L2 else KeyEvent.KEYCODE_BUTTON_R2
        val moved = r.moved()
        val axisNames = moved.map { (d, a) ->
            val s = r.stat(d, a)!!
            "${DeviceInfo.axisName(a)} %.2f..%.2f".format(s.min, s.max)
        }.distinct()
        val keyNames = r.keyCodes.map { DeviceInfo.keyName(it) }
        val keyPart = if (keyNames.isEmpty()) "" else " + tecla ${keyNames.joinToString("/")}"
        return when {
            moved.any { it.second in trig } -> "EIXO_GATILHO" to axisNames.joinToString(", ") + keyPart
            moved.isNotEmpty() -> "EIXO_FORA_PADRAO" to axisNames.joinToString(", ") + keyPart
            expectedKey in r.keyCodes -> "SO_TECLA" to "só digital: ${keyNames.joinToString("/")}"
            r.keyCodes.isNotEmpty() -> "TECLA_ERRADA" to "gerou ${keyNames.joinToString("/")}"
            r.pointerEvents > 0 -> "PONTEIRO" to "só eventos de mouse/ponteiro"
            else -> "NENHUM" to "nenhum evento chegou ao app"
        }
    }

    fun describeStep(r: StepRecorder): String = buildString {
        append("   teclas: ")
        append(if (r.keyCounts.isEmpty()) "nenhuma" else r.keyCounts.entries.joinToString(", ") { "${it.key} x${it.value}" })
        append("\n   eixos: ")
        val moved = r.moved()
        append(if (moved.isEmpty()) "nenhum" else moved.joinToString(", ") { (d, a) ->
            val s = r.stat(d, a)!!
            "${DeviceInfo.axisName(a)}#$d %.2f..%.2f (fim %.2f)".format(s.min, s.max, s.last)
        })
    }

    private fun movedOf(r: StepRecorder): Map<Int, AxisStat> =
        r.moved().filter { InputDevice.getDevice(it.first)?.let(DeviceInfo::isGamepadLike) != false }
            .associate { (d, a) -> a to r.stat(d, a)!! }

    fun analyze(
        l2: StepRecorder,
        r2: StepRecorder,
        rs: StepRecorder,
        restSnapshot: Map<Long, Float>,
        title: String = "[ANDROID — teste ao vivo]",
    ): TriggerAnalysis {
        // Dispositivo principal: o que mais gerou eventos nas etapas ativas.
        val counts = HashMap<Int, Int>()
        for (r in listOf(l2, r2, rs)) r.deviceEvents.forEach { (d, n) -> counts.merge(d, n, Int::plus) }
        val mainId = counts.maxByOrNull { it.value }?.key
        val mainDev = mainId?.let { InputDevice.getDevice(it) }
        val devLabel = mainDev?.let { DeviceInfo.label(it) } ?: "nenhum evento"

        val (l2code, l2det) = classify(l2, left = true)
        val (r2code, r2det) = classify(r2, left = false)
        val rsMoved = rs.moved().filter { InputDevice.getDevice(it.first)?.let(DeviceInfo::isGamepadLike) == true }
        val rsAxes = rsMoved.map { DeviceInfo.axisName(it.second) }.distinct()
        val rsDet = if (rsAxes.isEmpty()) "nenhum eixo moveu" else rsAxes.joinToString(", ")

        val restOff = if (mainId == null) "" else restSnapshot.filter { (k, v) ->
            (k ushr 32).toInt() == mainId && abs(v) > 0.2f
        }.entries.joinToString(", ") { "${DeviceInfo.axisName((it.key and 0xffffffffL).toInt())}=%.2f".format(it.value) }

        val block = buildString {
            appendLine("$title ${Report.now()}")
            appendLine("Dispositivo principal: $devLabel" + (mainDev?.let { " [${DeviceInfo.sourcesToString(it.sources)}]" } ?: ""))
            appendLine("Eixos fora de zero em repouso: ${restOff.ifEmpty { "nenhum" }}")
            appendLine("L2 → $l2code: $l2det")
            appendLine(describeStep(l2))
            appendLine("R2 → $r2code: $r2det")
            appendLine(describeStep(r2))
            appendLine("Analógico direito → eixos: $rsDet")
            if (listOf(l2, r2, rs).any { it.pointerEvents > 0 }) {
                appendLine("⚠ Houve eventos de PONTEIRO (mouse) durante o teste: L2=${l2.pointerEvents} R2=${r2.pointerEvents} direito=${rs.pointerEvents}")
            }
        }
        return TriggerAnalysis(
            mainId, devLabel, l2code, l2det, r2code, r2det, rsDet, block,
            movedOf(l2), movedOf(r2), rsMoved.map { it.second }.distinct(),
        )
    }

    /** Grava no relatório (mesmo formato de antes). */
    fun save(a: TriggerAnalysis) {
        Store.addBlock(a.block)
        Store.addSummary("LIVE", a.devLabel, a.l2code, a.l2det, a.r2code, a.r2det, a.rsDet)
    }
}
