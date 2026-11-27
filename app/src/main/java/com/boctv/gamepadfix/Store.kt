package com.boctv.gamepadfix

import android.content.Context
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

    fun init(ctx: Context) {
        dir = ctx.filesDir
    }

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
    }
}
