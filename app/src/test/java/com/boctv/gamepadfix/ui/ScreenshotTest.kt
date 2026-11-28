package com.boctv.gamepadfix.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.boctv.gamepadfix.ui.nav.NavState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.boctv.gamepadfix.ui.input.PadButton
import com.boctv.gamepadfix.ui.test.FAKE_PRESSING
import com.boctv.gamepadfix.ui.test.TestScreen
import com.boctv.gamepadfix.ui.test.TestUiState
import com.boctv.gamepadfix.Suggestion
import com.boctv.gamepadfix.ui.wizard.FAKE_RESULT
import com.boctv.gamepadfix.ui.wizard.WizardActions
import com.boctv.gamepadfix.ui.wizard.WizardResult
import com.boctv.gamepadfix.ui.wizard.WizardScreen
import com.boctv.gamepadfix.ui.wizard.WizardStep
import com.boctv.gamepadfix.ui.wizard.WizardUiState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.boctv.gamepadfix.ui.apps.AppsActions
import com.boctv.gamepadfix.ui.apps.AppsScreen
import com.boctv.gamepadfix.ui.apps.FAKE_APPS
import com.boctv.gamepadfix.ui.launcher.MiniLauncher
import com.boctv.gamepadfix.ui.launcher.MiniLauncherActions
import com.boctv.gamepadfix.ui.launcher.MiniLauncherState
import com.boctv.gamepadfix.ui.theme.BocType
import com.boctv.gamepadfix.Fonte
import com.boctv.gamepadfix.MeuPerfil
import com.boctv.gamepadfix.ui.profiles.FAKE_PROFILES
import com.boctv.gamepadfix.ui.profiles.NOOP_PROFILES
import com.boctv.gamepadfix.ui.profiles.PreviewResult
import com.boctv.gamepadfix.ui.profiles.ProfilesScreen
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.boctv.gamepadfix.ui.home.HomeScreen
import com.boctv.gamepadfix.ui.home.HomeUiState
import com.boctv.gamepadfix.ui.settings.SettingsScreen
import com.boctv.gamepadfix.ui.settings.SettingsUiState
import com.boctv.gamepadfix.ui.theme.BocTheme
import com.boctv.gamepadfix.ui.theme.Motion
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Screenshots das telas com dados falsos, no tamanho de TV:
 * 960x540dp em xhdpi = 1920x1080 px, e em tvdpi = 1280x720 px.
 * Saída: docs/screenshots/ (rodar: ./gradlew testDebugUnitTest --tests '*ScreenshotTest*').
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val out = File(System.getProperty("user.dir"), "../docs/screenshots").apply { mkdirs() }

    @OptIn(ExperimentalComposeUiApi::class)
    private fun shot(name: String, motion: Motion = Motion(), content: @Composable () -> Unit) {
        compose.setContent {
            // Na TV não há tela de toque: simula o controle remoto (sem isso o Compose não dá foco a clicáveis)
            val input = LocalInputModeManager.current
            LaunchedEffect(Unit) { input.requestInputMode(InputMode.Keyboard) }
            BocTheme(motion) { content() }
        }
        compose.mainClock.advanceTimeBy(1500)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage(File(out, "$name.png").path)
    }

    private val connected = HomeUiState(controllerName = "8BitDo Ultimate 2 Wireless", profileXcloud = "Automático")

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun inicio_1080p() = shot("01-inicio-1080p") {
        HomeScreen(connected, 0, {}, {}, animateEntrance = false)
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-tvdpi")
    fun inicio_720p() = shot("02-inicio-720p") {
        HomeScreen(connected, 0, {}, {}, animateEntrance = false)
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun inicio_sem_controle_foco_meus_apps_1080p() = shot("03-inicio-sem-controle-1080p") {
        HomeScreen(HomeUiState(controllerName = null, profileXcloud = "Z/RZ (−1)"), 1, {}, {}, animateEntrance = false)
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun inicio_controle_como_mouse_1080p() = shot("04-inicio-controle-como-mouse-1080p") {
        HomeScreen(HomeUiState(controllerName = "8BitDo Ultimate 2 Wireless", controllerAsMouse = true), 3, {}, {}, animateEntrance = false)
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-tvdpi")
    fun inicio_reduzido_720p() = shot("05-inicio-animacoes-reduzidas-720p", Motion(reduced = true)) {
        HomeScreen(connected, 2, {}, {}, animateEntrance = false)
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun configurar_1080p() = shot("06-configurar-1080p") {
        SettingsScreen(SettingsUiState(reducedMotion = false, reportUrl = "http://192.168.0.20:8080"), 0, {}, {}, {})
    }

    /**
     * Quadros da animação (33 ms cada ≈ 30 fps) para montar um GIF:
     * foco andando para a direita 3 vezes e depois OK em "Configurar" (transição de tela).
     */
    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-mdpi")
    fun animacao_quadros() {
        val frames = File(System.getProperty("user.dir"), "build/animframes").apply { deleteRecursively(); mkdirs() }
        val nav = NavState()
        compose.setContent {
            val input = LocalInputModeManager.current
            LaunchedEffect(Unit) { input.requestInputMode(InputMode.Keyboard) }
            BocTheme {
                BocApp(
                    nav = nav,
                    home = connected,
                    settings = SettingsUiState(reportUrl = "http://192.168.0.20:8080"),
                    actions = AppActions(legacy = { emptyList() }, setReducedMotion = {}, openAdvanced = {}),
                )
            }
        }
        compose.mainClock.advanceTimeBy(1200)
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        var n = 0
        fun capture(count: Int) = repeat(count) {
            compose.mainClock.advanceTimeBy(33)
            compose.onRoot().captureRoboImage(File(frames, "f%03d.png".format(n++)).path)
        }
        capture(6)
        repeat(3) {
            compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
            capture(10)
        }
        compose.onRoot().performKeyInput { pressKey(Key.Enter) }
        capture(16)
    }

    // ---------- Testar controle ----------

    private val idle = FAKE_PRESSING.copy(pressed = emptySet(), lx = 0f, ly = 0f, rx = 0f, ry = 0f, l2 = 0f, r2 = 0f)

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun testar_apertando_1080p() = shot("10-testar-apertando-1080p") { TestScreen(FAKE_PRESSING, 0, {}, {}) }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-tvdpi")
    fun testar_apertando_720p() = shot("11-testar-apertando-720p") { TestScreen(FAKE_PRESSING, 0, {}, {}) }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun testar_parado_1080p() = shot("12-testar-parado-1080p") { TestScreen(idle, 1, {}, {}) }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun testar_so_botao_1080p() = shot("13-testar-l2-so-botao-1080p") {
        TestScreen(idle.copy(pressed = setOf(PadButton.L2, PadButton.Y), l2 = 1f, l2Analog = false, r2Analog = false), 0, {}, {})
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun testar_sem_controle_1080p() = shot("14-testar-sem-controle-1080p") { TestScreen(TestUiState(), 0, {}, {}) }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun testar_detalhes_1080p() = shot("15-testar-detalhes-avancados-1080p") {
        TestScreen(FAKE_PRESSING, 0, {}, {}, initialDetails = true)
    }

    /** Quadros: L2 enchendo devagar, analógico direito girando e botões acendendo. */
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-mdpi")
    fun testar_animacao_quadros() {
        val frames = File(System.getProperty("user.dir"), "build/testframes").apply { deleteRecursively(); mkdirs() }
        var st by mutableStateOf(idle)
        compose.setContent {
            val input = LocalInputModeManager.current
            LaunchedEffect(Unit) { input.requestInputMode(InputMode.Keyboard) }
            BocTheme { TestScreen(st, 0, {}, {}) }
        }
        compose.mainClock.advanceTimeBy(800)
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        val buttons = listOf(PadButton.A, PadButton.B, PadButton.X, PadButton.Y, PadButton.LB, PadButton.RB, PadButton.UP, PadButton.RIGHT)
        for (n in 0 until 60) {
            val t = n / 60f
            val ang = t * 2 * Math.PI
            st = idle.copy(
                l2 = (if (t < 0.5f) t * 2 else (1 - t) * 2).coerceIn(0f, 1f),
                r2 = if (n in 30..45) 1f else 0f,
                rx = kotlin.math.cos(ang).toFloat(), ry = kotlin.math.sin(ang).toFloat(),
                lx = if (n in 10..25) -0.8f else 0f,
                pressed = setOf(buttons[(n / 8) % buttons.size]),
            )
            compose.mainClock.advanceTimeBy(33)
            compose.onRoot().captureRoboImage(File(frames, "f%03d.png".format(n)).path)
        }
    }

    // ---------- Assistente de correção ----------

    private val noop = WizardActions({}, {}, {}, {})
    private val pad = "8BitDo Ultimate 2 Wireless"

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun assistente_inicio_1080p() = shot("20-assistente-inicio-1080p") { WizardScreen(WizardUiState(deviceName = pad), noop) }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun assistente_repouso_1080p() = shot("21-assistente-solte-tudo-1080p") {
        WizardScreen(WizardUiState(step = WizardStep.REST, deviceName = pad, progress = 0.55f, secondsLeft = 2), noop)
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun assistente_l2_detectando_1080p() = shot("22-assistente-l2-detectando-1080p") {
        WizardScreen(WizardUiState(step = WizardStep.L2, deviceName = pad, progress = 0.62f, secondsLeft = 9), noop)
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun assistente_r2_detectado_1080p() = shot("23-assistente-r2-detectado-1080p") {
        WizardScreen(WizardUiState(step = WizardStep.R2, deviceName = pad, progress = 1f, detected = true), noop)
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun assistente_resultado_1080p() = shot("24-assistente-resultado-1080p") { WizardScreen(FAKE_RESULT, noop) }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-tvdpi")
    fun assistente_resultado_aplicado_720p() = shot("25-assistente-resultado-aplicado-720p") {
        WizardScreen(FAKE_RESULT.copy(applied = setOf("xcloud")), noop)
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun assistente_falhou_1080p() = shot("26-assistente-falhou-1080p") {
        WizardScreen(
            FAKE_RESULT.copy(
                result = WizardResult(
                    Suggestion(null, "O controle não enviou o gatilho",
                        "Nenhum perfil resolve isso. Tente o outro modo de conexão do controle (dongle 2.4G ou Bluetooth) e refaça.",
                        "Não chegou nada", "Não chegou nada"),
                    null, "Eixos RX/RY",
                ),
            ),
            noop,
        )
    }

    /** Quadros da transição para o resultado com a animação de sucesso. */
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-mdpi")
    fun assistente_animacao_quadros() {
        val frames = File(System.getProperty("user.dir"), "build/wizardframes").apply { deleteRecursively(); mkdirs() }
        var st by mutableStateOf(WizardUiState(step = WizardStep.R2, deviceName = pad, progress = 0.3f, secondsLeft = 10))
        compose.setContent {
            val input = LocalInputModeManager.current
            LaunchedEffect(Unit) { input.requestInputMode(InputMode.Keyboard) }
            BocTheme { WizardScreen(st, noop) }
        }
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        var n = 0
        fun capture(count: Int) = repeat(count) {
            compose.mainClock.advanceTimeBy(33)
            compose.onRoot().captureRoboImage(File(frames, "f%03d.png".format(n++)).path)
        }
        for (i in 0 until 12) {
            st = st.copy(progress = (0.3f + i * 0.06f).coerceAtMost(1f))
            capture(1)
        }
        st = st.copy(progress = 1f, detected = true)
        capture(14)
        st = FAKE_RESULT
        capture(30)
    }

    // ---------- Meus apps, mini launcher e botões extras ----------

    private val appsNoop = AppsActions({}, {}, {}, {}, {})

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun meus_apps_1080p() = shot("30-meus-apps-1080p") { AppsScreen(FAKE_APPS, 0, {}, appsNoop) }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-tvdpi")
    fun meus_apps_definindo_botao_720p() = shot("31-meus-apps-definindo-botao-720p") {
        AppsScreen(FAKE_APPS.copy(assigning = true, serviceOn = false), 6, {}, appsNoop)
    }

    @Composable
    private fun FakeGame(content: @Composable () -> Unit) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(Color(0xFF1B3A5C), Color(0xFF0B1320), Color(0xFF3B1E10)))),
        ) {
            Text("(jogo rodando no Better xCloud)", style = BocType.Headline.copy(color = Color.White.copy(alpha = 0.35f)),
                modifier = Modifier.align(Alignment.Center))
            Box(Modifier.align(Alignment.TopEnd).padding(top = 28.dp, end = 40.dp)) { content() }
        }
    }

    private val launcherNoop = MiniLauncherActions({}, {}, {}, {}, {})

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun mini_launcher_1080p() = shot("32-mini-launcher-1080p") {
        FakeGame {
            MiniLauncher(MiniLauncherState("Better xCloud", "xcloud", installed = true, perfil = "z-rz-menos1", hotkeyName = "BUTTON_C"), launcherNoop)
        }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-tvdpi")
    fun mini_launcher_sem_correcao_720p() = shot("33-mini-launcher-sem-correcao-720p") {
        FakeGame {
            MiniLauncher(MiniLauncherState("TV Bro", "tvbro", installed = false, hotkeyName = "BUTTON_C"), launcherNoop)
        }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun testar_botoes_extras_1080p() = shot("17-testar-botoes-extras-1080p") {
        TestScreen(
            idle.copy(extrasSeen = listOf("BUTTON_C", "BUTTON_Z", "Código físico 704"), extrasPressed = setOf("BUTTON_Z"), pressed = setOf(PadButton.A)),
            0, {}, {},
        )
    }

    // ---------- traseira do controle ----------

    private val paddles = idle.copy(paddleLeft = "BUTTON_C", paddleRight = "BUTTON_Z", extrasSeen = listOf("BUTTON_C", "BUTTON_Z"))

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun testar_traseira_apertando_1080p() = shot("18-testar-traseira-apertando-1080p") {
        TestScreen(
            paddles.copy(extrasPressed = setOf("BUTTON_C"), pressed = setOf(PadButton.LB), l2 = 0.7f),
            2, {}, {}, initialBack = true,
        )
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-tvdpi")
    fun testar_traseira_720p() = shot("19-testar-traseira-720p") { TestScreen(paddles, 2, {}, {}, initialBack = true) }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun testar_identificando_pas_1080p() = shot("19b-testar-identificando-pas-1080p") {
        TestScreen(idle.copy(paddleLeft = "BUTTON_C", learning = 2), 3, {}, {}, initialBack = true)
    }

    /** Quadros do giro frente → traseira provocado por uma pá apertada. */
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-mdpi")
    fun testar_giro_quadros() {
        val frames = File(System.getProperty("user.dir"), "build/flipframes").apply { deleteRecursively(); mkdirs() }
        var st by mutableStateOf(paddles)
        compose.setContent {
            val input = LocalInputModeManager.current
            LaunchedEffect(Unit) { input.requestInputMode(InputMode.Keyboard) }
            BocTheme { TestScreen(st, 2, {}, {}) }
        }
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        var n = 0
        fun capture(count: Int) = repeat(count) {
            compose.mainClock.advanceTimeBy(33)
            compose.onRoot().captureRoboImage(File(frames, "f%03d.png".format(n++)).path)
        }
        capture(4)
        st = paddles.copy(extrasPressed = setOf("BUTTON_C"))
        capture(22)
        st = paddles.copy(extrasPressed = setOf("BUTTON_Z"), r2 = 1f)
        capture(14)
        st = paddles
        capture(70)
    }

    // ---------- Perfis ----------

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun perfis_1080p() = shot("40-perfis-1080p") { ProfilesScreen(FAKE_PROFILES, 2, {}, NOOP_PROFILES) }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-tvdpi")
    fun perfis_meu_perfil_720p() = shot("41-perfis-meu-perfil-720p") {
        ProfilesScreen(
            FAKE_PROFILES.copy(selected = "meu-1", mapping = listOf("Gatilho L2 ← eixo 6 (de −1 a 1)", "Gatilho R2 ← botão 7", "Analógico direito ← eixos 4 e 5"),
                confirmTick = 1, confirmText = "Salvo: Meu perfil 1"),
            7, {}, NOOP_PROFILES,
        )
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun perfis_editor_1080p() = shot("42-perfis-editor-1080p") {
        ProfilesScreen(
            FAKE_PROFILES.copy(
                editing = MeuPerfil("meu-2", "Meu perfil 2", Fonte("eixo", 4, -1), Fonte("botao", 7, digital = true), 4 to 5),
                editingIsNew = true,
                preview = PreviewResult(0.35f, 1f, 0f, 0f),
            ),
            2, {}, NOOP_PROFILES,
        )
    }

    // ---------- marca m.jr (app completo) ----------

    @Composable
    private fun FullApp(dest: com.boctv.gamepadfix.ui.nav.Dest) {
        val nav = remember { NavState().also { if (dest != com.boctv.gamepadfix.ui.nav.Dest.Home) it.go(dest) } }
        BocApp(
            nav = nav, home = connected, settings = SettingsUiState(reportUrl = "http://192.168.0.20:8080"),
            actions = AppActions(legacy = { emptyList() }, setReducedMotion = {}, openAdvanced = {}),
            test = FAKE_PRESSING, apps = FAKE_APPS, profiles = FAKE_PROFILES,
        )
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun marca_inicio_1080p() = shot("50-marca-inicio-1080p") { FullApp(com.boctv.gamepadfix.ui.nav.Dest.Home) }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-tvdpi")
    fun marca_testar_720p() = shot("51-marca-testar-720p") { FullApp(com.boctv.gamepadfix.ui.nav.Dest.Test) }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun marca_perfis_1080p() = shot("52-marca-perfis-1080p") { FullApp(com.boctv.gamepadfix.ui.nav.Dest.Profiles) }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-tvdpi")
    fun marca_apps_720p() = shot("53-marca-apps-720p") { FullApp(com.boctv.gamepadfix.ui.nav.Dest.Apps) }
}
