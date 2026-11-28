package com.boctv.gamepadfix.ui.profiles

import android.view.InputDevice
import android.view.MotionEvent
import com.boctv.gamepadfix.DeviceInfo
import com.boctv.gamepadfix.Fonte
import com.boctv.gamepadfix.MeusPerfis
import com.boctv.gamepadfix.Store
import com.boctv.gamepadfix.ui.input.LiveInput
import com.boctv.gamepadfix.ui.input.PadButton
import org.json.JSONObject

/** O controle como a página (Gamepad API) o vê: axes[] e buttons[] (17). */
class WebPad(val axes: FloatArray, val buttons: FloatArray)

/** Resultado da prévia: o que o Better xCloud receberia com o perfil. */
data class PreviewResult(val l2: Float, val r2: Float, val rx: Float, val ry: Float)

/**
 * Prévia ao vivo dos perfis. Só para exibir — não altera o script.
 *
 * 1. [simulate] reproduz como o Chromium Android monta um controle "desconhecido" (UnknownGamepadMappings,
 *    versão com eixos extras): direito = RX|Z / RY|RZ; gatilhos = LTRIGGER|BRAKE e RTRIGGER|GAS|THROTTLE (os dois
 *    precisam existir, senão viram eixos extras); demais eixos entram como extras a partir de axes[4].
 * 2. [apply] aplica o perfil do mesmo jeito que assets/boctv-remap.js.
 */
object WebPadPreview {
    private val BUTTON_INDEX = mapOf(
        PadButton.A to 0, PadButton.B to 1, PadButton.X to 2, PadButton.Y to 3,
        PadButton.LB to 4, PadButton.RB to 5, PadButton.L2 to 6, PadButton.R2 to 7,
        PadButton.VIEW to 8, PadButton.MENU to 9, PadButton.L3 to 10, PadButton.R3 to 11,
        PadButton.UP to 12, PadButton.DOWN to 13, PadButton.LEFT to 14, PadButton.RIGHT to 15, PadButton.HOME to 16,
    )

    fun simulate(dev: InputDevice?, live: LiveInput): WebPad {
        val axesOfDev = dev?.let { DeviceInfo.axesOf(it).map { r -> r.axis } } ?: emptyList()
        fun has(a: Int) = a in axesOfDev
        fun raw(a: Int) = live.axes[a] ?: 0f
        val extras = ArrayList<Int>()
        fun pick(vararg c: Int): Int? {
            val present = c.filter(::has)
            extras += present.drop(1)
            return present.firstOrNull()
        }
        var rsx = pick(MotionEvent.AXIS_RX, MotionEvent.AXIS_Z)
        var rsy = pick(MotionEvent.AXIS_RY, MotionEvent.AXIS_RZ)
        if (rsx == null || rsy == null) { rsx?.let(extras::add); rsy?.let(extras::add); rsx = null; rsy = null }
        var lt = pick(MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_BRAKE)
        var rt = pick(MotionEvent.AXIS_RTRIGGER, MotionEvent.AXIS_GAS, MotionEvent.AXIS_THROTTLE)
        if (lt == null || rt == null) { lt?.let(extras::add); rt?.let(extras::add); lt = null; rt = null }
        val known = setOf(
            MotionEvent.AXIS_X, MotionEvent.AXIS_Y, MotionEvent.AXIS_RX, MotionEvent.AXIS_Z, MotionEvent.AXIS_RY,
            MotionEvent.AXIS_RZ, MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_BRAKE, MotionEvent.AXIS_RTRIGGER,
            MotionEvent.AXIS_GAS, MotionEvent.AXIS_THROTTLE, MotionEvent.AXIS_HAT_X, MotionEvent.AXIS_HAT_Y,
        )
        axesOfDev.filter { it !in known }.forEach(extras::add)
        val start = if (rsx != null) 4 else 2
        val axes = FloatArray(maxOf(4, start + extras.size))
        axes[0] = raw(MotionEvent.AXIS_X); axes[1] = raw(MotionEvent.AXIS_Y)
        if (rsx != null && rsy != null) { axes[2] = raw(rsx); axes[3] = raw(rsy) }
        extras.forEachIndexed { i, a -> axes[start + i] = raw(a) }

        val buttons = FloatArray(17)
        for ((b, i) in BUTTON_INDEX) if (b in live.pressed) buttons[i] = 1f
        if (lt != null && rt != null) { buttons[6] = raw(lt); buttons[7] = raw(rt) }
        return WebPad(axes, buttons)
    }

    private data class Src(val eixo: Boolean, val i: Int, val r: Int?, val digital: Boolean)
    private data class Spec(val l2: Src?, val r2: Src?, val rs: Pair<Int, Int>?)

    private fun fromFonte(f: Fonte) = Src(f.eixo, f.indice, f.repouso, f.digital)

    private fun spec(id: String, first: FloatArray?): Spec = when (id) {
        "z-rz-menos1" -> Spec(Src(true, 4, -1, false), Src(true, 5, -1, false), null)
        "z-rz-0a1" -> Spec(Src(true, 4, 0, false), Src(true, 5, 0, false), null)
        "rx-ry-gatilho" -> Spec(Src(true, 2, null, false), Src(true, 3, null, false), 4 to 5)
        "so-botao" -> Spec(Src(false, 6, null, true), Src(false, 7, null, true), null)
        "calibrado" -> Store.calib()?.let { runCatching { JSONObject(it) }.getOrNull() }?.let { c ->
            fun s(o: JSONObject?) = o?.let {
                if (it.optString("tipo") == "eixo") Src(true, it.optInt("indice"), if (it.isNull("repouso")) null else it.optInt("repouso"), false)
                else Src(false, it.optInt("indice"), null, false)
            }
            Spec(s(c.optJSONObject("l2")), s(c.optJSONObject("r2")), c.optJSONObject("direito")?.let { it.optInt("x") to it.optInt("y") })
        } ?: Spec(null, null, null)
        "auto" -> when {
            first != null && first.size >= 6 && first[4] < -0.9f && first[5] < -0.9f -> spec("z-rz-menos1", null)
            first != null && first.size >= 6 && first[2] < -0.9f && first[3] < -0.9f -> spec("rx-ry-gatilho", null)
            else -> Spec(null, null, null)
        }
        else -> MeusPerfis.get(id)?.let { Spec(fromFonte(it.l2), fromFonte(it.r2), it.direito) } ?: Spec(null, null, null)
    }

    /** Aplica o perfil [id] (igual ao script). [first]/[minSeen]: valores do 1º quadro e mínimos vistos. */
    fun apply(id: String, pad: WebPad, first: FloatArray?, minSeen: FloatArray?): PreviewResult {
        if (id == "desligado") return PreviewResult(pad.buttons[6], pad.buttons[7], pad.axes[2], pad.axes[3])
        return applySpec(spec(id, first), pad, minSeen)
    }

    /** Perfil ainda não salvo (editor). */
    fun applyCustom(p: com.boctv.gamepadfix.MeuPerfil, pad: WebPad, minSeen: FloatArray?): PreviewResult =
        applySpec(Spec(fromFonte(p.l2), fromFonte(p.r2), p.direito), pad, minSeen)

    fun describeCustom(p: com.boctv.gamepadfix.MeuPerfil): List<String> = describeSpec("meu", Spec(fromFonte(p.l2), fromFonte(p.r2), p.direito))

    private fun applySpec(sp: Spec, pad: WebPad, minSeen: FloatArray?): PreviewResult {
        fun src(s: Src?, fallback: Int): Float {
            val digital = pad.buttons[fallback]
            if (s == null) return digital
            if (s.eixo) {
                if (s.i >= pad.axes.size) return digital
                val v = pad.axes[s.i]
                val r = s.r ?: if ((minSeen?.getOrNull(s.i) ?: 0f) < -0.5f) -1 else 0
                var out = if (r == -1) (v + 1) / 2 else maxOf(0f, v)
                out = out.coerceIn(0f, 1f)
                if (out < 0.03f) out = 0f
                return maxOf(out, digital)
            }
            val v = pad.buttons.getOrElse(s.i) { 0f }
            return if (s.digital) (if (v >= 0.5f) 1f else 0f) else v
        }
        val rs = sp.rs
        return PreviewResult(
            src(sp.l2, 6), src(sp.r2, 7),
            rs?.let { pad.axes.getOrElse(it.first) { 0f } } ?: pad.axes[2],
            rs?.let { pad.axes.getOrElse(it.second) { 0f } } ?: pad.axes[3],
        )
    }

    /** Descrição curta de onde vem cada coisa no perfil (linguagem do WebView). */
    fun describe(id: String): List<String> = describeSpec(id, spec(id, null))

    private fun describeSpec(id: String, sp: Spec): List<String> {
        fun d(s: Src?, std: String) = when {
            id == "auto" && s == null -> "detectado sozinho"
            s == null -> std
            s.eixo -> "eixo ${s.i} " + when (s.r) { -1 -> "(de −1 a 1)"; 0 -> "(de 0 a 1)"; else -> "(faixa automática)" }
            s.digital -> "botão ${s.i} (liga/desliga)"
            else -> "botão ${s.i}"
        }
        return listOf(
            "Gatilho L2 ← " + d(sp.l2, "botão 6 (padrão)"),
            "Gatilho R2 ← " + d(sp.r2, "botão 7 (padrão)"),
            "Analógico direito ← " + (sp.rs?.let { "eixos ${it.first} e ${it.second}" } ?: "eixos 2 e 3 (padrão)"),
        )
    }
}
