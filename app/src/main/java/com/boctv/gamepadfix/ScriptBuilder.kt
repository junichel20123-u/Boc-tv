package com.boctv.gamepadfix

import android.content.Context
import android.net.Uri
import org.json.JSONObject

/** Monta o script de correção (assets/boctv-remap.js) com o perfil do app-alvo e a calibração. */
object ScriptBuilder {

    data class Perfil(val id: String, val nome: String, val descricao: String)

    val PERFIS = listOf(
        Perfil("auto", "Automático (recomendado)",
            "Detecta sozinho: Z/RZ com repouso −1 em axes[4]/[5], ou RX/RY usados como gatilho. Se o controle já for padrão, só força mapping 'standard'."),
        Perfil("padrao", "Padrão — LTRIGGER/RTRIGGER ou BRAKE/GAS",
            "O Android já entrega os gatilhos certos; só força mapping 'standard'."),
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

    fun nome(id: String) = PERFIS.firstOrNull { it.id == id }?.nome ?: MeusPerfis.get(id)?.nome ?: id

    /** Perfis que podem ser escolhidos num app: prontos (sem "desligado") + os do usuário. */
    fun escolhiveis(): List<String> =
        PERFIS.map { it.id }.filter { it != "desligado" }.let { base ->
            val i = base.indexOf("calibrado")
            base.take(i) + MeusPerfis.list().map { it.id } + base.drop(i)
        }

    private const val HEADER = """// ==UserScript==
// @name         Boc-tv — correção L2/R2 (Better xCloud)
// @namespace    boctv
// @version      0.7
// @description  Corrige gatilhos L2/R2 de controles não reconhecidos pelo WebView/Chromium.
// @match        https://www.xbox.com/*
// @match        https://play.xbox.com/*
// @run-at       document-start
// @grant        none
// ==/UserScript==
"""

    fun config(alvo: String): String = JSONObject().apply {
        put("perfil", if (Store.correcaoLigada(alvo)) Store.perfil(alvo) else "desligado")
        put("calib", Store.calib()?.let { runCatching { JSONObject(it) }.getOrNull() } ?: JSONObject.NULL)
        put("meus", MeusPerfis.scriptJson())
        put("combo", Store.painelCombo)
        put("layout", Store.layout)
        put("app", if (Store.alvoValido(alvo) == Store.TVBRO) "TV Bro" else "Better xCloud")
    }.toString()

    fun build(ctx: Context, alvo: String, userscriptHeader: Boolean): String {
        val src = ctx.assets.open("boctv-remap.js").use { it.readBytes().toString(Charsets.UTF_8) }
        val cfg = config(alvo)
        val withCfg = Regex("""/\*BOCTV_CONFIG\*/[\s\S]*?/\*FIM\*/""")
            .replaceFirst(src, Regex.escapeReplacement("/*BOCTV_CONFIG*/$cfg/*FIM*/"))
        return if (userscriptHeader) HEADER + withCfg else withCfg
    }

    /** Remove o comentário de abertura e as linhas só de comentário (deixa o favorito menor). */
    fun compact(code: String): String = code
        .replaceFirst(Regex("""^\s*/\*[\s\S]*?\*/"""), "")
        .lines()
        .filter { val t = it.trim(); t.isNotEmpty() && !t.startsWith("//") }
        .joinToString("\n") { it.trim() }

    /**
     * Favorito (bookmarklet) com o script completo. Uri.encode mantém o mesmo conjunto seguro do
     * encodeURIComponent; o "void 0" no fim impede o navegador de trocar a página pelo resultado.
     */
    fun bookmarklet(ctx: Context, alvo: String): String =
        "javascript:" + Uri.encode(compact(build(ctx, alvo, false))) + "void%200"

    /** Favorito curto: carrega o script do Boc-tv (o app precisa estar aberto na TV). */
    fun loaderBookmarklet(port: Int, alvo: String): String =
        "javascript:void(function(){var s=document.createElement('script');" +
            "s.src='http://127.0.0.1:$port/remap.js?alvo=$alvo&t='+Date.now();" +
            "(document.head||document.documentElement).appendChild(s)}())"
}
