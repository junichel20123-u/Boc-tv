package com.boctv.gamepadfix.ui

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.boctv.gamepadfix.ui.input.InputHub
import com.boctv.gamepadfix.ui.input.PadButton
import com.boctv.gamepadfix.ui.test.TestViewModel
import com.boctv.gamepadfix.ui.wizard.WizardActions
import com.boctv.gamepadfix.ui.wizard.WizardViewModel
import com.boctv.gamepadfix.ui.apps.AppsActions
import com.boctv.gamepadfix.ui.apps.AppsViewModel
import com.boctv.gamepadfix.ui.profiles.ProfilesActions
import com.boctv.gamepadfix.ui.profiles.ProfilesViewModel
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boctv.gamepadfix.FixActivity
import com.boctv.gamepadfix.LiveTestActivity
import com.boctv.gamepadfix.MainActivity
import com.boctv.gamepadfix.Report
import com.boctv.gamepadfix.Store
import com.boctv.gamepadfix.WebGamepadActivity
import com.boctv.gamepadfix.ui.home.HomeViewModel
import com.boctv.gamepadfix.ui.nav.Dest
import com.boctv.gamepadfix.ui.nav.NavState
import com.boctv.gamepadfix.ui.settings.SettingsUiState
import com.boctv.gamepadfix.ui.theme.BocTheme
import com.boctv.gamepadfix.ui.theme.Motion

/** Entrada do app na TV (interface nova em Compose for TV). */
class TvActivity : ComponentActivity() {

    companion object {
        /** Abrir direto numa tela (ex.: pelo mini launcher): nome de [Dest]. */
        const val EXTRA_DEST = "dest"
        const val EXIT_HOLD_MS = 1500L
    }

    private val homeVm: HomeViewModel by viewModels()
    private val testVm: TestViewModel by viewModels()
    private val wizardVm: WizardViewModel by viewModels()
    private val appsVm: AppsViewModel by viewModels()
    private val profilesVm: ProfilesViewModel by viewModels()
    private val exitHandler = Handler(Looper.getMainLooper())
    private val exitNow = Runnable { leaveCapture() }
    private val nav = NavState()
    private lateinit var prefs: UiPrefs
    private var motion by mutableStateOf(Motion())
    private var settings by mutableStateOf(SettingsUiState())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = UiPrefs(this)
        refreshUi()
        val actions = AppActions(
            legacy = ::legacyActions,
            setReducedMotion = {
                prefs.reducedMotion = it
                refreshUi()
            },
            openAdvanced = { startActivity(Intent(this, MainActivity::class.java)) },
            learnPaddles = testVm::startLearning,
            cancelLearn = testVm::cancelLearning,
        )
        val wizardActions = WizardActions(
            start = wizardVm::start,
            apply = {
                wizardVm.apply(it)
                homeVm.refresh()
            },
            confirmInBrowser = { open(WebGamepadActivity::class.java) },
            openAdvanced = { startActivity(Intent(this, MainActivity::class.java)) },
        )
        val appsActions = AppsActions(
            toggle = {
                appsVm.toggle(it)
                homeVm.refresh()
            },
            nextPerfil = {
                appsVm.nextPerfil(it)
                homeVm.refresh()
            },
            install = { startActivity(FixActivity.intent(this, it)) },
            cycleCombo = appsVm::cycleCombo,
            cycleLayout = {
                appsVm.cycleLayout()
                InputHub.nintendoLayout = Store.layout == "nintendo"
            },
        )
        val refreshAll = {
            homeVm.refresh()
            appsVm.refresh()
        }
        val profilesActions = ProfilesActions(
            select = profilesVm::select,
            use = { profilesVm.use(it); refreshAll() },
            duplicate = profilesVm::duplicate,
            edit = profilesVm::edit,
            delete = { profilesVm.delete(); refreshAll() },
            toggleTipo = profilesVm::toggleTipo,
            step = profilesVm::step,
            cycleExtra = profilesVm::cycleExtra,
            cycleDireito = profilesVm::cycleDireito,
            save = { profilesVm.save(); refreshAll() },
            cancel = profilesVm::cancel,
        )
        openDest(intent)
        setContent {
            BocTheme(motion) {
                val home by homeVm.state.collectAsStateWithLifecycle()
                val test by testVm.state.collectAsStateWithLifecycle()
                val wizard by wizardVm.state.collectAsStateWithLifecycle()
                val apps by appsVm.state.collectAsStateWithLifecycle()
                val profiles by profilesVm.state.collectAsStateWithLifecycle()
                BocApp(
                    nav, home, settings, actions, test, wizard, wizardActions, onWizardLeave = wizardVm::cancel,
                    apps = apps, appsActions = appsActions,
                    profiles = profiles, profilesActions = profilesActions,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openDest(intent)
    }

    private fun openDest(intent: Intent?) {
        val d = intent?.getStringExtra(EXTRA_DEST)?.let { n -> Dest.entries.firstOrNull { it.name == n } } ?: return
        intent.removeExtra(EXTRA_DEST)
        while (nav.canGoBack) nav.back()
        if (d == Dest.Wizard) nav.go(Dest.Test)
        nav.go(d)
    }

    override fun onResume() {
        super.onResume()
        InputHub.nintendoLayout = Store.layout == "nintendo"

        homeVm.refresh()
        wizardVm.refreshDevice()
        appsVm.refresh()
        refreshUi()
    }

    // ---------- entrada do controle ----------

    private val capturing get() = nav.current == Dest.Test || (nav.current == Dest.Wizard && wizardVm.capturing.value)

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // VOLTAR do controle remoto (aparelho sem eixos de joystick) sempre sai, na hora.
        if (capturing && event.keyCode == KeyEvent.KEYCODE_BACK && !hasJoystick(event)) {
            cancelExit()
            return super.dispatchKeyEvent(event)
        }
        InputHub.onKey(event)
        if (capturing && InputHub.isFromPad(event)) {
            when (event.keyCode) {
                // volume continua funcionando
                KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE ->
                    return super.dispatchKeyEvent(event)
            }
            trackExit()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun hasJoystick(e: KeyEvent) = e.device?.let { (it.sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK } == true

    /**
     * Segurar B (no layout escolhido; VOLTAR do controle conta como B) ou View + Menu por 1,5 s
     * sai da tela de teste. Usa um cronômetro, então funciona mesmo se o controle não repetir a tecla.
     */
    private fun trackExit() {
        val p = InputHub.state.value.pressed
        val want = PadButton.B in p || (PadButton.VIEW in p && PadButton.MENU in p)
        if (want && !InputHub.state.value.exitHolding) {
            InputHub.setExitHolding(true)
            exitHandler.postDelayed(exitNow, EXIT_HOLD_MS)
        } else if (!want) cancelExit()
    }

    private fun cancelExit() {
        exitHandler.removeCallbacks(exitNow)
        InputHub.setExitHolding(false)
    }

    private fun leaveCapture() {
        if (!capturing) return cancelExit()
        InputHub.reset()
        testVm.cancelLearning()
        nav.back()
    }

    override fun onPause() {
        super.onPause()
        cancelExit()
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        InputHub.onMotion(event)
        if (capturing && event.isFromSource(InputDevice.SOURCE_CLASS_JOYSTICK)) return true
        return super.dispatchGenericMotionEvent(event)
    }

    private fun refreshUi() {
        motion = Motion.from(this, prefs.reducedMotion)
        settings = SettingsUiState(
            reducedMotion = motion.reduced,
            reducedIsAuto = prefs.reducedMotion == null,
            systemScale = motion.systemScale,
            reportUrl = Report.reportUrl(),
        )
    }

    private fun open(cls: Class<*>, extra: (Intent) -> Unit = {}) =
        startActivity(Intent(this, cls).also(extra))

    /** Telas atuais usadas enquanto as novas não ficam prontas. */
    private fun legacyActions(dest: Dest): List<LegacyAction> = when (dest) {
        Dest.Test -> listOf(
            LegacyAction("Teste ao vivo", "Botões, eixos e assistente de L2/R2.") { open(LiveTestActivity::class.java) },
            LegacyAction("Teste no navegador", "O que o Better xCloud enxerga.") { open(WebGamepadActivity::class.java) },
        )
        Dest.Apps, Dest.Profiles -> listOf(
            LegacyAction("Better xCloud", "Escolher perfil e copiar o script.") {
                startActivity(FixActivity.intent(this, Store.XCLOUD))
            },
            LegacyAction("TV Bro", "Navegação direta e favorito com a correção.") {
                startActivity(FixActivity.intent(this, Store.TVBRO))
            },
        )
        else -> emptyList()
    }
}
