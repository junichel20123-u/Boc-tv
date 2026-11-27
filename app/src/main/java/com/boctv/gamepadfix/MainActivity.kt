package com.boctv.gamepadfix

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = Ui.dp(this, 32)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, Ui.dp(this@MainActivity, 24), pad, pad)
            setBackgroundColor(Ui.BG)
        }
        col.addView(Ui.title(this, "Boc-tv — diagnóstico do controle"))
        col.addView(Ui.text(this, "Diagnóstico (1–5) e correção de L2/R2 no Better xCloud (6).", 16f, Ui.MUTED))

        val menu = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun add(label: String, action: () -> Unit) {
            val b = Ui.button(this, label, action)
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.topMargin = Ui.dp(this, 8)
            menu.addView(b, lp)
        }
        add("1. Dispositivos de entrada (como a TV classifica o controle)") {
            startActivity(Intent(this, DevicesActivity::class.java))
        }
        add("2. Teste ao vivo — Android (KeyEvent / MotionEvent)") {
            startActivity(Intent(this, LiveTestActivity::class.java))
        }
        add("3. Teste no WebView — Gamepad API (mesmo motor do Better xCloud)") {
            startActivity(Intent(this, WebGamepadActivity::class.java))
        }
        add("4. Teste no TV Bro (abre a página de teste no navegador)") { openInTvBro() }
        add("5. Salvar relatório em Download") { saveReport() }
        add("6. Corrigir no Better xCloud (script de L2/R2)") {
            startActivity(Intent(this, XcloudActivity::class.java))
        }
        add("7. Apagar resultados dos testes") {
            Store.clear()
            Toast.makeText(this, "Resultados apagados", Toast.LENGTH_SHORT).show()
            refresh()
        }

        val lpMenu = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lpMenu.topMargin = Ui.dp(this, 12)
        col.addView(menu, lpMenu)

        status = Ui.text(this, "", 16f)
        val lpStatus = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lpStatus.topMargin = Ui.dp(this, 16)
        col.addView(status, lpStatus)

        setContentView(ScrollView(this).apply {
            setBackgroundColor(Ui.BG)
            addView(col)
        })
        menu.getChildAt(0).requestFocus()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val sb = StringBuilder()
        sb.appendLine("Relatório no celular (mesma rede Wi-Fi): ${Report.reportUrl()}")
        sb.appendLine()
        Report.conclusions().forEach { sb.appendLine(it) }
        status.text = sb.toString().trimEnd()
    }

    private fun testUrl(src: String) = "http://127.0.0.1:${App.port}/gamepad.html?src=$src"

    private fun openInTvBro() {
        if (App.port < 0) {
            Toast.makeText(this, "Servidor local não iniciou", Toast.LENGTH_LONG).show()
            return
        }
        val uri = Uri.parse(testUrl("tvbro"))
        val intent = Intent(Intent.ACTION_VIEW, uri).setPackage("com.phlox.tvwebbrowser")
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(testUrl("navegador"))))
            } catch (e2: ActivityNotFoundException) {
                Toast.makeText(this, "Abra no navegador: ${testUrl("navegador")}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun saveReport() {
        if (Build.VERSION.SDK_INT < 29 &&
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), 1)
            return
        }
        try {
            val path = Report.save(this)
            Toast.makeText(this, "Relatório salvo em $path", Toast.LENGTH_LONG).show()
        } catch (t: Throwable) {
            Toast.makeText(this, "Falha ao salvar: ${t.message}", Toast.LENGTH_LONG).show()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) saveReport()
        else Toast.makeText(this, "Sem permissão; use o relatório pelo celular (${Report.reportUrl()})", Toast.LENGTH_LONG).show()
    }
}
