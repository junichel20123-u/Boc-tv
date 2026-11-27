package com.boctv.gamepadfix.ui

import android.content.Intent
import android.os.Bundle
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

    private val homeVm: HomeViewModel by viewModels()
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
        )
        setContent {
            BocTheme(motion) {
                val home by homeVm.state.collectAsStateWithLifecycle()
                BocApp(nav, home, settings, actions)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        homeVm.refresh()
        refreshUi()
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
