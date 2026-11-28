package com.boctv.gamepadfix.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
}
