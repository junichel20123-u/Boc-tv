package com.boctv.gamepadfix

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient

/**
 * Abre a página de teste da Gamepad API num WebView do sistema — o mesmo motor
 * (Android System WebView / Chromium) que o Better xCloud usa.
 * A página envia o resultado para o servidor local (POST /result?src=webview).
 */
class WebGamepadActivity : Activity() {

    private lateinit var web: WebView
    private lateinit var backExit: BackExit

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        backExit = BackExit(this)
        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            webViewClient = WebViewClient()
            webChromeClient = WebChromeClient()
            setBackgroundColor(Ui.BG)
            isFocusable = true
            isFocusableInTouchMode = true
        }
        setContentView(web)
        web.requestFocus()
        // 127.0.0.1 é "contexto seguro", exigido pela Gamepad API nas versões novas do Chromium.
        if (App.port > 0) {
            web.loadUrl("http://127.0.0.1:${App.port}/gamepad.html?src=webview")
        } else {
            web.loadUrl("file:///android_asset/gamepad.html")
        }
    }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (backExit.handle(e)) return true
        return super.dispatchKeyEvent(e)
    }

    override fun onDestroy() {
        web.destroy()
        super.onDestroy()
    }
}
