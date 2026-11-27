package com.boctv.gamepadfix

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import kotlin.concurrent.thread

/**
 * Servidor HTTP mínimo (sem dependências) na rede local:
 *   GET  /               relatório em HTML (abrir no celular e copiar)
 *   GET  /relatorio.txt  relatório em texto puro
 *   GET  /gamepad.html   página de teste da Gamepad API (WebView do app e TV Bro)
 *   GET  /remap.js       script de correção (perfil atual), usado no teste com ?remap=1
 *   GET  /boctv-remap.user.js  o mesmo script com cabeçalho de userscript
 *   GET  /script         página para copiar o script do Better xCloud no celular
 *   GET  /favorito       página para copiar o favorito (bookmarklet) do TV Bro no celular
 *   POST /result?src=X   resultado enviado pela página de teste
 */
object ReportServer {
    private const val TAG = "BocTvServer"
    private lateinit var appCtx: Context

    /** Abre a porta (8080 ou a próxima livre) e devolve o número, ou -1. */
    fun start(ctx: Context): Int {
        appCtx = ctx.applicationContext
        for (port in 8080..8090) {
            val server = try {
                ServerSocket(port)
            } catch (t: Throwable) {
                continue
            }
            thread(name = "boctv-http", isDaemon = true) {
                while (true) {
                    val s = try {
                        server.accept()
                    } catch (t: Throwable) {
                        Log.w(TAG, "accept falhou", t); break
                    }
                    thread(isDaemon = true) { handle(s) }
                }
            }
            return port
        }
        return -1
    }

    private fun handle(s: Socket) {
        try {
            s.use { sock ->
                sock.soTimeout = 15000
                val input = sock.getInputStream()
                val requestLine = readLine(input) ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) return
                val method = parts[0]
                val target = parts[1]
                var length = 0
                while (true) {
                    val h = readLine(input) ?: break
                    if (h.isEmpty()) break
                    val idx = h.indexOf(':')
                    if (idx > 0 && h.substring(0, idx).trim().equals("content-length", true)) {
                        length = h.substring(idx + 1).trim().toIntOrNull() ?: 0
                    }
                }
                val body = ByteArray(length.coerceIn(0, 1_000_000))
                var read = 0
                while (read < body.size) {
                    val n = input.read(body, read, body.size - read)
                    if (n < 0) break
                    read += n
                }
                route(method, target, String(body, 0, read, Charsets.UTF_8), sock.getOutputStream())
            }
        } catch (t: Throwable) {
            Log.w(TAG, "erro na conexão", t)
        }
    }

    private fun route(method: String, target: String, body: String, out: OutputStream) {
        val path = target.substringBefore('?')
        val query = parseQuery(target.substringAfter('?', ""))
        when {
            method == "OPTIONS" -> respond(out, 204, "text/plain", ByteArray(0))
            method == "GET" && (path == "/" || path == "/index.html") ->
                respond(out, 200, "text/html; charset=utf-8", indexHtml().toByteArray())
            method == "GET" && path == "/relatorio.txt" ->
                respond(out, 200, "text/plain; charset=utf-8", Report.build().toByteArray())
            method == "GET" && path == "/gamepad.html" ->
                respond(out, 200, "text/html; charset=utf-8", appCtx.assets.open("gamepad.html").use { it.readBytes() })
            method == "GET" && path == "/remap.js" ->
                respond(out, 200, "application/javascript; charset=utf-8", ScriptBuilder.build(appCtx, Store.alvoValido(query["alvo"]), false).toByteArray())
            method == "GET" && path == "/boctv-remap.user.js" ->
                respond(out, 200, "application/javascript; charset=utf-8", ScriptBuilder.build(appCtx, Store.XCLOUD, true).toByteArray())
            method == "GET" && path == "/script" ->
                respond(out, 200, "text/html; charset=utf-8", scriptHtml().toByteArray())
            method == "GET" && path == "/favorito" ->
                respond(out, 200, "text/html; charset=utf-8", favoritoHtml().toByteArray())
            method == "POST" && path == "/result" -> {
                val ok = storeWebResult(query["src"] ?: "navegador", body)
                respond(out, if (ok) 200 else 400, "text/plain; charset=utf-8", (if (ok) "ok" else "erro").toByteArray())
            }
            else -> respond(out, 404, "text/plain", "404".toByteArray())
        }
    }

    /** Guarda o resultado da página de teste (formato definido em assets/gamepad.html). */
    fun storeWebResult(src: String, json: String): Boolean = try {
        val o = JSONObject(json)
        val cleanSrc = src.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.take(24).ifEmpty { "navegador" }
        Store.addBlock(o.getString("block"))
        if (cleanSrc == "webview") o.optJSONObject("calib")?.let { Store.saveCalib(it.toString()) }
        Store.addSummary(
            "WEB", cleanSrc, o.optString("id", "?"),
            o.optString("l2code", "?"), o.optString("l2", "?"),
            o.optString("r2code", "?"), o.optString("r2", "?"),
        )
        true
    } catch (t: Throwable) {
        Log.w(TAG, "resultado inválido", t)
        false
    }

    private fun indexHtml(): String {
        val report = Report.build()
            .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        return """<!doctype html><html lang="pt-BR"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Boc-tv relatório</title>
<style>body{background:#101826;color:#e8eef4;font-family:sans-serif;margin:16px}
pre{white-space:pre-wrap;word-break:break-word;background:#1c2635;padding:12px;border-radius:8px;font-size:13px}
a,button{color:#fff;background:#2e7dd7;border:0;border-radius:8px;padding:10px 14px;margin:4px 4px 12px 0;display:inline-block;text-decoration:none;font-size:15px}</style>
</head><body><h2>Boc-tv — relatório de diagnóstico</h2>
<button onclick="navigator.clipboard.writeText(document.getElementById('r').innerText).then(()=>this.textContent='Copiado ✔',()=>this.textContent='Selecione e copie manualmente')">Copiar relatório</button>
<a href="/relatorio.txt">Abrir como .txt</a> <a href="/">Atualizar</a>
<pre id="r">$report</pre></body></html>"""
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun scriptHtml(): String {
        val script = esc(ScriptBuilder.build(appCtx, Store.XCLOUD, true))
        return """<!doctype html><html lang="pt-BR"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Boc-tv script</title>
<style>body{background:#101826;color:#e8eef4;font-family:sans-serif;margin:16px}
textarea{width:100%;height:50vh;background:#1c2635;color:#e8eef4;border:0;border-radius:8px;padding:8px;font:12px monospace}
button,a{color:#fff;background:#2e7dd7;border:0;border-radius:8px;padding:10px 14px;margin:4px 4px 12px 0;display:inline-block;text-decoration:none;font-size:15px}
li{margin:4px 0}</style></head><body>
<h2>Script de correção L2/R2 — perfil inicial: ${esc(ScriptBuilder.nome(Store.perfil(Store.XCLOUD)))}</h2>
<ol><li>Toque em <b>Copiar script</b>.</li>
<li>Na TV, abra o Better xCloud → Configurações → <b>Custom userscript</b> e selecione o campo de texto.</li>
<li>No app <b>Google TV</b> do celular (controle remoto), toque no ícone de teclado e cole o texto.</li>
<li>Salve e reinicie o Better xCloud. Ao detectar o controle aparece "Boc-tv" no canto da tela.</li>
<li>Dentro do jogo: segure <b>View + Menu</b> por 1,5 s para trocar de perfil.</li></ol>
<button onclick="var t=document.getElementById('s');t.select();(navigator.clipboard?navigator.clipboard.writeText(t.value):Promise.reject()).then(()=>this.textContent='Copiado ✔',()=>{document.execCommand('copy');this.textContent='Copiado (se não, copie manualmente)'})">Copiar script</button>
<a href="/boctv-remap.user.js">Abrir .user.js</a> <a href="/">Relatório</a>
<textarea id="s" readonly>$script</textarea></body></html>"""
    }

    private fun favoritoHtml(): String {
        val full = esc(ScriptBuilder.bookmarklet(appCtx, Store.TVBRO))
        val short = esc(ScriptBuilder.loaderBookmarklet(App.port, Store.TVBRO))
        return """<!doctype html><html lang="pt-BR"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Boc-tv favorito</title>
<style>body{background:#101826;color:#e8eef4;font-family:sans-serif;margin:16px}
textarea{width:100%;height:22vh;background:#1c2635;color:#e8eef4;border:0;border-radius:8px;padding:8px;font:12px monospace}
button,a{color:#fff;background:#2e7dd7;border:0;border-radius:8px;padding:10px 14px;margin:4px 4px 12px 0;display:inline-block;text-decoration:none;font-size:15px}
li{margin:4px 0}</style>
<script>function cp(id,b){var t=document.getElementById(id);t.select();(navigator.clipboard?navigator.clipboard.writeText(t.value):Promise.reject()).then(function(){b.textContent='Copiado ✔'},function(){document.execCommand('copy');b.textContent='Copiado (se não, copie manualmente)'})}</script>
</head><body>
<h2>Favorito do TV Bro — perfil inicial: ${esc(ScriptBuilder.nome(Store.perfil(Store.TVBRO)))}</h2>
<ol><li>No TV Bro, ative a <b>Navegação direta</b> (menu do cursor). Sem ela a página não recebe o controle.</li>
<li>Abra o site do jogo no TV Bro.</li>
<li>Copie o favorito abaixo, selecione a barra de endereço do TV Bro e cole pelo teclado do app <b>Google TV</b> do celular. Confirme.</li>
<li>Aparece "Boc-tv" no canto quando o controle é detectado. Segure <b>View + Menu</b> 1,5 s para trocar de perfil.</li>
<li>Salve como favorito do TV Bro para reusar. É preciso rodar de novo a cada página carregada.</li></ol>
<h3>Favorito completo (funciona sozinho)</h3>
<button onclick="cp('f',this)">Copiar favorito completo</button>
<textarea id="f" readonly>$full</textarea>
<h3>Favorito curto (só com o app Boc-tv aberto na TV)</h3>
<button onclick="cp('c',this)">Copiar favorito curto</button>
<textarea id="c" readonly>$short</textarea>
<p><a href="/">Relatório</a> <a href="/script">Script do Better xCloud</a></p></body></html>"""
    }

    private fun parseQuery(q: String): Map<String, String> =
        q.split('&').filter { it.contains('=') }.associate {
            URLDecoder.decode(it.substringBefore('='), "UTF-8") to URLDecoder.decode(it.substringAfter('='), "UTF-8")
        }

    private fun respond(out: OutputStream, code: Int, type: String, bytes: ByteArray) {
        val status = when (code) {
            200 -> "OK"; 204 -> "No Content"; 400 -> "Bad Request"; else -> "Not Found"
        }
        val head = "HTTP/1.1 $code $status\r\n" +
            "Content-Type: $type\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "Cache-Control: no-store\r\n" +
            "Access-Control-Allow-Origin: *\r\n" +
            "Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n" +
            "Access-Control-Allow-Headers: Content-Type\r\n" +
            "Connection: close\r\n\r\n"
        out.write(head.toByteArray(Charsets.US_ASCII))
        out.write(bytes)
        out.flush()
    }

    private fun readLine(input: InputStream): String? {
        val buf = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b < 0) return if (buf.size() == 0) null else buf.toString("UTF-8")
            if (b == '\n'.code) break
            if (b != '\r'.code) buf.write(b)
            if (buf.size() > 16384) break
        }
        return buf.toString("UTF-8")
    }
}
