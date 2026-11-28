package com.boctv.gamepadfix

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/** Abre páginas no TV Bro (pacote com.phlox.tvwebbrowser), com aviso da Navegação direta. */
object TvBro {
    const val PACKAGE = "com.phlox.tvwebbrowser"

    fun testUrl(remap: Boolean): String {
        val r = if (remap) "&remap=1&alvo=${Store.TVBRO}" else ""
        return "http://127.0.0.1:${App.port}/gamepad.html?src=tvbro$r"
    }

    /** Mostra a dica da Navegação direta e abre [url] no TV Bro (ou em outro navegador). */
    fun open(activity: Activity, url: String) {
        if (App.port < 0) {
            Toast.makeText(activity, "Servidor local não iniciou", Toast.LENGTH_LONG).show()
            return
        }
        AlertDialog.Builder(activity)
            .setTitle("Antes: Navegação direta")
            .setMessage(
                "No TV Bro, abra o menu do cursor e ative a Navegação direta. Sem ela o TV Bro usa o controle " +
                    "como cursor (mouse) e a página não recebe o gamepad.\n\n" +
                    "Depois aperte A (ou Start, ou OK) na página para iniciar o teste.\n" +
                    "Para sair da Navegação direta: VOLTAR no controle remoto ou segurar B."
            )
            .setPositiveButton("Abrir TV Bro") { _, _ -> launch(activity, url) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun launch(activity: Activity, url: String) {
        val uri = Uri.parse(url)
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage(PACKAGE))
        } catch (e: ActivityNotFoundException) {
            try {
                activity.startActivity(Intent(Intent.ACTION_VIEW, uri))
            } catch (e2: ActivityNotFoundException) {
                Toast.makeText(activity, "Abra no navegador: $url", Toast.LENGTH_LONG).show()
            }
        }
    }
}
