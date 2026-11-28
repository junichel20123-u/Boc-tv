package com.boctv.gamepadfix.ui.launcher

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.boctv.gamepadfix.ScriptBuilder
import com.boctv.gamepadfix.ui.components.ActionChip
import com.boctv.gamepadfix.ui.components.BocIcons
import com.boctv.gamepadfix.ui.components.BocToggle
import com.boctv.gamepadfix.ui.components.ConfirmCheck
import com.boctv.gamepadfix.ui.components.FocusSurface
import com.boctv.gamepadfix.ui.components.ListButton
import com.boctv.gamepadfix.ui.nav.requestFocusSafely
import com.boctv.gamepadfix.ui.theme.BocColors
import com.boctv.gamepadfix.ui.theme.BocDurations
import com.boctv.gamepadfix.ui.theme.BocSpace
import com.boctv.gamepadfix.ui.theme.BocTheme
import com.boctv.gamepadfix.ui.theme.BocType
import com.boctv.gamepadfix.ui.theme.LocalMotion

@Immutable
data class MiniLauncherState(
    val appName: String = "",
    val alvo: String = "",
    /** null = verificando; false = o script de correção não está nesta página. */
    val installed: Boolean? = null,
    val perfil: String? = null,
    val ativo: Boolean = true,
    val hotkeyName: String = "",
    val visible: Boolean = true,
    /** Muda a cada leitura da página (dispara a confirmação). */
    val tick: Int = 0,
)

class MiniLauncherActions(
    val toggle: () -> Unit,
    val next: () -> Unit,
    val openWizard: () -> Unit,
    val openTest: () -> Unit,
    val close: () -> Unit,
)

/** Painel do canto superior: correção ligada/desligada, perfil e atalhos. Navegável por D-pad. */
@Composable
fun MiniLauncher(state: MiniLauncherState, actions: MiniLauncherActions) {
    val motion = LocalMotion.current
    val visibility = remember { MutableTransitionState(false) }
    visibility.targetState = state.visible
    AnimatedVisibility(
        visibleState = visibility,
        enter = fadeIn(motion.tween(BocDurations.SCREEN)) + slideInVertically(motion.tween(BocDurations.SCREEN)) { -it / 6 } +
            scaleIn(motion.tween(BocDurations.SCREEN), initialScale = 0.94f),
        exit = fadeOut(motion.tween(BocDurations.FAST)) + slideOutVertically(motion.tween(BocDurations.FAST)) { -it / 8 } +
            scaleOut(motion.tween(BocDurations.FAST), targetScale = 0.96f),
    ) {
        Panel(state, actions)
    }
}

@Composable
private fun Panel(state: MiniLauncherState, actions: MiniLauncherActions) {
    val first = remember { FocusRequester() }
    LaunchedEffect(state.installed) { first.requestFocusSafely() }
    Column(
        Modifier
            .width(440.dp)
            .clip(RoundedCornerShape(BocSpace.CardRadius))
            .background(BocColors.Background.copy(alpha = 0.97f))
            .border(2.dp, BocColors.Accent.copy(alpha = 0.7f), RoundedCornerShape(BocSpace.CardRadius))
            .onPreviewKeyEvent {
                // VOLTAR / B fecham o painel
                if (it.type == KeyEventType.KeyUp && (it.key == Key.Back || it.key == Key.ButtonB)) {
                    actions.close(); true
                } else false
            }
            .padding(BocSpace.L),
        verticalArrangement = Arrangement.spacedBy(BocSpace.M),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(BocIcons.Gamepad, contentDescription = null, tint = BocColors.Accent, modifier = Modifier.size(34.dp))
            Spacer(Modifier.width(BocSpace.S + 4.dp))
            Column {
                Text("Boc-tv", style = BocType.CardTitle)
                Text(state.appName, style = BocType.Caption)
            }
        }
        when (state.installed) {
            false -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(BocIcons.Warning, contentDescription = null, tint = BocColors.Warning, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(BocSpace.S))
                    Text("A correção não está instalada neste app.", style = BocType.Label.copy(color = BocColors.Warning))
                }
                Text("No Boc-tv: Meus apps → Instalar a correção.", style = BocType.Caption)
                ListButton(BocIcons.Sliders, "Assistente de correção", "Descobrir o perfil certo", actions.openWizard,
                    Modifier.fillMaxWidth().focusRequester(first))
            }
            else -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BocToggle(
                        label = "Correção",
                        description = if (state.ativo) "Corrigido" else "Original",
                        checked = state.ativo,
                        onToggle = { actions.toggle() },
                        modifier = Modifier.weight(1f).focusRequester(first),
                    )
                    if (state.tick > 1) {
                        Spacer(Modifier.width(BocSpace.S))
                        ConfirmCheck(key = state.tick, size = 32.dp)
                    }
                }
                ProfileRow(state, actions)
                Row(horizontalArrangement = Arrangement.spacedBy(BocSpace.M)) {
                    ActionChip(BocIcons.Sliders, "Assistente", onClick = actions.openWizard)
                    ActionChip(BocIcons.Gamepad, "Testar", onClick = actions.openTest)
                }
            }
        }
        Text(
            "VOLTAR, B" + (if (state.hotkeyName.isNotEmpty()) " ou ${state.hotkeyName}" else "") + " fecham",
            style = BocType.Caption,
        )
    }
}

/** Perfil atual; OK passa para o próximo (sem prender o foco nas setas). */
@Composable
private fun ProfileRow(state: MiniLauncherState, actions: MiniLauncherActions) {
    val motion = LocalMotion.current
    FocusSurface(onClick = actions.next, modifier = Modifier.fillMaxWidth()) { focused ->
        Row(Modifier.padding(horizontal = BocSpace.L, vertical = BocSpace.M), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Perfil  ·  OK: próximo", style = BocType.Caption)
                AnimatedContent(
                    targetState = state.perfil,
                    transitionSpec = {
                        (fadeIn(motion.tween(BocDurations.SCREEN)) + slideInHorizontally(motion.spring()) { it / 3 }) togetherWith
                            (fadeOut(motion.tween(BocDurations.FAST)) + slideOutHorizontally(motion.tween(BocDurations.FAST)) { -it / 3 })
                    },
                    label = "perfil",
                ) { p ->
                    Text(
                        p?.let { if (it == "desligado") "Desligado (original)" else ScriptBuilder.nome(it) } ?: "lendo…",
                        style = BocType.CardTitle.copy(color = if (focused) BocColors.Accent else BocColors.Text),
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Preview(widthDp = 480, heightDp = 540)
@Composable
private fun MiniLauncherPreview() = BocTheme {
    MiniLauncher(
        MiniLauncherState("Better xCloud", "xcloud", installed = true, perfil = "z-rz-menos1", hotkeyName = "BUTTON_C"),
        MiniLauncherActions({}, {}, {}, {}, {}),
    )
}
