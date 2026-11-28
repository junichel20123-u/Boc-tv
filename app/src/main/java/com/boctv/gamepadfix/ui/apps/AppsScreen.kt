package com.boctv.gamepadfix.ui.apps

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.boctv.gamepadfix.ScriptBuilder
import com.boctv.gamepadfix.ui.components.ActionChip
import com.boctv.gamepadfix.ui.components.BocIcons
import com.boctv.gamepadfix.ui.components.BocToggle
import com.boctv.gamepadfix.ui.components.FocusSurface
import com.boctv.gamepadfix.ui.components.NavHint
import com.boctv.gamepadfix.ui.components.ScreenHeader
import com.boctv.gamepadfix.ui.nav.Dest
import com.boctv.gamepadfix.ui.nav.requestFocusSafely
import com.boctv.gamepadfix.ui.theme.BocColors
import com.boctv.gamepadfix.ui.theme.BocDurations
import com.boctv.gamepadfix.ui.theme.BocSpace
import com.boctv.gamepadfix.ui.theme.BocTheme
import com.boctv.gamepadfix.ui.theme.BocType
import com.boctv.gamepadfix.ui.theme.LocalMotion

class AppsActions(
    val toggle: (alvo: String) -> Unit,
    val nextPerfil: (alvo: String) -> Unit,
    val install: (alvo: String) -> Unit,
    val assignHotkey: () -> Unit,
    val openAccessibility: () -> Unit,
)

/** Itens focáveis, na ordem (para lembrar o foco ao voltar). */
private const val ITEMS_PER_APP = 3

@Composable
fun AppsScreen(state: AppsUiState, focusedIndex: Int, onFocusIndex: (Int) -> Unit, actions: AppsActions) {
    val total = state.apps.size * ITEMS_PER_APP + 2
    val requesters = remember(total) { List(total) { FocusRequester() } }
    LaunchedEffect(Unit) { requesters[focusedIndex.coerceIn(0, total - 1)].requestFocusSafely() }
    Column(
        Modifier
            .fillMaxSize()
            .background(BocColors.Background)
            .padding(horizontal = BocSpace.SafeHorizontal, vertical = BocSpace.SafeVertical),
    ) {
        ScreenHeader(Dest.Apps.icon, "Meus apps", "Correção e perfil de cada app", sharedKey = "icon-${Dest.Apps.name}")
        Spacer(Modifier.height(BocSpace.M))
        Row(horizontalArrangement = Arrangement.spacedBy(BocSpace.L)) {
            state.apps.forEachIndexed { i, app ->
                val base = i * ITEMS_PER_APP
                AppCard(app, actions, requesters.subList(base, base + ITEMS_PER_APP), Modifier.weight(1f)) { onFocusIndex(base + it) }
            }
        }
        Spacer(Modifier.height(BocSpace.L))
        val b = state.apps.size * ITEMS_PER_APP
        LauncherRow(state, actions, requesters[b], requesters[b + 1]) { onFocusIndex(b + it) }
        Spacer(Modifier.weight(1f))
        NavHint("OK para mudar  ·  VOLTAR para o início")
    }
}

/** Cartão de um app: cabeçalho (ícone, nome, Instalar), correção Corrigido/Original e perfil. */
@Composable
private fun AppCard(app: AppItem, actions: AppsActions, req: List<FocusRequester>, modifier: Modifier, onFocus: (Int) -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(BocSpace.CardRadius))
            .background(BocColors.Surface.copy(alpha = 0.55f))
            .padding(BocSpace.M),
        verticalArrangement = Arrangement.spacedBy(BocSpace.S + 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(BocColors.SurfaceHigh),
                contentAlignment = Alignment.Center,
            ) {
                if (app.icon != null) Image(app.icon, contentDescription = null, modifier = Modifier.size(44.dp))
                else Icon(BocIcons.Apps, contentDescription = null, tint = BocColors.TextMuted, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(BocSpace.M))
            Column(Modifier.weight(1f)) {
                Text(app.name, style = BocType.CardTitle, maxLines = 1)
                Text(if (app.installed) "Instalado" else "Não instalado", style = BocType.Caption)
            }
            ActionChip(BocIcons.Code, "Instalar", onClick = { actions.install(app.alvo) }, onFocused = { onFocus(0) },
                modifier = Modifier.focusRequester(req[0]))
        }
        BocToggle(
            label = "Correção",
            description = if (app.on) "Corrigido" else "Original",
            checked = app.on,
            onToggle = { actions.toggle(app.alvo) },
            onFocused = { onFocus(1) },
            modifier = Modifier.fillMaxWidth().focusRequester(req[1]),
        )
        PerfilPill(app, { actions.nextPerfil(app.alvo) }, Modifier.fillMaxWidth().focusRequester(req[2])) { onFocus(2) }
    }
}

/** Perfil atual; OK passa para o próximo, com animação de mola. */
@Composable
private fun PerfilPill(app: AppItem, onNext: () -> Unit, modifier: Modifier, onFocused: () -> Unit) {
    val motion = LocalMotion.current
    FocusSurface(onClick = onNext, modifier = modifier, onFocused = onFocused) { focused ->
        Column(Modifier.padding(horizontal = BocSpace.L, vertical = BocSpace.S + 4.dp)) {
            Text(if (app.on) "Perfil  ·  OK troca" else "Perfil (a correção está desligada)", style = BocType.Caption)
            AnimatedContent(
                targetState = app.perfilId,
                transitionSpec = {
                    (fadeIn(motion.tween(BocDurations.SCREEN)) + slideInHorizontally(motion.spring()) { it / 3 }) togetherWith
                        (fadeOut(motion.tween(BocDurations.FAST)) + slideOutHorizontally(motion.tween(BocDurations.FAST)) { -it / 3 })
                },
                label = "perfil",
            ) { id ->
                Text(shortName(id), style = BocType.Label.copy(color = if (focused) BocColors.Accent else BocColors.Text), maxLines = 1)
            }
        }
    }
}

@Composable
private fun LauncherRow(state: AppsUiState, actions: AppsActions, r0: FocusRequester, r1: FocusRequester, onFocus: (Int) -> Unit) {
    val motion = LocalMotion.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BocSpace.CardRadius))
            .background(BocColors.Surface.copy(alpha = 0.55f))
            .padding(horizontal = BocSpace.M, vertical = BocSpace.S + 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BocSpace.M),
    ) {
        Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
            Icon(BocIcons.Gamepad, contentDescription = null, tint = BocColors.Accent, modifier = Modifier.size(40.dp))
        }
        Column(Modifier.weight(1f)) {
            Text("Mini launcher", style = BocType.CardTitle)
            AnimatedContent(targetState = state.assigning, label = "hk",
                transitionSpec = { fadeIn(motion.tween(BocDurations.FAST)) togetherWith fadeOut(motion.tween(BocDurations.FAST)) }) { a ->
                if (a) {
                    val pulse = if (motion.ambient) {
                        rememberInfiniteTransition(label = "p").animateFloat(0.45f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "a").value
                    } else 1f
                    Text("Aperte agora o botão do controle…", style = BocType.Label.copy(color = BocColors.Accent), modifier = Modifier.graphicsLayer { alpha = pulse })
                } else {
                    Text(
                        when {
                            state.hotkeyName == null -> "Escolha um botão extra para abrir o painel no Better xCloud e no TV Bro."
                            state.hotkeyIsStandard -> "Botão: ${state.hotkeyName} (atenção: também é usado nos jogos)"
                            else -> "Botão: ${state.hotkeyName} · abre o painel por cima do app"
                        },
                        style = BocType.Caption.copy(color = if (state.hotkeyIsStandard) BocColors.Warning else BocColors.TextMuted),
                    )
                }
            }
        }
        ActionChip(BocIcons.Gamepad, if (state.hotkeyName == null) "Definir botão" else "Trocar botão", onClick = actions.assignHotkey,
            onFocused = { onFocus(0) }, modifier = Modifier.focusRequester(r0))
        ActionChip(
            if (state.serviceOn) BocIcons.Check else BocIcons.Warning,
            if (state.serviceOn) "Serviço ativo" else "Ativar serviço",
            onClick = actions.openAccessibility, onFocused = { onFocus(1) }, modifier = Modifier.focusRequester(r1),
        )
    }
}

private fun shortName(id: String) = when (id) {
    "auto" -> "Automático"
    "padrao" -> "Padrão"
    "z-rz-menos1" -> "Z/RZ (−1)"
    "z-rz-0a1" -> "Z/RZ (0 a 1)"
    "rx-ry-gatilho" -> "RX/RY"
    "so-botao" -> "Só botão"
    "calibrado" -> "Calibrado"
    else -> ScriptBuilder.nome(id)
}

internal val FAKE_APPS = AppsUiState(
    apps = listOf(
        AppItem("xcloud", "Better xCloud", installed = true, on = true, perfilId = "z-rz-menos1"),
        AppItem("tvbro", "TV Bro", installed = true, on = false, perfilId = "auto"),
    ),
    hotkeyName = "BUTTON_C",
    serviceOn = true,
)

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun AppsPreview() = BocTheme { AppsScreen(FAKE_APPS, 0, {}, AppsActions({}, {}, {}, {}, {})) }
