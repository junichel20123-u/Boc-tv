package com.boctv.gamepadfix.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.tv.material3.Text
import com.boctv.gamepadfix.ui.theme.BocMark
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import com.boctv.gamepadfix.ui.components.LocalAnimScope
import com.boctv.gamepadfix.ui.components.LocalSharedScope
import com.boctv.gamepadfix.ui.home.HomeScreen
import com.boctv.gamepadfix.ui.home.HomeUiState
import com.boctv.gamepadfix.ui.nav.Dest
import com.boctv.gamepadfix.ui.nav.NavState
import com.boctv.gamepadfix.ui.settings.SettingsScreen
import com.boctv.gamepadfix.ui.settings.SettingsUiState
import com.boctv.gamepadfix.ui.test.TestScreen
import com.boctv.gamepadfix.ui.test.TestUiState
import com.boctv.gamepadfix.ui.wizard.WizardActions
import com.boctv.gamepadfix.ui.apps.AppsActions
import com.boctv.gamepadfix.ui.apps.AppsScreen
import com.boctv.gamepadfix.ui.apps.AppsUiState
import com.boctv.gamepadfix.ui.profiles.NOOP_PROFILES
import com.boctv.gamepadfix.ui.profiles.ProfilesActions
import com.boctv.gamepadfix.ui.profiles.ProfilesScreen
import com.boctv.gamepadfix.ui.profiles.ProfilesUiState
import com.boctv.gamepadfix.ui.wizard.WizardScreen
import com.boctv.gamepadfix.ui.wizard.WizardUiState
import androidx.compose.runtime.DisposableEffect
import com.boctv.gamepadfix.ui.theme.BocColors
import com.boctv.gamepadfix.ui.theme.BocDurations
import com.boctv.gamepadfix.ui.theme.LocalMotion

/** Ações que a UI pede ao "mundo de fora" (Activity). A UI não conhece a lógica. */
class AppActions(
    val legacy: (Dest) -> List<LegacyAction>,
    val setReducedMotion: (Boolean) -> Unit,
    val learnPaddles: () -> Unit = {},
    val cancelLearn: () -> Unit = {},
    val openAdvanced: () -> Unit,
)

/** Raiz da interface: navegação com fade + leve deslizamento e ícone compartilhado entre telas. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun BocApp(
    nav: NavState,
    home: HomeUiState,
    settings: SettingsUiState,
    actions: AppActions,
    test: TestUiState = TestUiState(),
    wizard: WizardUiState = WizardUiState(),
    wizardActions: WizardActions = WizardActions({}, {}, {}, {}),
    onWizardLeave: () -> Unit = {},
    apps: AppsUiState = AppsUiState(),
    appsActions: AppsActions = AppsActions({}, {}, {}, {}, {}),
    onAppsLeave: () -> Unit = {},
    profiles: ProfilesUiState = ProfilesUiState(),
    profilesActions: ProfilesActions = NOOP_PROFILES,
) {
    val motion = LocalMotion.current
    BackHandler(enabled = nav.canGoBack) { nav.back() }
    Box(Modifier.fillMaxSize()) {
    SharedTransitionLayout(Modifier.fillMaxSize().background(BocColors.Background)) {
        AnimatedContent(
            targetState = nav.current,
            transitionSpec = {
                val dir = if (nav.forward) 1 else -1
                (fadeIn(motion.tween(BocDurations.SCREEN)) +
                    slideInHorizontally(motion.tween(BocDurations.SCREEN)) { dir * it / 16 }) togetherWith
                    (fadeOut(motion.tween(BocDurations.FAST)) +
                        slideOutHorizontally(motion.tween(BocDurations.FAST)) { -dir * it / 24 })
            },
            label = "screens",
        ) { dest ->
            CompositionLocalProvider(LocalSharedScope provides this@SharedTransitionLayout, LocalAnimScope provides this) {
                val focus = nav.focusOf(dest)
                val setFocus: (Int) -> Unit = { nav.setFocus(dest, it) }
                when (dest) {
                    Dest.Home -> HomeScreen(home, focus, setFocus, onOpen = nav::go)
                    Dest.Test -> {
                        DisposableEffect(Unit) { onDispose(actions.cancelLearn) }
                        TestScreen(test, focus, setFocus, onFix = { nav.go(Dest.Wizard) }, onLearn = actions.learnPaddles, onCancelLearn = actions.cancelLearn)
                    }
                    Dest.Wizard -> {
                        DisposableEffect(Unit) { onDispose(onWizardLeave) }
                        WizardScreen(wizard, wizardActions)
                    }
                    Dest.Apps -> {
                        DisposableEffect(Unit) { onDispose(onAppsLeave) }
                        AppsScreen(apps, focus, setFocus, appsActions)
                    }
                    Dest.Profiles -> {
                        DisposableEffect(Unit) { onDispose(profilesActions.cancel) }
                        ProfilesScreen(profiles, focus, setFocus, profilesActions)
                    }
                    Dest.Settings -> SettingsScreen(settings, focus, setFocus, actions.setReducedMotion, actions.openAdvanced)
                    else -> PlaceholderScreen(dest, actions.legacy(dest), focus, setFocus)
                }
            }
        }
    }
    // Marca discreta, por cima de todas as telas (sem foco, sem leitura por acessibilidade)
    Text(
        BocMark.TEXT,
        style = BocMark.Style,
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(start = BocMark.Start, top = BocMark.Top)
            .clearAndSetSemantics { },
    )
    }
}
