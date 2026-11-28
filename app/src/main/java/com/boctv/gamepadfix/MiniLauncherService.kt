package com.boctv.gamepadfix

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import com.boctv.gamepadfix.ui.TvActivity
import com.boctv.gamepadfix.ui.UiPrefs
import com.boctv.gamepadfix.ui.launcher.MiniLauncher
import com.boctv.gamepadfix.ui.launcher.MiniLauncherActions
import com.boctv.gamepadfix.ui.launcher.MiniLauncherState
import com.boctv.gamepadfix.ui.launcher.OverlayOwner
import com.boctv.gamepadfix.ui.theme.BocTheme
import com.boctv.gamepadfix.ui.theme.Motion

/**
 * Mini launcher: quando o botão escolhido do controle é apertado num app registrado
 * (Better xCloud ou TV Bro), mostra um painel no canto superior da tela.
 * Liga/desliga a correção e troca o perfil clicando, por acessibilidade, nos controles
 * invisíveis que o script de correção cria na página ("boctv-*"). Não usa rede nem Shizuku.
 */
class MiniLauncherService : AccessibilityService() {

    companion object {
        @Volatile
        var running = false
            private set

        fun isEnabled(ctx: Context): Boolean {
            val me = ComponentName(ctx, MiniLauncherService::class.java).flattenToString()
            val list = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
            return running || list.split(':').any { it.equals(me, ignoreCase = true) }
        }
    }

    private val main = Handler(Looper.getMainLooper())
    private var foreground: String? = null
    private var overlay: ComposeView? = null
    private var owner: OverlayOwner? = null
    private var target: String? = null
    private val state = mutableStateOf(MiniLauncherState())

    override fun onServiceConnected() {
        running = true
    }

    override fun onDestroy() {
        running = false
        close(animated = false)
        super.onDestroy()
    }

    override fun onInterrupt() = Unit

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        if (e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = e.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui") return
        foreground = pkg
        // saiu do app registrado: fecha o painel
        if (overlay != null && pkg != target) close(animated = false)
    }

    /** Recebe as teclas antes dos apps. Só consome o botão do mini launcher, e só em app registrado. */
    override fun onKeyEvent(e: KeyEvent): Boolean {
        if (!Store.isHotkey(e.keyCode, e.scanCode)) return false
        val dev = e.device
        if (dev == null || !DeviceInfo.isGamepadLike(dev)) return false
        if (overlay != null) {
            if (e.action == KeyEvent.ACTION_UP) close(animated = true)
            return true
        }
        val pkg = rootInActiveWindow?.packageName?.toString() ?: foreground
        Store.alvoDoPacote(pkg) ?: return false // app não registrado: o botão segue normal para o app
        if (e.action == KeyEvent.ACTION_UP) open(pkg!!)
        return true
    }

    // ---------- painel ----------

    private fun open(pkg: String) {
        val alvo = Store.alvoDoPacote(pkg) ?: return
        target = pkg
        state.value = MiniLauncherState(
            appName = if (alvo == Store.TVBRO) "TV Bro" else "Better xCloud",
            alvo = alvo,
            hotkeyName = Store.hotkey?.name ?: "",
            visible = true,
        )
        val view = ComposeView(this)
        val o = OverlayOwner().also { it.attach(view) }
        val motion = Motion.from(this, UiPrefs(this).reducedMotion)
        view.setContent {
            BocTheme(motion) { MiniLauncher(state.value, actions) }
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            val d = resources.displayMetrics.density
            x = (40 * d).toInt()  // margem contra overscan
            y = (28 * d).toInt()
        }
        try {
            getSystemService(WindowManager::class.java).addView(view, lp)
            overlay = view
            owner = o
        } catch (t: Throwable) {
            o.destroy()
            return
        }
        refresh(delayMs = 0)
    }

    private fun close(animated: Boolean) {
        val view = overlay ?: return
        val o = owner
        overlay = null
        owner = null
        if (animated) {
            state.value = state.value.copy(visible = false)
            main.postDelayed({ remove(view, o) }, 220)
        } else {
            remove(view, o)
        }
    }

    private fun remove(view: ComposeView, o: OverlayOwner?) {
        try {
            getSystemService(WindowManager::class.java).removeView(view)
        } catch (_: Throwable) {
        }
        o?.destroy()
    }

    private val actions = MiniLauncherActions(
        toggle = { act("boctv-alternar") },
        next = { act("boctv-proximo") },
        openWizard = { openApp("Wizard") },
        openTest = { openApp("Test") },
        close = { close(animated = true) },
    )

    private fun openApp(dest: String) {
        close(animated = false)
        startActivity(
            Intent(this, TvActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(TvActivity.EXTRA_DEST, dest),
        )
    }

    /** Clica num controle da página e lê o estado de novo. */
    private fun act(label: String) {
        val pkg = target ?: return
        val ok = PageBridge.click(this, pkg, label)
        if (!ok) state.value = state.value.copy(installed = false)
        refresh(delayMs = 250)
    }

    private fun refresh(delayMs: Long) {
        main.postDelayed({
            val pkg = target ?: return@postDelayed
            val s = PageBridge.read(this, pkg)
            state.value = if (s == null) {
                state.value.copy(installed = false)
            } else {
                // mantém o app em dia com o que está valendo na página
                val alvo = state.value.alvo
                if (s.perfil != "desligado") Store.setPerfil(alvo, s.perfil)
                Store.setCorrecaoLigada(alvo, s.ativo)
                state.value.copy(installed = true, perfil = s.perfil, ativo = s.ativo, tick = state.value.tick + 1)
            }
        }, delayMs)
    }
}

/** Lê e aciona os controles "boctv-*" que o script cria na página, pela árvore de acessibilidade. */
object PageBridge {
    data class PageState(val perfil: String, val ativo: Boolean)

    private fun roots(svc: AccessibilityService, pkg: String): List<AccessibilityNodeInfo> {
        val fromWindows = try {
            svc.windows.mapNotNull { it.root }.filter { it.packageName?.toString() == pkg }
        } catch (_: Throwable) {
            emptyList()
        }
        val active = svc.rootInActiveWindow?.takeIf { it.packageName?.toString() == pkg }
        return (fromWindows + listOfNotNull(active)).distinct()
    }

    private fun label(n: AccessibilityNodeInfo) = "${n.contentDescription ?: ""} ${n.text ?: ""}"

    /** Procura pelo texto; se o WebView não suportar a busca, percorre a árvore (limitado). */
    private fun find(svc: AccessibilityService, pkg: String, name: String): AccessibilityNodeInfo? {
        for (root in roots(svc, pkg)) {
            root.findAccessibilityNodeInfosByText(name)?.firstOrNull { label(it).contains(name) }?.let { return it }
            val queue = ArrayDeque<AccessibilityNodeInfo>().apply { add(root) }
            var seen = 0
            while (queue.isNotEmpty() && seen < 4000) {
                val n = queue.removeFirst()
                seen++
                if (label(n).contains(name)) return n
                for (i in 0 until n.childCount) n.getChild(i)?.let(queue::add)
            }
        }
        return null
    }

    fun read(svc: AccessibilityService, pkg: String): PageState? {
        val t = find(svc, pkg, "boctv-estado")?.let(::label) ?: return null
        val perfil = Regex("perfil=([\\w-]+)").find(t)?.groupValues?.get(1) ?: return null
        return PageState(perfil, t.contains("ativo=1"))
    }

    fun click(svc: AccessibilityService, pkg: String, name: String): Boolean =
        find(svc, pkg, name)?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
}
