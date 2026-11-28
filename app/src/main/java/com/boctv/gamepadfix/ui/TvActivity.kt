package com.boctv.gamepadfix.ui

import android.content.Intent
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.boctv.gamepadfix.ui.input.InputHub
import com.boctv.gamepadfix.ui.test.TestViewModel
import com.boctv.gamepadfix.ui.wizard.WizardActions
import com.boctv.gamepadfix.ui.wizard.WizardViewModel
import com.boctv.gamepadfix.ui.apps.AppsActions
import com.boctv.gamepadfix.ui.apps.AppsViewModel
import com.boctv.gamepadfix.ui.profiles.ProfilesActions
import com.boctv.gamepadfix.ui.profiles.ProfilesViewModel
import android.provider.Settings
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
    }

    private val homeVm: HomeViewModel by viewModels()
    private val testVm: TestViewModel by viewModels()
    private val wizardVm: WizardViewModel by viewModels()
    private val appsVm: AppsViewModel by viewModels()
    private val profilesVm: ProfilesViewModel by viewModels()
    private var holdDown = -1L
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
            assignHotkey = appsVm::startAssign,
            openAccessibility = {
                try {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (_: Exception) {
                    startActivity(Intent(Settings.ACTION_SETTINGS))
                }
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
                    apps = apps, appsActions = appsActions, onAppsLeave = appsVm::cancelAssign,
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
        homeVm.refresh()
        wizardVm.refreshDevice()
        appsVm.refresh()
        refreshUi()
    }

    // ---------- entrada do controle ----------

    private val capturing get() = nav.current == Dest.Test || (nav.current == Dest.Wizard && wizardVm.capturing.value)

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        InputHub.onKey(event)
        // "Definir botão" do mini launcher: o próximo botão do controle vira o atalho
        if (appsVm.assigning.value && InputHub.isFromPad(event) && event.keyCode != KeyEvent.KEYCODE_BACK &&
            event.keyCode !in setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE)
        ) {
            if (event.action == KeyEvent.ACTION_UP) appsVm.assign(event)
            return true
        }
        if (capturing && InputHub.isFromPad(event)) {
            when (event.keyCode) {
                // volume continua funcionando
                KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE ->
                    return super.dispatchKeyEvent(event)
                // segurar B (ou VOLTAR do controle) por 2 s sai da tela de teste
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> holdToExit(event)
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun holdToExit(e: KeyEvent) {
        when {
            e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0 -> holdDown = e.downTime
            holdDown > 0 && e.eventTime - holdDown >= 2000 -> {
                holdDown = -1
                InputHub.reset()
                nav.back()
            }
            e.action == KeyEvent.ACTION_UP -> holdDown = -1
        }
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
