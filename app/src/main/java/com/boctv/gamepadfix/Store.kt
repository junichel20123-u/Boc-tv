package com.boctv.gamepadfix

import android.content.Context
import android.content.SharedPreferences
import java.io.File

/**
 * Resultados dos testes, persistidos em arquivos internos para sobreviver
 * entre execuções (ex.: testar no dongle, trocar para Bluetooth, testar de novo).
 *
 * - resultados.txt: blocos de texto legíveis que vão direto para o relatório.
 * - resumo.tsv: uma linha por teste com campos fixos, usada nas conclusões.
 *     LIVE  <dispositivo>  <codL2>  <detalheL2>  <codR2>  <detalheR2>  <analógicoDireito>
 *     WEB   <origem>       <id>     <codL2>  <detalheL2>  <codR2>  <detalheR2>
 */
object Store {
    private lateinit var dir: File
    private lateinit var prefs: SharedPreferences

    fun init(ctx: Context) {
        dir = ctx.filesDir
        prefs = ctx.getSharedPreferences("boctv", Context.MODE_PRIVATE)
    }

    /** Apps-alvo da correção; cada um tem o seu perfil. */
    const val XCLOUD = "xcloud"
    const val TVBRO = "tvbro"

    fun alvoValido(a: String?) = if (a == TVBRO) TVBRO else XCLOUD

    /** Perfil inicial embutido no script do app-alvo (a chave antiga "perfil" era do Better xCloud). */
    fun perfil(alvo: String): String {
        val a = alvoValido(alvo)
        val legacy = if (a == XCLOUD) prefs.getString("perfil", null) else null
        return prefs.getString("perfil.$a", null) ?: legacy ?: "auto"
    }

    fun setPerfil(alvo: String, id: String) =
        prefs.edit().putString("perfil.${alvoValido(alvo)}", id).apply()

    /** Pacotes Android de cada app-alvo (os "apps registrados" do mini launcher). */
    fun packagesOf(alvo: String): List<String> = when (alvoValido(alvo)) {
        TVBRO -> listOf("com.phlox.tvwebbrowser", "com.phlox.tvwebbrowser.foss", "com.phlox.tvwebbrowser.gecko")
        else -> listOf("com.redphx.betterxc")
    }

    fun alvoDoPacote(pkg: String?): String? =
        listOf(XCLOUD, TVBRO).firstOrNull { pkg != null && pkg in packagesOf(it) }

    /** Correção ligada no app (Original = desligada). Muda o perfil inicial do script gerado. */
    fun correcaoLigada(alvo: String) = prefs.getBoolean("ligada.${alvoValido(alvo)}", true)
    fun setCorrecaoLigada(alvo: String, on: Boolean) =
        prefs.edit().putBoolean("ligada.${alvoValido(alvo)}", on).apply()

    /** Combinação que abre o mini launcher dentro do jogo (vai para o script como CONFIG.combo). */
    val COMBOS = listOf("view-menu" to "View + Menu", "l3-r3" to "L3 + R3", "lb-rb" to "LB + RB")

    var painelCombo: String
        get() = prefs.getString("painel.combo", "view-menu")?.takeIf { c -> COMBOS.any { it.first == c } } ?: "view-menu"
        set(v) = prefs.edit().putString("painel.combo", v).apply()

    fun painelComboNome() = COMBOS.first { it.first == painelCombo }.second

    /**
     * Layout dos botões A/B/X/Y. "xbox" (padrão) = como o Android entrega;
     * "nintendo" = controle em modo Switch: troca A↔B e X↔Y para as posições do Xbox.
     * Vale para o controle todo: no Testar controle e nos scripts (CONFIG.layout).
     */
    val LAYOUTS = listOf("xbox" to "Xbox (padrão)", "nintendo" to "Nintendo → Xbox")

    var layout: String
        get() = prefs.getString("layout", "xbox")?.takeIf { l -> LAYOUTS.any { it.first == l } } ?: "xbox"
        set(v) = prefs.edit().putString("layout", v).apply()

    fun layoutNome() = LAYOUTS.first { it.first == layout }.second

    /** Nome do botão que cada pá traseira envia (identificado no Testar controle), ou null. */
    var paddleLeft: String?
        get() = prefs.getString("pa.esquerda", null)
        set(v) = prefs.edit().putString("pa.esquerda", v).apply()
    var paddleRight: String?
        get() = prefs.getString("pa.direita", null)
        set(v) = prefs.edit().putString("pa.direita", v).apply()

    private val calibFile get() = File(dir, "calibracao.json")

    /** Última calibração medida no teste do WebView (JSON), ou null. */
    @Synchronized
    fun calib(): String? = if (calibFile.exists()) calibFile.readText().ifBlank { null } else null

    @Synchronized
    fun saveCalib(json: String) = calibFile.writeText(json)

    private val blocksFile get() = File(dir, "resultados.txt")
    private val summaryFile get() = File(dir, "resumo.tsv")

    @Synchronized
    fun addBlock(text: String) = blocksFile.appendText(text.trimEnd() + "\n\n")

    @Synchronized
    fun addSummary(vararg fields: String) = summaryFile.appendText(
        fields.joinToString("\t") { it.replace('\t', ' ').replace('\n', ' ') } + "\n"
    )

    @Synchronized
    fun blocks(): String = if (blocksFile.exists()) blocksFile.readText() else ""

    @Synchronized
    fun summaries(): List<List<String>> =
        if (summaryFile.exists()) summaryFile.readLines().filter { it.isNotBlank() }.map { it.split("\t") }
        else emptyList()

    @Synchronized
    fun clear() {
        blocksFile.delete()
        summaryFile.delete()
        calibFile.delete()
    }
}
