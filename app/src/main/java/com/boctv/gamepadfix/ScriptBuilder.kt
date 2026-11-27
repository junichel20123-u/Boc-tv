package com.boctv.gamepadfix

import android.content.Context
import org.json.JSONObject

/** Monta o script de correção (assets/boctv-remap.js) com o perfil e a calibração atuais. */
object ScriptBuilder {

    data class Perfil(val id: String, val nome: String, val descricao: String)

    val PERFIS = listOf(
        Perfil("auto", "Automático (recomendado)",
            "Detecta sozinho: Z/RZ com repouso −1 em axes[4]/[5], ou RX/RY usados como gatilho. Se o controle já for padrão, só força mapping 'standard'."),
        Perfil("padrao", "Padrão — LTRIGGER/RTRIGGER ou BRAKE/GAS",
            "O Android já entrega os gatilhos certos; só força mapping 'standard' para o xCloud."),
        Perfil("z-rz-menos1", "Z/RZ como gatilho (repouso −1)",
            "L2/R2 = axes[4]/[5] do WebView, convertidos de −1..1 para 0..1."),
        Perfil("z-rz-0a1", "Z/RZ como gatilho (0 a 1)",
            "L2/R2 = axes[4]/[5] do WebView, já em 0..1."),
        Perfil("rx-ry-gatilho", "RX/RY como gatilho",
            "L2/R2 = axes[2]/[3]; o analógico direito real vem de axes[4]/[5]."),
        Perfil("so-botao", "Só botão (digital)",
            "L2/R2 viram 0 ou 1 a partir de buttons[6]/[7]. Para gatilho que oscila ou só funciona como botão."),
        Perfil("calibrado", "Calibrado neste app",
            "Usa os índices medidos no 'Teste no WebView' (tela 3). Rode o teste antes."),
        Perfil("desligado", "Desligado",
            "Não altera nada (para comparar)."),
    )

    fun nome(id: String) = PERFIS.firstOrNull { it.id == id }?.nome ?: id

    private const val HEADER = """// ==UserScript==
// @name         Boc-tv — correção L2/R2 (Better xCloud)
// @namespace    boctv
// @version      0.2
// @description  Corrige gatilhos L2/R2 de controles não reconhecidos pelo WebView/Chromium.
// @match        https://www.xbox.com/*
// @match        https://play.xbox.com/*
// @run-at       document-start
// @grant        none
// ==/UserScript==
"""

    fun config(): String = JSONObject().apply {
        put("perfil", Store.perfil)
        put("calib", Store.calib()?.let { runCatching { JSONObject(it) }.getOrNull() } ?: JSONObject.NULL)
    }.toString()

    fun build(ctx: Context, userscriptHeader: Boolean): String {
        val src = ctx.assets.open("boctv-remap.js").use { it.readBytes().toString(Charsets.UTF_8) }
        val cfg = config()
        val withCfg = Regex("""/\*BOCTV_CONFIG\*/[\s\S]*?/\*FIM\*/""")
            .replaceFirst(src, Regex.escapeReplacement("/*BOCTV_CONFIG*/$cfg/*FIM*/"))
        return if (userscriptHeader) HEADER + withCfg else withCfg
    }
}
