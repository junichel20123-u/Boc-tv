package com.boctv.gamepadfix.ui.apps

import androidx.compose.animation.AnimatedContent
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
    val cycleCombo: () -> Unit,
    val cycleLayout: () -> Unit = {},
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
        Row(horizontalArrangement = Arrangement.spacedBy(BocSpace.L)) {
            SettingCard(
                title = "Mini launcher no jogo",
                value = "Segure ${state.comboNome}",
                caption = "por 1,5 s no Better xCloud ou no TV Bro",
                onClick = actions.cycleCombo,
                modifier = Modifier.weight(1f).focusRequester(requesters[b]),
            ) { onFocusIndex(b) }
            SettingCard(
                title = "Layout dos botões",
                value = state.layoutNome,
                caption = if (state.layoutNome.startsWith("Xbox")) "A embaixo e B à direita"
                else "Para modo Switch: troca A↔B e X↔Y",
                onClick = actions.cycleLayout,
                modifier = Modifier.weight(1f).focusRequester(requesters[b + 1]),
            ) { onFocusIndex(b + 1) }
        }
        Spacer(Modifier.weight(1f))
        NavHint("OK para mudar  ·  Depois de mudar, cole o script de novo  ·  VOLTAR para o início")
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

/** Ajuste que vai para o script (mini launcher, layout): o cartão todo é o botão; OK troca. */
@Composable
private fun SettingCard(
    title: String,
    value: String,
    caption: String,
    onClick: () -> Unit,
    modifier: Modifier,
    onFocused: () -> Unit,
) {
    val motion = LocalMotion.current
    FocusSurface(onClick = onClick, modifier = modifier, onFocused = onFocused) { focused ->
        Row(
            Modifier.padding(horizontal = BocSpace.M, vertical = BocSpace.S + 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BocSpace.M),
        ) {
            Icon(BocIcons.Gamepad, contentDescription = null, tint = BocColors.Accent, modifier = Modifier.size(36.dp))
            Column(Modifier.weight(1f)) {
                Text("$title  ·  OK troca", style = BocType.Caption, maxLines = 1)
                AnimatedContent(
                    targetState = value, label = title,
                    transitionSpec = {
                        (fadeIn(motion.tween(BocDurations.SCREEN)) + slideInHorizontally(motion.spring()) { it / 3 }) togetherWith
                            (fadeOut(motion.tween(BocDurations.FAST)) + slideOutHorizontally(motion.tween(BocDurations.FAST)) { -it / 3 })
                    },
                ) { v ->
                    Text(v, style = BocType.Label.copy(color = if (focused) BocColors.Accent else BocColors.Text), maxLines = 1)
                }
                Text(caption, style = BocType.Caption, maxLines = 1)
            }
        }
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
    comboNome = "View + Menu",
    layoutNome = "Xbox (padrão)",
)

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun AppsPreview() = BocTheme { AppsScreen(FAKE_APPS, 0, {}, AppsActions({}, {}, {}, {})) }
