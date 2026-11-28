package com.boctv.gamepadfix

import android.view.MotionEvent

/** Perfil sugerido pelo assistente, com explicação em linguagem simples. */
data class Suggestion(
    /** id do perfil (ScriptBuilder.PERFIS) ou null quando nenhum perfil resolve. */
    val profileId: String?,
    val headline: String,
    val reason: String,
    val l2Text: String,
    val r2Text: String,
)

/**
 * Traduz a análise do assistente (como o Android entrega L2/R2) no perfil do script:
 * - LTRIGGER/BRAKE e RTRIGGER/GAS → "padrao"
 * - Z/RZ: repouso em −1 → "z-rz-menos1"; em 0 → "z-rz-0a1"
 * - RX/RY → "rx-ry-gatilho"
 * - só tecla nos dois → "so-botao"
 * - misto → "auto"
 * - nada chegou / outra tecla → sem perfil (problema antes do app)
 */
object ProfileSuggester {
    private val Z_AXES = setOf(MotionEvent.AXIS_Z, MotionEvent.AXIS_RZ)
    private val RXRY = setOf(MotionEvent.AXIS_RX, MotionEvent.AXIS_RY)
    private val TRIGGERS = setOf(MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_BRAKE, MotionEvent.AXIS_RTRIGGER, MotionEvent.AXIS_GAS)

    private fun profileFor(axes: Map<Int, AxisStat>): String? {
        val z = axes.entries.firstOrNull { it.key in Z_AXES }
        return when {
            axes.keys.any { it in TRIGGERS } -> "padrao"
            z != null -> if (z.value.min < -0.5f) "z-rz-menos1" else "z-rz-0a1"
            axes.keys.any { it in RXRY } -> "rx-ry-gatilho"
            else -> null
        }
    }

    /** Descrição curta de um gatilho para a tela de resultado. */
    fun describe(code: String, axes: Map<Int, AxisStat>): String {
        val main = axes.entries.firstOrNull { it.key in TRIGGERS }
            ?: axes.entries.firstOrNull { it.key in Z_AXES }
            ?: axes.entries.firstOrNull()
        return when (code) {
            "EIXO_GATILHO", "EIXO_FORA_PADRAO" -> main?.let {
                val faixa = if (it.value.min < -0.5f) "de −1 a 1" else "de 0 a 1"
                "Analógico (eixo ${DeviceInfo.axisName(it.key)}, $faixa)"
            } ?: "Analógico"
            "SO_TECLA" -> "Só liga/desliga (botão)"
            "TECLA_ERRADA" -> "Chegou como outro botão"
            "PONTEIRO" -> "Chegou como mouse"
            else -> "Não chegou nada"
        }
    }

    fun suggest(a: TriggerAnalysis): Suggestion {
        val l2Text = describe(a.l2code, a.l2Axes)
        val r2Text = describe(a.r2code, a.r2Axes)
        fun s(id: String?, headline: String, reason: String) = Suggestion(id, headline, reason, l2Text, r2Text)
        val axisCodes = setOf("EIXO_GATILHO", "EIXO_FORA_PADRAO")
        return when {
            a.l2code == "EIXO_GATILHO" && a.r2code == "EIXO_GATILHO" -> s(
                "padrao", "Seu controle já envia L2/R2 do jeito certo",
                "O perfil Padrão só garante o formato que o Better xCloud espera.",
            )
            a.l2code == "EIXO_FORA_PADRAO" || a.r2code == "EIXO_FORA_PADRAO" -> {
                val pl = if (a.l2code in axisCodes) profileFor(a.l2Axes) else null
                val pr = if (a.r2code in axisCodes) profileFor(a.r2Axes) else null
                val id = when {
                    pl == null && pr == null -> "auto"
                    pl == null || pl == "padrao" -> pr ?: "auto"
                    pr == null || pr == "padrao" -> pl
                    pl == pr -> pl
                    else -> "auto"
                }
                s(id, "Encontramos o problema", "L2/R2 chegam por um eixo fora do padrão. O perfil converte esse eixo em gatilho.")
            }
            a.l2code == "SO_TECLA" && a.r2code == "SO_TECLA" -> s(
                "so-botao", "Seus gatilhos funcionam como botão",
                "Eles só ligam e desligam. O perfil Só botão deixa isso estável no jogo.",
            )
            a.l2code in axisCodes + "SO_TECLA" && a.r2code in axisCodes + "SO_TECLA" -> s(
                "auto", "Encontramos um jeito", "Os gatilhos chegam de formas diferentes. O perfil Automático cuida dos dois.",
            )
            a.l2code == "TECLA_ERRADA" || a.r2code == "TECLA_ERRADA" -> s(
                null, "O gatilho chegou como outro botão",
                "Isso acontece antes do app. Tente o outro modo de conexão do controle (dongle 2.4G ou Bluetooth) e refaça.",
            )
            else -> s(
                null, "O controle não enviou o gatilho",
                "Nenhum perfil resolve isso. Tente o outro modo de conexão do controle (dongle 2.4G ou Bluetooth) e refaça.",
            )
        }
    }
}
