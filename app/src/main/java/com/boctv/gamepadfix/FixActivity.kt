package com.boctv.gamepadfix

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** Escolha do perfil e entrega da correção para um app-alvo (Better xCloud ou TV Bro). */
class FixActivity : Activity() {

    companion object {
        const val EXTRA_ALVO = "alvo"

        fun intent(ctx: Context, alvo: String) = Intent(ctx, FixActivity::class.java).putExtra(EXTRA_ALVO, alvo)
    }

    private val profileButtons = mutableListOf<Pair<String, Button>>()
    private lateinit var info: TextView
    private lateinit var alvo: String
    private val tvbro get() = alvo == Store.TVBRO

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        alvo = Store.alvoValido(intent.getStringExtra(EXTRA_ALVO))
        val pad = Ui.dp(this, 28)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, Ui.dp(this@FixActivity, 20), pad, pad)
        }
        fun lp(top: Int = 8) = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = Ui.dp(this@FixActivity, top) }

        if (tvbro) {
            col.addView(Ui.title(this, "Corrigir L2/R2 no TV Bro"))
            col.addView(Ui.text(this,
                "1º passo, obrigatório: no TV Bro abra o menu do cursor e ative a NAVEGAÇÃO DIRETA. " +
                    "Sem ela o TV Bro usa o controle como cursor (mouse) e a página não recebe o gamepad. " +
                    "Para sair dela: VOLTAR no controle remoto ou segurar B no controle. " +
                    "Se a opção não existir, atualize o TV Bro.",
                16f, Ui.WARN))
        } else {
            col.addView(Ui.title(this, "Corrigir L2/R2 no Better xCloud"))
            col.addView(Ui.text(this,
                "Um script intercepta o controle dentro do Better xCloud e entrega L2/R2 no formato padrão.",
                16f, Ui.MUTED))
        }
        col.addView(Ui.text(this,
            "Perfil deste app (o Better xCloud e o TV Bro têm perfis separados). " +
                "Dá para trocar depois, já na página, segurando View + Menu por 1,5 s.",
            15f, Ui.MUTED), lp(8))

        col.addView(Ui.text(this, "Perfil inicial", 20f), lp(16))
        for (p in ScriptBuilder.PERFIS) {
            val b = Ui.button(this, "") {
                Store.setPerfil(alvo, p.id)
                refresh()
            }
            b.textSize = 17f
            profileButtons += p.id to b
            col.addView(b, lp(6))
        }

        col.addView(Ui.text(this, "Ações", 20f), lp(20))
        if (tvbro) {
            col.addView(Ui.button(this, "Testar no TV Bro SEM correção (o controle chega à página?)") {
                TvBro.open(this, TvBro.testUrl(remap = false))
            }, lp())
            col.addView(Ui.button(this, "Testar no TV Bro COM a correção") {
                TvBro.open(this, TvBro.testUrl(remap = true))
            }, lp())
            col.addView(Ui.button(this, "Copiar favorito (bookmarklet) para a área de transferência") {
                copy("Boc-tv favorito", ScriptBuilder.bookmarklet(this, alvo))
            }, lp())
        } else {
            col.addView(Ui.button(this, "Testar a correção aqui (WebView com o script)") {
                startActivity(Intent(this, WebGamepadActivity::class.java).putExtra(WebGamepadActivity.EXTRA_REMAP, true))
            }, lp())
            col.addView(Ui.button(this, "Copiar script para a área de transferência da TV") {
                copy("Boc-tv script", ScriptBuilder.build(this, alvo, true))
            }, lp())
        }

        info = Ui.text(this, "", 16f)
        col.addView(info, lp(16))

        setContentView(ScrollView(this).apply {
            setBackgroundColor(Ui.BG)
            addView(col)
        })
        refresh()
        profileButtons.firstOrNull { it.first == Store.perfil(alvo) }?.second?.requestFocus()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val atual = Store.perfil(alvo)
        val calib = Store.calib()
        for ((id, b) in profileButtons) {
            val p = ScriptBuilder.PERFIS.first { it.id == id }
            val mark = if (id == atual) "●" else "○"
            val extra = if (id == "calibrado") (if (calib == null) "  [sem calibração ainda]" else "  [calibração: $calib]") else ""
            b.text = "$mark  ${p.nome}\n     ${p.descricao}$extra"
        }
        val base = Report.reportUrl()
        info.text = if (tvbro) buildString {
            appendLine("Como usar no TV Bro:")
            appendLine("1. Ative a Navegação direta (veja acima) e use 'Testar SEM correção': o controle deve aparecer na página.")
            appendLine("2. 'Testar COM a correção': L2 e R2 devem dar OK.")
            appendLine("3. Nos sites de jogo: no celular (mesma Wi-Fi) abra  $base/favorito  e copie o favorito.")
            appendLine("4. Com o site aberto no TV Bro, selecione a barra de endereço, cole pelo teclado do app")
            appendLine("   Google TV do celular e confirme. Aparece \"Boc-tv\" no canto quando o controle for detectado.")
            appendLine("5. Salve esse endereço como favorito do TV Bro para reusar (é preciso rodar de novo a cada página).")
            appendLine()
            append("Há também um favorito curto em $base/favorito, mas ele só funciona com este app aberto em segundo plano.")
        } else buildString {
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

    private fun copy(label: String, text: String) {
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(this, "Copiado (${text.length} caracteres)", Toast.LENGTH_LONG).show()
    }
}
