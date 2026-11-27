package com.boctv.gamepadfix

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.WebView
import java.io.File
import java.io.IOException
import java.net.Inet4Address
import java.net.NetworkInterface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Report {

    fun now(): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())

    fun webViewVersion(): String = try {
        WebView.getCurrentWebViewPackage()?.let { "${it.packageName} ${it.versionName}" } ?: "desconhecido"
    } catch (t: Throwable) {
        "erro: ${t.message}"
    }

    fun lanAddress(): String? = try {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }
            ?.hostAddress
    } catch (t: Throwable) {
        null
    }

    fun reportUrl(): String {
        val port = App.port
        if (port < 0) return "servidor local não iniciou"
        return "http://${lanAddress() ?: "IP-da-TV"}:$port"
    }

    /** Conclusões automáticas a partir dos dispositivos atuais e dos testes salvos. */
    fun conclusions(): List<String> {
        val out = DeviceInfo.alerts().toMutableList()
        val sums = Store.summaries()
        val live = sums.filter { it.size >= 7 && it[0] == "LIVE" }
        val web = sums.filter { it.size >= 7 && it[0] == "WEB" }

        // Último teste nativo por dispositivo
        for ((dev, rows) in live.groupBy { it[1] }) {
            val r = rows.last()
            out += "Android — $dev: L2 = ${r[3]} | R2 = ${r[5]} | analógico direito = ${r[6]}"
        }
        for ((src, rows) in web.groupBy { it[1] }) {
            val r = rows.last()
            out += "${srcName(src)} — ${r[2]}: L2 = ${r[4]} | R2 = ${r[6]}"
        }

        web.lastOrNull { it[1].startsWith("tvbro") }?.let { r ->
            if (r[2] == "(nenhum gamepad)") out += "⚠ O TV Bro não repassou o controle para a página. " +
                "Ative a Navegação direta no menu do cursor do TV Bro e repita o teste."
        }

        val lastLive = live.lastOrNull()
        val lastWeb = web.lastOrNull { it[1] == "webview" }
        if (lastLive != null && lastWeb != null) {
            val liveOk = lastLive[2] == "EIXO_GATILHO" && lastLive[4] == "EIXO_GATILHO"
            val liveDigital = lastLive[2] == "SO_TECLA" && lastLive[4] == "SO_TECLA"
            val webOk = lastWeb[3] == "OK" && lastWeb[5] == "OK"
            out += when {
                liveOk && webOk ->
                    "→ VEREDITO: nesta conexão o Android e o WebView entregam L2/R2 corretos (botões 6/7). " +
                        "Se o Better xCloud ainda falha, o problema está na configuração do próprio Better xCloud."
                (liveOk || liveDigital) && !webOk ->
                    "→ VEREDITO: a TV entrega L2/R2 ao Android, mas o WebView (Chromium) os mapeia errado. " +
                        "Hipótese do firmware DESCARTADA para esta conexão. Correção viável sem root: " +
                        "script que remapeia navigator.getGamepads() no Better xCloud."
                !liveOk && !liveDigital && !webOk ->
                    "→ VEREDITO: o problema já começa no Android (L2/R2 chegam por eixo fora do padrão ou não chegam). " +
                        "Hipótese de classificação errada CONFIRMADA para esta conexão. Teste outro modo/conexão do controle."
                else ->
                    "→ VEREDITO: Android fora do padrão, mas o WebView compensa e entrega L2/R2 certos."
            }
        } else {
            out += "→ Para o veredito, rode o 'Teste ao vivo (Android)' e o 'Teste no WebView' com o controle na mesma conexão."
        }
        return out
    }

    private fun srcName(src: String) = when (src) {
        "webview" -> "WebView (motor do Better xCloud)"
        "tvbro" -> "TV Bro"
        "webview-corrigido" -> "WebView COM a correção do Boc-tv"
        "tvbro-corrigido" -> "TV Bro COM a correção do Boc-tv"
        else -> "Navegador ($src)"
    }

    fun build(): String = buildString {
        appendLine("=== Boc-tv — diagnóstico de controle ===")
        appendLine("Gerado em: ${now()}")
        appendLine("TV: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE}) | Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("Build: ${Build.FINGERPRINT}")
        appendLine("WebView: ${webViewVersion()}")
        appendLine("App: ${BuildConfigInfo.version}")
        appendLine("Perfis: Better xCloud = ${Store.perfil(Store.XCLOUD)} | TV Bro = ${Store.perfil(Store.TVBRO)} | calibração = ${Store.calib() ?: "nenhuma"}")
        appendLine()
        appendLine("--- CONCLUSÕES ---")
        conclusions().forEach { appendLine(it) }
        appendLine()
        appendLine("--- DISPOSITIVOS CONECTADOS AGORA ---")
        append(DeviceInfo.describeAll())
        appendLine("--- TESTES REGISTRADOS (mais antigo primeiro) ---")
        val b = Store.blocks()
        append(if (b.isBlank()) "(nenhum teste ainda)\n" else b)
    }

    /** Salva em Download/ e devolve o caminho legível. Também guarda cópia na pasta do app. */
    fun save(ctx: Context): String {
        val name = "boctv-diagnostico-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date()) + ".txt"
        val bytes = build().toByteArray(Charsets.UTF_8)
        ctx.getExternalFilesDir(null)?.let { File(it, name).writeBytes(bytes) }
        return if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("MediaStore recusou o arquivo")
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: throw IOException("não abriu o arquivo")
            "Download/$name"
        } else {
            @Suppress("DEPRECATION")
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            dir.mkdirs()
            val f = File(dir, name)
            f.writeBytes(bytes)
            f.absolutePath
        }
    }
}

object BuildConfigInfo {
    var version = "?"
}
