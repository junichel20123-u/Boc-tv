package com.boctv.gamepadfix

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** Escolha do perfil e entrega do script de correção para o Better xCloud. */
class XcloudActivity : Activity() {

    private val profileButtons = mutableListOf<Pair<String, Button>>()
    private lateinit var info: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = Ui.dp(this, 28)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, Ui.dp(this@XcloudActivity, 20), pad, pad)
        }
        col.addView(Ui.title(this, "Corrigir L2/R2 no Better xCloud"))
        col.addView(Ui.text(this,
            "Um script intercepta o controle dentro do Better xCloud e entrega L2/R2 no formato padrão. " +
                "Escolha o perfil inicial (dá para trocar depois no jogo segurando View + Menu por 1,5 s).",
            16f, Ui.MUTED))

        fun lp(top: Int = 8) = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = Ui.dp(this@XcloudActivity, top) }

        col.addView(Ui.text(this, "Perfil inicial", 20f), lp(16))
        for (p in ScriptBuilder.PERFIS) {
            val b = Ui.button(this, "", {
                Store.perfil = p.id
                refresh()
            })
            b.textSize = 17f
            profileButtons += p.id to b
            col.addView(b, lp(6))
        }

        col.addView(Ui.text(this, "Ações", 20f), lp(20))
        col.addView(Ui.button(this, "Testar a correção aqui (WebView com o script)") {
            startActivity(Intent(this, WebGamepadActivity::class.java).putExtra(WebGamepadActivity.EXTRA_REMAP, true))
        }, lp())
        col.addView(Ui.button(this, "Copiar script para a área de transferência da TV") { copyScript() }, lp())

        info = Ui.text(this, "", 16f)
        col.addView(info, lp(16))

        setContentView(ScrollView(this).apply {
            setBackgroundColor(Ui.BG)
            addView(col)
        })
        refresh()
        profileButtons.firstOrNull { it.first == Store.perfil }?.second?.requestFocus()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val atual = Store.perfil
        val calib = Store.calib()
        for ((id, b) in profileButtons) {
            val p = ScriptBuilder.PERFIS.first { it.id == id }
            val mark = if (id == atual) "●" else "○"
            val extra = if (id == "calibrado") (if (calib == null) "  [sem calibração ainda]" else "  [calibração: $calib]") else ""
            b.text = "$mark  ${p.nome}\n     ${p.descricao}$extra"
        }
        val base = Report.reportUrl()
        info.text = buildString {
            appendLine("Como colocar no Better xCloud:")
            appendLine("1. Teste aqui primeiro: em 'Testar a correção aqui', L2 e R2 devem dar OK.")
            appendLine("2. No celular (mesma Wi-Fi), abra  $base/script  e toque em Copiar script.")
            appendLine("3. No Better xCloud: Configurações → Custom userscript → selecione o campo de texto.")
            appendLine("4. No app Google TV do celular, abra o teclado do controle remoto e cole.")
            appendLine("   (Ou use 'Copiar script' acima e cole pelo menu do campo de texto, se a TV oferecer.)")
            appendLine("5. Salve e reinicie o Better xCloud. Ao detectar o controle aparece \"Boc-tv\" no canto.")
            appendLine()
            appendLine("Trocar de perfil depois de colado: o script novo só muda o perfil inicial; dentro do jogo")
            appendLine("segure View + Menu 1,5 s → LB/RB escolhem → A confirma (fica salvo).")
            append("Arquivo para Tampermonkey/Kiwi: $base/boctv-remap.user.js")
        }
    }

    private fun copyScript() {
        val script = ScriptBuilder.build(this, true)
        getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText("Boc-tv script", script))
        Toast.makeText(this, "Script copiado (${script.length} caracteres)", Toast.LENGTH_LONG).show()
    }
}
